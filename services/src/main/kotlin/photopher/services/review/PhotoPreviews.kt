package photopher.services.review

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import photopher.core.files.FileResult
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.photo.Verdict
import photopher.core.place.PathKeyPolicy
import photopher.core.place.locationKeyOf
import photopher.core.ports.CatalogReader
import photopher.core.ports.FileSystemPort
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import photopher.core.ports.PreviewSource
import photopher.core.ports.ThumbResult
import photopher.core.ports.ThumbnailMaker
import photopher.core.ports.ThumbnailStore
import java.nio.file.Path

/**
 * Makes the preview of a single image that has just become a photo, outside any scan, in the background in [scope]. The
 * file is read as it is now, through the guarded file port.
 *
 * It is a best effort: when the file can't be read or decoded, is stored only online, or there is no room, the image
 * stays a photo without a preview, and the next check tries again (as it does when Photopher closes first). Only Photopher's own trouble is told
 * to [reportProblem]; nothing is ever thrown into [scope].
 *
 * Thread-safe.
 */
class PhotoPreviews(
    private val catalog: CatalogReader,
    private val files: FileSystemPort,
    private val metadata: MetadataReader,
    private val thumbnails: ThumbnailMaker,
    private val store: ThumbnailStore,
    private val pathKeys: PathKeyPolicy,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) {
    /** The latest preview being made of each image. Guarded by itself. */
    private val running = HashMap<PhotoId, Job>()

    /** Starts making the preview of image [id] and returns at once. */
    fun start(id: PhotoId) {
        synchronized(running) {
            val before = running[id]
            val job = scope.launch(start = CoroutineStart.LAZY) {
                // One at a time per image, or the end of an earlier one could remove what this one stored.
                before?.join()
                tryMake(id)
            }
            running[id] = job
            job.invokeOnCompletion { synchronized(running) { running.remove(id, job) } }
            job.start()
        }
    }

    private suspend fun tryMake(id: PhotoId) {
        try {
            make(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            reportProblem("the preview of image ${id.value} was not made: $e")
        }
    }

    private suspend fun make(id: PhotoId) {
        val source = sourceOf(id) ?: return
        when (thumbnails.make(source)) {
            // The preview store drops a photo's preview when it stops being one, but that may have been before this
            // preview was stored. Asking after storing leaves no such gap.
            ThumbResult.Made -> if (!isPhoto(id)) store.remove(listOf(id))
            ThumbResult.Damaged -> Unit
            ThumbResult.DiskFull -> reportProblem("the preview of image ${id.value} was not stored: the disk is full")
        }
    }

    /** The image's file as it is now, or null when it is no photo any more or can't be read. */
    private suspend fun sourceOf(id: PhotoId): PreviewSource? {
        val image = catalog.image(id)?.takeIf { it.verdict == Verdict.PHOTO } ?: return null
        val path = Path.of(image.location.folderPath, image.location.fileName)
        // Asked before the read, so a file changed in between looks changed to the next check and is read again.
        val file = (files.attributes(path) as? FileResult.Ok)?.value ?: return null
        // Reading it would download it. The file port refuses that too; not asking makes it plain.
        if (file.onlineOnly) return null
        val bytes = (files.read(path) as? FileResult.Ok)?.value ?: return null
        val orientation = (metadata.read(bytes) as? MetadataResult.Read)?.details?.orientation ?: Orientation.NORMAL
        return PreviewSource(id, pathKeys.locationKeyOf(image.location), file.fingerprint, bytes, orientation)
    }

    private suspend fun isPhoto(id: PhotoId): Boolean =
        catalog.image(id)?.let { it.verdict == Verdict.PHOTO && it.presence == Presence.PRESENT } == true
}
