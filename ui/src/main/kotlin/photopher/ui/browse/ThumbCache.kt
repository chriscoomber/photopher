package photopher.ui.browse

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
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
 * A photo whose preview is not stored yet (the scan has not reached it) waits until the store announces it.
 * A preview the store announces again was remade (a check found the file changed, or back): a cell showing it
 * through [previews] loads the new one, and [forgetRemade] drops the held one so a cell shown later does too.
 * Thread-safe. Called from cell coroutines: cancelling the caller cancels the read, the decode and the wait.
 */
class ThumbCache(
    private val store: ThumbnailStore,
    private val decoder: PreviewDecoder,
    private val io: CoroutineDispatcher,
    private val maxBytes: Long = 64L * 1024 * 1024,
) {
    // Access order: the first entry is the least recently used.
    private val entries = LinkedHashMap<PhotoId, ImageBitmap>(16, 0.75f, true)
    private var bytes = 0L

    /** The decoded preview if it is in memory, without loading anything. */
    fun cached(id: PhotoId): ImageBitmap? = synchronized(entries) { entries[id] }

    /**
     * The preview of [id]: from memory; else read on IO and decoded. When none is stored yet it suspends until
     * the store's announcements name [id], then loads. Returns null only when the stored bytes can't be
     * decoded; that failure is not remembered, and a later call reads and decodes again.
     */
    suspend fun preview(id: PhotoId): ImageBitmap? {
        cached(id)?.let { return it }
        return coroutineScope {
            // Listen before the first read, so a preview stored while that read is under way is not missed.
            val announced = Channel<Unit>(Channel.CONFLATED)
            val listening = CompletableDeferred<Unit>()
            val listener = launch {
                store.stored.onSubscription { listening.complete(Unit) }.collect { if (id in it) announced.trySend(Unit) }
            }
            listening.await()
            try {
                loadWhenStored(id, announced)
            } finally {
                listener.cancel()
            }
        }
    }

    /**
     * The preview of [id] as it is now, then again each time the store announces it (it was remade). Starts from
     * memory when it is held; while nothing is stored, gives nothing until it is. A preview that can't be decoded
     * is given as null. Collect it for as long as the photo is shown; cancelling stops the reads and the waits.
     */
    fun previews(id: PhotoId): Flow<ImageBitmap?> = channelFlow {
        // Listen before the first read, so a preview stored or remade while that read is under way is not missed.
        val announced = Channel<Unit>(Channel.CONFLATED)
        val listening = CompletableDeferred<Unit>()
        launch {
            store.stored.onSubscription { listening.complete(Unit) }.collect { if (id in it) announced.trySend(Unit) }
        }
        listening.await()
        val held = cached(id)
        send(held ?: loadWhenStored(id, announced))
        while (true) {
            announced.receive()
            forget(id)
            when (val loaded = load(id)) {
                is Loaded.Image -> send(loaded.bitmap)
                Loaded.Undecodable -> send(null)
                // Announced, then gone again (it was deleted): keep showing what was drawn.
                Loaded.NotStored -> Unit
            }
        }
    }

    /**
     * Drops each held preview the store announces again, for as long as the caller runs it (it never returns
     * by itself). Run it once, beside the grid, so a photo scrolled back into view shows its remade preview.
     */
    suspend fun forgetRemade() {
        store.stored.collect { ids -> ids.forEach(::forget) }
    }

    private fun forget(id: PhotoId) = synchronized(entries) { entries.remove(id)?.let { bytes -= sizeOf(it) } }

    /** Loads [id], and while it is not stored yet waits for an announcement of it and tries again. */
    private suspend fun loadWhenStored(id: PhotoId, announced: Channel<Unit>): ImageBitmap? {
        while (true) {
            when (val loaded = load(id)) {
                is Loaded.Image -> return loaded.bitmap
                Loaded.Undecodable -> return null
                Loaded.NotStored -> announced.receive()
            }
        }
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
