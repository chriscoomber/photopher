package photopher.app.skeleton

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import photopher.core.photo.PhotoId
import photopher.core.ports.CatalogReader
import photopher.core.ports.ThumbnailStore

/** Turns a stored preview's JPEG bytes into a bitmap the window can draw. */
fun interface PreviewBitmaps {
    /** Null when the bytes do not decode. */
    suspend fun decode(jpeg: ByteArray): ImageBitmap?
}

/** Skia decode of a stored preview, on [cpu]. */
class SkiaPreviewBitmaps(private val cpu: CoroutineDispatcher) : PreviewBitmaps {
    override suspend fun decode(jpeg: ByteArray): ImageBitmap? = withContext(cpu) {
        try {
            Image.makeFromEncoded(jpeg).use { it.toComposeImageBitmap() }
        } catch (_: IllegalArgumentException) {
            // Skia refuses bytes it cannot decode with this exception.
            null
        }
    }
}

/** Reads one sample back from both stores, so the window shows what Photopher holds. */
class SampleReadBack(
    private val reader: CatalogReader,
    private val store: ThumbnailStore,
    private val bitmaps: PreviewBitmaps,
) {
    /**
     * Reads [sample]'s row and preview back by [id] and decodes the preview. Gives
     * [SampleOutcome.NotShown] when either store has nothing for [id] or the preview cannot be decoded.
     */
    suspend fun readBack(sample: BundledSample, id: PhotoId): SampleOutcome {
        val image = reader.image(id)
        val preview = store.get(id)
        val bitmap = preview?.let { bitmaps.decode(it.jpeg) }
        if (image == null || bitmap == null) return SampleOutcome.NotShown(sample, SampleProblem.NotReadBack)
        return SampleOutcome.Shown(sample, bitmap, image.record.details.takenAt, image.record.details.camera)
    }
}
