package photopher.media.thumb

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import photopher.core.ports.DecodeResult
import photopher.core.ports.ImageDecoder
import photopher.core.ports.PreviewSource
import photopher.core.ports.RenderResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredPreview
import photopher.core.ports.TargetSize
import photopher.core.ports.ThumbResult
import photopher.core.ports.ThumbnailMaker
import photopher.core.ports.ThumbnailStore
import photopher.media.decode.CoverScaling
import photopher.media.decode.SkiaPictures

/**
 * Makes a preview. Decodes through the [ImageDecoder] port, crops the centre square, encodes a JPEG of
 * exactly [PreviewSpec.EDGE_PX] square and stores it in the [ThumbnailStore].
 *
 * Runs on [cpu] (decoding switches to its own context); the store switches to its own writer context. Never throws for bad input.
 */
class PreviewMaker(
    private val decoder: ImageDecoder,
    private val store: ThumbnailStore,
    private val cpu: CoroutineDispatcher,
) : ThumbnailMaker {
    override suspend fun make(source: PreviewSource): ThumbResult {
        val decoded = decoder.decode(source.bytes, source.orientation, TargetSize.Cover(PreviewSpec.EDGE_PX))
        val picture = (decoded as? DecodeResult.Decoded)?.picture ?: return ThumbResult.Damaged
        val jpeg = (render(picture) as? RenderResult.Rendered)?.jpeg ?: return ThumbResult.Damaged
        return when (store.put(StoredPreview(source.id, source.locationKey, source.fingerprint, jpeg))) {
            is SaveResult.Ok -> ThumbResult.Made
            is SaveResult.DiskFull -> ThumbResult.DiskFull
        }
    }

    override suspend fun render(picture: RgbaPicture): RenderResult = renderAtQuality(picture, PreviewSpec.JPEG_QUALITY)

    /** For the timing harness's quality sweep only: [render] at [quality] (1 to 100) instead of the fixed one. */
    suspend fun renderAtQuality(picture: RgbaPicture, quality: Int): RenderResult {
        require(quality in 1..100) { "The JPEG quality must be 1 to 100, not $quality" }
        val jpeg = withContext(cpu) { encode(picture, quality) } ?: return RenderResult.Damaged
        return RenderResult.Rendered(jpeg)
    }

    /** The centre square of [picture] as a JPEG of [quality], or null when it could not be encoded. */
    private fun encode(picture: RgbaPicture, quality: Int): ByteArray? {
        val square = CoverScaling.centreSquare(picture.width, picture.height)
        val edge = PreviewSpec.EDGE_PX
        SkiaPictures.toImage(picture).use { image ->
            Surface.makeRasterN32Premul(edge, edge).use { surface ->
                surface.canvas.drawImageRect(
                    image,
                    Rect.makeXYWH(square.left.toFloat(), square.top.toFloat(), square.side.toFloat(), square.side.toFloat()),
                    Rect.makeWH(edge.toFloat(), edge.toFloat()),
                    SAMPLING,
                    null,
                    true,
                )
                return surface.makeImageSnapshot().use { snapshot ->
                    snapshot.encodeToData(EncodedImageFormat.JPEG, quality)?.use { it.bytes }
                }
            }
        }
    }

    private companion object {
        val SAMPLING = FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)
    }
}
