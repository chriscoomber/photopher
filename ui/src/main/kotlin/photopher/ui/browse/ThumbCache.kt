package photopher.ui.browse

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import photopher.core.photo.PhotoId
import photopher.core.ports.ThumbnailStore

/** Turns stored preview bytes into an image to draw. */
fun interface PreviewDecoder {
    /** The image, or null when the bytes can't be decoded. */
    suspend fun decode(jpeg: ByteArray): ImageBitmap?
}

/**
 * Decodes with Skia on [cpu]: `Image.makeFromEncoded(...).toComposeImageBitmap()`. Bytes Skia can't decode
 * (it throws IllegalArgumentException) give null.
 */
class SkiaPreviewDecoder(private val cpu: CoroutineDispatcher) : PreviewDecoder {
    override suspend fun decode(jpeg: ByteArray): ImageBitmap? = withContext(cpu) {
        try {
            Image.makeFromEncoded(jpeg).toComposeImageBitmap()
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}

/**
 * Decoded previews in memory, at most [maxBytes] of them (the least recently used go first), loaded from the
 * [store] on [io] and decoded by [decoder].
 *
 * One listener, [followStored], hears every announcement of the store for all cells: it drops held previews that
 * were remade and tells each photo being shown that it was named. A cell waits for that, never on the store
 * itself, so however many cells are shown the store's announcements wait on one quick collector, never on the UI
 * thread. A photo whose preview is not stored yet waits until it is named; one named again was remade (a check
 * found the file changed, or back) and is loaded again.
 *
 * Thread-safe. Cells call [previews] from their own coroutines: cancelling one cancels its read, decode and wait.
 * Nothing is ever announced to a cell while [followStored] is not running.
 */
class ThumbCache(
    private val store: ThumbnailStore,
    private val decoder: PreviewDecoder,
    private val io: CoroutineDispatcher,
    private val maxBytes: Long = 64L * 1024 * 1024,
) {
    // Access order: the first entry is the least recently used. Guards the watch table too.
    private val entries = LinkedHashMap<PhotoId, ImageBitmap>(16, 0.75f, true)
    private var bytes = 0L

    /** A photo being shown by [watchers] cells, and the number of the last announcement that named it. */
    private class Watch(var watchers: Int, var namedAt: Long)

    // Only photos being shown are in here, so it stays as small as the screen.
    private val watched = HashMap<PhotoId, Watch>()

    // The number of the last announcement handled; a StateFlow never makes the listener wait for the cells.
    private val announcements = MutableStateFlow(0L)

    /** The decoded preview if it is in memory, without loading anything. */
    fun cached(id: PhotoId): ImageBitmap? = synchronized(entries) { entries[id] }

    /**
     * Listens to the store's announcements until cancelled (it never returns by itself), on [io]. Run it once
     * for as long as previews are shown. For each announcement it drops the held previews it names and marks the
     * shown photos it names, so their cells load them.
     */
    suspend fun followStored(): Nothing = withContext(io) {
        store.stored.collect { ids ->
            synchronized(entries) {
                val number = announcements.value + 1
                ids.forEach { id ->
                    entries.remove(id)?.let { bytes -= sizeOf(it) }
                    watched[id]?.namedAt = number
                }
                announcements.value = number
            }
        }
        error("the store's announcements never end")
    }

    /**
     * The preview of [id]: from memory; else read on IO and decoded. When none is stored yet it waits until an
     * announcement names [id], then loads. Returns null only when the stored bytes can't be decoded; that failure
     * is not remembered, and a later call reads and decodes again.
     */
    suspend fun preview(id: PhotoId): ImageBitmap? = previews(id).first()

    /**
     * The preview of [id] as it is now, then again each time an announcement names it (it was remade). Starts from
     * memory when it is held; while nothing is stored, gives nothing until it is. A preview that can't be decoded
     * is given as null. Collect it for as long as the photo is shown; cancelling stops the reads and the waits.
     */
    fun previews(id: PhotoId): Flow<ImageBitmap?> = flow {
        // Watched before the first read, so a preview stored or remade while that read is under way is not missed.
        var seen = watch(id)
        try {
            val held = cached(id)
            if (held != null) {
                emit(held)
            } else {
                while (true) {
                    val loaded = load(id)
                    if (loaded is Loaded.Image) { emit(loaded.bitmap); break }
                    if (loaded is Loaded.Undecodable) { emit(null); break }
                    seen = namedAfter(id, seen)
                }
            }
            while (true) {
                seen = namedAfter(id, seen)
                when (val loaded = load(id)) {
                    is Loaded.Image -> emit(loaded.bitmap)
                    Loaded.Undecodable -> emit(null)
                    // Named, then gone again (it was deleted): keep showing what was drawn.
                    Loaded.NotStored -> Unit
                }
            }
        } finally {
            unwatch(id)
        }
    }

    /** Starts watching [id]; returns the number of the last announcement that named it so far. */
    private fun watch(id: PhotoId): Long = synchronized(entries) {
        val watch = watched.getOrPut(id) { Watch(0, announcements.value) }
        watch.watchers++
        watch.namedAt
    }

    private fun unwatch(id: PhotoId) = synchronized(entries) {
        val watch = watched[id] ?: return@synchronized
        if (--watch.watchers == 0) watched.remove(id)
    }

    private fun namedAt(id: PhotoId): Long = synchronized(entries) { watched[id]?.namedAt ?: 0L }

    /** Waits until an announcement later than [seen] has named [id]; returns that announcement's number. */
    private suspend fun namedAfter(id: PhotoId, seen: Long): Long {
        announcements.first { namedAt(id) > seen }
        return namedAt(id)
    }

    private sealed interface Loaded {
        data object NotStored : Loaded
        data object Undecodable : Loaded
        data class Image(val bitmap: ImageBitmap) : Loaded
    }

    private suspend fun load(id: PhotoId): Loaded {
        val stored = withContext(io) { store.get(id) } ?: return Loaded.NotStored
        val bitmap = decoder.decode(stored.jpeg) ?: return Loaded.Undecodable
        remember(id, bitmap)
        return Loaded.Image(bitmap)
    }

    private fun remember(id: PhotoId, bitmap: ImageBitmap) = synchronized(entries) {
        entries.put(id, bitmap)?.let { bytes -= sizeOf(it) }
        bytes += sizeOf(bitmap)
        val oldest = entries.entries.iterator()
        // Never drop the newest entry, even if it alone is over the limit.
        while (bytes > maxBytes && entries.size > 1) {
            val eldest = oldest.next()
            bytes -= sizeOf(eldest.value)
            oldest.remove()
        }
    }

    private fun sizeOf(bitmap: ImageBitmap): Long = bitmap.width.toLong() * bitmap.height * BYTES_PER_PIXEL

    private companion object {
        const val BYTES_PER_PIXEL = 4L
    }
}
