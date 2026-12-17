package photopher.media.decode

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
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
import photopher.core.photo.PixelSize
import photopher.core.ports.DecodeResult
import photopher.core.ports.DecodeRoute
import photopher.core.ports.ImageDecoder
import photopher.core.ports.RgbaPicture
import photopher.core.ports.TargetSize
import photopher.media.heif.HeicDecodeResult
import photopher.media.heif.HeicDecoder
import photopher.media.heif.HeicSource

/**
 * Finds the format from the bytes; JPEG, PNG and WebP are decoded with Skia, HEIC with
 * [heic]. The result is upright (orientation applied once) and scaled to the target: for
 * [TargetSize.Cover] the short side is the edge, for [TargetSize.FitWithin] both sides fit the box, for
 * [TargetSize.AtMostPixels] the pixel count is at most the limit.
 * Each result says which [DecodeRoute] made it.
 *
 * Runs on [cpu]. Never throws for bad input: damaged, cut-off or unknown bytes give `Damaged`.
 * No Skia object leaves this class.
 *
 * @param scaledJpeg decode JPEGs at a reduced size (1/8 steps) when the target is much smaller than the
 *   picture. Has effect only when [SCALED_JPEG_OFFERED].
 */
class PictureDecoder(
    private val heic: HeicDecoder,
    private val cpu: CoroutineDispatcher,
    private val scaledJpeg: Boolean = SCALED_JPEG_IN_USE,
) : ImageDecoder {
    override suspend fun decode(bytes: ByteArray, orientation: Orientation, target: TargetSize): DecodeResult =
        withContext(cpu) { decodeNow(bytes, orientation, target) }

    private fun decodeNow(bytes: ByteArray, orientation: Orientation, target: TargetSize): DecodeResult {
        val format = ImageFormats.detect(bytes) ?: return DecodeResult.Damaged
        if (!CompletenessCheck.isComplete(bytes, format)) return DecodeResult.Damaged
        return try {
            when (format) {
                // libheif has already applied the container's rotation and mirroring, so the EXIF
                // orientation is ignored here: applying it again would turn the picture twice.
                ImageFormat.HEIC -> decodeHeic(bytes, target)
                ImageFormat.JPEG -> decodeJpeg(bytes, orientation, target)
                else -> decodeWithSkia(bytes).use { scaled(it, orientation, outputSize(it.width, it.height, orientation, target), DecodeRoute.SKIA_FULL) }
            }
        } catch (_: Exception) {
            // Includes Skia failing on scaling or drawing, e.g. for an extreme size: still a picture we can't use.
            DecodeResult.Damaged
        }
    }

    private fun decodeHeic(bytes: ByteArray, target: TargetSize): DecodeResult {
        val minShortSide = (target as? TargetSize.Cover)?.edge
        return when (val result = heic.decode(bytes, minShortSide)) {
            is HeicDecodeResult.Damaged -> DecodeResult.Damaged
            is HeicDecodeResult.Decoded -> {
                val route = if (minShortSide != null && result.source == HeicSource.THUMBNAIL) DecodeRoute.HEIC_THUMBNAIL else DecodeRoute.HEIC_PRIMARY
                SkiaPictures.toImage(result.pixels).use {
                    scaled(it, Orientation.NORMAL, outputSize(it.width, it.height, Orientation.NORMAL, target), route)
                }
            }
        }
    }

    private fun decodeJpeg(bytes: ByteArray, orientation: Orientation, target: TargetSize): DecodeResult {
        if (!(scaledJpeg && SCALED_JPEG_OFFERED)) {
            return decodeWithSkia(bytes).use { scaled(it, orientation, outputSize(it.width, it.height, orientation, target), DecodeRoute.JPEG_FULL) }
        }
        val (image, out, route) = decodeJpegReduced(bytes, orientation, target)
        return image.use { scaled(it, orientation, out, route) }
    }

    /** What a reduced JPEG decode gave: the pixels, the final output size (worked out from the full size) and the route. */
    private data class Reduced(val image: Image, val out: PixelSize, val route: DecodeRoute)

    /**
     * Decodes at the smallest 1/8 step whose size still covers the output on both sides. The output size is
     * worked out from the stored (full) size, so it is exactly the one a full decode would give.
     */
    private fun decodeJpegReduced(bytes: ByteArray, orientation: Orientation, target: TargetSize): Reduced {
        val data = try {
            Data.makeFromBytes(bytes)
        } catch (e: Exception) {
            throw DamagedPicture(e)
        }
        data.use {
            Codec.makeFromData(data).use { codec ->
                val out = outputSize(codec.width, codec.height, orientation, target)
                // The output is in upright axes; the stored pixels may be turned a quarter, so swap back.
                val needWidth = if (orientation.swapsWidthAndHeight) out.height else out.width
                val needHeight = if (orientation.swapsWidthAndHeight) out.width else out.height
                val k = JpegScaleStep.eighths(codec.width, codec.height, needWidth, needHeight)
                val size = JpegScaleStep.scaledSize(codec.width, codec.height, k)
                val bitmap = Bitmap()
                try {
                    check(bitmap.allocPixels(ImageInfo(size.width, size.height, ColorType.N32, ColorAlphaType.PREMUL)))
                    codec.readPixels(bitmap)
                    return Reduced(Image.makeFromBitmap(bitmap), out, if (k < 8) DecodeRoute.JPEG_SCALED else DecodeRoute.JPEG_FULL)
                } catch (e: Exception) {
                    throw DamagedPicture(e)
                } finally {
                    bitmap.close()
                }
            }
        }
    }

    /** The final size, from the picture's stored size, its orientation and the target. */
    private fun outputSize(storedWidth: Int, storedHeight: Int, orientation: Orientation, target: TargetSize): PixelSize {
        val oriented = OrientationMath.orientedSize(storedWidth, storedHeight, orientation)
        return when (target) {
            is TargetSize.Cover -> CoverScaling.coverSize(oriented.width, oriented.height, target.edge)
            is TargetSize.FitWithin -> CoverScaling.fitWithin(oriented.width, oriented.height, target.maxWidth, target.maxHeight)
            is TargetSize.AtMostPixels -> CoverScaling.atMostPixels(oriented.width, oriented.height, target.maxPixels)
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

    /**
     * Draws [source] upright at [out], on an opaque white background. [source] may be smaller than the
     * stored picture (a reduced decode): the scale is worked out from its own size.
     */
    private fun scaled(source: Image, orientation: Orientation, out: PixelSize, route: DecodeRoute): DecodeResult {
        val oriented = OrientationMath.orientedSize(source.width, source.height, orientation)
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
            return surface.makeImageSnapshot().use { DecodeResult.Decoded(SkiaPictures.toRgba(it), route) }
        }
    }

    private fun scaleMatrix(sx: Float, sy: Float) = Matrix33(sx, 0f, 0f, 0f, sy, 0f, 0f, 0f, 1f)

    private fun matrixOf(t: AffineTransform) = Matrix33(t.scaleX, t.skewX, t.transX, t.skewY, t.scaleY, t.transY, 0f, 0f, 1f)

    companion object {
        /**
         * Whether the pinned Skiko's documented codec API decodes a JPEG at 1/8 steps: yes, by reading the
         * codec's pixels into a bitmap of a size libjpeg-turbo supports (checked when the feature was built).
         */
        const val SCALED_JPEG_OFFERED: Boolean = true

        /**
         * Offered and measured faster than a full decode at 12 MP and 48 MP on the build machine; never true
         * when not offered. The performance report flags it if its own measurement disagrees.
         */
        const val SCALED_JPEG_IN_USE: Boolean = true

        private const val OPAQUE_WHITE = 0xFFFFFFFF.toInt()
        private val SAMPLING = FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)
    }
}
