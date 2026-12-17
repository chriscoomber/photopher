package photopher.services.photo

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import photopher.core.files.FileResult
import photopher.core.photo.Fingerprint
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoId
import photopher.core.ports.CatalogReader
import photopher.core.ports.DecodeResult
import photopher.core.ports.FileSystemPort
import photopher.core.ports.ImageDecoder
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import photopher.core.ports.TargetSize
import java.nio.file.Path

/**
 * Loads photos' pictures for the photo view and the clipboard. Each load finds the file through the catalog, reads
 * it through the file gateway (so the allowed-places and online-only guards apply), reads its orientation from
 * those bytes and decodes them: **the file is shown as it is now**, even when another program changed it since the
 * last check.
 *
 * Prefetching keeps the picture last loaded and those of the photos last named as neighbours, so at most three
 * pictures, and only at one target: the first one loaded, or the last one prefetched (the view's size). A kept
 * picture is used only while the file's size and modified time are what they were when it was read (asked of the
 * gateway's `attributes`, which opens nothing); otherwise the file is decoded again. Any other target (the
 * clipboard copy) is decoded afresh and not kept.
 *
 * Thread-safe. Prefetches run in a child of [scope] that a failure never cancels; their failures surface only to
 * a [load] that waits for them.
 */
class PhotoAccess(
    private val catalog: CatalogReader,
    private val files: FileSystemPort,
    private val metadata: MetadataReader,
    private val decoder: ImageDecoder,
    scope: CoroutineScope,
) : PhotoPictures {
    /** A picture read at one moment, with the fingerprint its file had then (null when that was unknown). */
    private class Read(val result: ImageResult, val fingerprint: Fingerprint?, val path: Path?)

    /** A kept picture (finished or still being decoded) and the target it is for. */
    private class Kept(val target: TargetSize, val read: Deferred<Read>)

    private val prefetchScope = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
    private val lock = Any()

    // Guarded by [lock]. Insertion order is age: the oldest entry is let go first.
    private val kept = LinkedHashMap<PhotoId, Kept>()
    private var neighbours: Set<PhotoId> = emptySet()
    private var lastLoaded: PhotoId? = null
    private var keptTarget: TargetSize? = null

    override suspend fun load(id: PhotoId, target: TargetSize): ImageResult {
        val waiting = synchronized(lock) {
            // The first load sets the size pictures are kept at; the photo view always loads before it prefetches.
            if (keptTarget == null) keptTarget = target
            if (target == keptTarget) lastLoaded = id
            kept[id]?.takeIf { it.target == target }
        }
        if (waiting != null) {
            reuse(waiting)?.let { return it.result }
        }
        val read = readNow(id, target)
        if (target == keptTarget) keep(id, Kept(target, CompletableDeferred(read)))
        return read.result
    }

    override fun prefetch(ids: List<PhotoId>, target: TargetSize) {
        synchronized(lock) {
            if (target != keptTarget) {
                kept.values.forEach { it.read.cancel() }
                kept.clear()
                keptTarget = target
            }
            neighbours = ids.toSet()
            val wanted = neighbours + listOfNotNull(lastLoaded)
            val gone = kept.keys.filter { it !in wanted }
            for (id in gone) kept.remove(id)?.read?.cancel()
            for (id in ids) {
                if (id in kept) continue
                kept[id] = Kept(target, prefetchScope.async { readNow(id, target) })
            }
        }
    }

    /**
     * The kept read, once finished, if it is still good: its file has the fingerprint it had when it was read. Null
     * when it was stopped or the file changed. A failure inside the prefetch is thrown here.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun reuse(entry: Kept): Read? {
        entry.read.join()
        if (entry.read.isCancelled) return null
        val read = entry.read.getCompleted()
        val path = read.path ?: return null
        val now = (files.attributes(path) as? FileResult.Ok)?.value?.fingerprint ?: return null
        return read.takeIf { it.fingerprint == now }
    }

    /** Keeps [entry] for [id] as the newest, then lets the oldest go while more than the photo and its neighbours are kept. */
    private fun keep(id: PhotoId, entry: Kept) {
        synchronized(lock) {
            if (entry.target != keptTarget) return
            kept.remove(id)
            kept[id] = entry
            while (kept.size > MAX_KEPT) {
                val oldest = kept.keys.first { it != id }
                kept.remove(oldest)?.read?.cancel()
            }
        }
    }

    private suspend fun readNow(id: PhotoId, target: TargetSize): Read {
        // A photo the catalog no longer has: until the gone-file feature, shown like a damaged one.
        val image = catalog.image(id) ?: return Read(ImageResult.Damaged, null, null)
        val path = Path.of(image.location.folderPath, image.location.fileName)
        val fingerprint = (files.attributes(path) as? FileResult.Ok)?.value?.fingerprint
        val bytes = when (val result = files.read(path)) {
            is FileResult.Ok -> result.value
            // Not there, not allowed, online only, refused or failed: all "can't be shown" for now.
            else -> return Read(ImageResult.Damaged, fingerprint, path)
        }
        // Details that can't be read now don't stop the picture: it is shown as stored.
        val orientation = when (val details = metadata.read(bytes)) {
            is MetadataResult.Read -> details.details.orientation
            MetadataResult.Damaged -> Orientation.NORMAL
        }
        val result = when (val decoded = decoder.decode(bytes, orientation, target)) {
            is DecodeResult.Decoded -> ImageResult.Loaded(decoded.picture)
            DecodeResult.Damaged -> ImageResult.Damaged
        }
        return Read(result, fingerprint, path)
    }

    private companion object {
        /** The photo on screen and its two neighbours. */
        const val MAX_KEPT = 3
    }
}
