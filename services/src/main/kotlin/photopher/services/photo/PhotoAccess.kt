package photopher.services.photo

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.photo.PhotoId
import photopher.core.ports.FileSystemPort
import photopher.core.ports.TargetSize

/**
 * Loads photos' pictures for the photo view and the clipboard. Each load reads the file through [PictureReader], so
 * **the file is shown as it is now**, even when another program changed it since the last check.
 *
 * Prefetching keeps the picture last loaded and those of the photos last named as neighbours, so at most three
 * pictures, and only at one target: the first one loaded, or the last one prefetched (the view's size). A kept
 * picture is used only while the file's size and modified time are what they were when it was read (asked of the
 * gateway's `attributes`, which opens nothing); otherwise the file is decoded again. A read that gave no picture is never used
 * again, as what was in its way may have gone since. Any other target (the
 * clipboard copy) is decoded afresh and not kept.
 *
 * Thread-safe. Prefetches run in a child of [scope] that a failure never cancels; their failures surface only to
 * a [load] that waits for them.
 */
class PhotoAccess(
    private val reader: PictureReader,
    private val files: FileSystemPort,
    scope: CoroutineScope,
) : PhotoPictures {
    /** A kept picture (finished or still being decoded) and the target it is for. */
    private class Kept(val target: TargetSize, val read: Deferred<PictureRead>)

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
        val read = reader.read(id, target)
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
                kept[id] = Kept(target, prefetchScope.async { reader.read(id, target) })
            }
        }
    }

    /**
     * The kept read, once finished, if it is still good: it gave a picture, and its file has the fingerprint it had when it was read. Null
     * when it was stopped, or the file changed or can't be read here any more: one now stored only online keeps its size and time. A failure inside the prefetch is thrown here.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun reuse(entry: Kept): PictureRead? {
        entry.read.join()
        if (entry.read.isCancelled) return null
        val read = entry.read.getCompleted()
        if (read.result !is ImageResult.Loaded) return null
        val path = read.path ?: return null
        val now = (files.attributes(path) as? FileResult.Ok)?.value ?: return null
        if (now.onlineOnly || now.kind == EntryKind.LINK) return null
        return read.takeIf { it.fingerprint == now.fingerprint }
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

    private companion object {
        /** The photo on screen and its two neighbours. */
        const val MAX_KEPT = 3
    }
}
