package photopher.media.decode

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.jetbrains.skia.Matrix33
import photopher.core.photo.ImageFormat
import photopher.core.photo.ImageFormats
import photopher.core.photo.Orientation
import photopher.core.ports.DecodeResult
import photopher.core.ports.ImageDecoder
import photopher.core.ports.RgbaPicture
import photopher.core.ports.TargetSize
import photopher.media.heif.HeicDecodeResult
import photopher.media.heif.HeicDecoder

/**
 * Finds the format from the bytes; JPEG, PNG and WebP are decoded with Skia, HEIC with
 * [heic]. The result is upright (orientation applied once) and scaled so the short side is the target.
 *
 * Runs on [cpu]. Never throws for bad input: damaged, cut-off or unknown bytes give `Damaged`.
 * No Skia object leaves this class.
 */
class PictureDecoder(
    private val heic: HeicDecoder,
    private val cpu: CoroutineDispatcher,
) : ImageDecoder {
    override suspend fun decode(bytes: ByteArray, orientation: Orientation, target: TargetSize): DecodeResult =
        withContext(cpu) { decodeNow(bytes, orientation, target as TargetSize.Cover) }

    private fun decodeNow(bytes: ByteArray, orientation: Orientation, target: TargetSize.Cover): DecodeResult {
        val format = ImageFormats.detect(bytes) ?: return DecodeResult.Damaged
        if (!CompletenessCheck.isComplete(bytes, format)) return DecodeResult.Damaged
        return try {
            when (format) {
                // libheif has already applied the container's rotation and mirroring, so the EXIF
                // orientation is ignored here: applying it again would turn the picture twice.
                ImageFormat.HEIC -> when (val result = heic.decode(bytes, minShortSide = target.edge)) {
                    is HeicDecodeResult.Damaged -> DecodeResult.Damaged
                    is HeicDecodeResult.Decoded -> SkiaPictures.toImage(result.pixels).use { scaled(it, Orientation.NORMAL, target) }
                }
                else -> decodeWithSkia(bytes).use { scaled(it, orientation, target) }
            }
        } catch (_: Exception) {
            // Includes Skia failing on scaling or drawing, e.g. for an extreme size: still a picture we can't use.
            DecodeResult.Damaged
        }
    }

    /** Thrown inside this class only, to turn any Skia failure into `Damaged`. */
    private class DamagedPicture(cause: Throwable? = null) : Exception(cause)

    private fun decodeWithSkia(bytes: ByteArray): Image =
        try {
            Data.makeFromBytes(bytes).use { data ->
                Codec.makeFromData(data).use { codec ->
                    codec.readPixels().use { bitmap -> Image.makeFromBitmap(bitmap) }
                }
            }
        } catch (e: Exception) {
            throw DamagedPicture(e)
        }

    /** Draws [source] upright, scaled so its short side is the target edge, on an opaque white background. */
    private fun scaled(source: Image, orientation: Orientation, target: TargetSize.Cover): DecodeResult {
        val oriented = OrientationMath.orientedSize(source.width, source.height, orientation)
        val out = CoverScaling.coverSize(oriented.width, oriented.height, target.edge)
        // White first, so transparent areas of a PNG or WebP end up white (JPEG has no alpha).
        Surface.makeRasterN32Premul(out.width, out.height).use { surface ->
            val canvas = surface.canvas
            canvas.clear(OPAQUE_WHITE)
            // Canvas matrices apply the last concat first: the orientation moves the stored pixels upright, then the scale resizes.
            canvas.concat(scaleMatrix(out.width.toFloat() / oriented.width, out.height.toFloat() / oriented.height))
            canvas.concat(matrixOf(OrientationMath.transform(orientation, source.width, source.height)))
            canvas.drawImageRect(
                source,
                Rect.makeWH(source.width.toFloat(), source.height.toFloat()),
                Rect.makeWH(source.width.toFloat(), source.height.toFloat()),
                SAMPLING,
                null,
                true,
            )
            return surface.makeImageSnapshot().use { DecodeResult.Decoded(SkiaPictures.toRgba(it)) }
        }
    }

    private fun scaleMatrix(sx: Float, sy: Float) = Matrix33(sx, 0f, 0f, 0f, sy, 0f, 0f, 0f, 1f)

    private fun matrixOf(t: AffineTransform) = Matrix33(t.scaleX, t.skewX, t.transX, t.skewY, t.scaleY, t.transY, 0f, 0f, 1f)

    private companion object {
        const val OPAQUE_WHITE = 0xFFFFFFFF.toInt()
        val SAMPLING = FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)
    }
}
