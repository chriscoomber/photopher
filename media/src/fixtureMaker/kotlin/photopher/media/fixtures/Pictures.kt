package photopher.media.fixtures

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import photopher.core.photo.Orientation
import photopher.media.decode.AffineTransform
import photopher.media.decode.OrientationMath

/** Stored pixels: 8-bit RGBA, packed rows. */
class Pixels(val width: Int, val height: Int, val rgba: ByteArray)

/**
 * The pictures the fixtures show, drawn with Skia from shapes only (no text, so no font is involved),
 * and the stored pixels for each EXIF orientation.
 */
object Pictures {
    /** Upright 512 x 256: red top-left, green top-right, blue bottom-left, yellow bottom-right. Every colour differs, so a wrong turn or mirror shows. */
    fun quadrantPattern(): Image = draw(512, 256) { canvas ->
        fill(canvas, Rect.makeLTRB(0f, 0f, 256f, 128f), 255, 0, 0)
        fill(canvas, Rect.makeLTRB(256f, 0f, 512f, 128f), 0, 255, 0)
        fill(canvas, Rect.makeLTRB(0f, 128f, 256f, 256f), 0, 0, 255)
        fill(canvas, Rect.makeLTRB(256f, 128f, 512f, 256f), 255, 255, 0)
    }

    /** Upright 1600 x 1200: sky above y = 720, ground below, and a sun disc at top-left (so a mirrored or turned preview is obvious). */
    fun scene(): Image = draw(1600, 1200) { canvas ->
        fill(canvas, Rect.makeLTRB(0f, 0f, 1600f, 720f), 100, 160, 230)
        fill(canvas, Rect.makeLTRB(0f, 720f, 1600f, 1200f), 70, 150, 60)
        canvas.drawCircle(400f, 300f, 150f, paint(250, 220, 40))
    }

    /**
     * The pixels a file stores so that a reader applying [orientation] shows [upright]: the upright
     * picture drawn through the inverse of the orientation's transform. Made with the same
     * [OrientationMath] the decoder uses; the independent guard is the hand-written corner table in
     * the orientation tests.
     */
    fun storedFor(upright: Image, orientation: Orientation): Pixels {
        val (width, height) = if (orientation.swapsWidthAndHeight) upright.height to upright.width else upright.width to upright.height
        val forward = OrientationMath.transform(orientation, width, height)
        return render(width, height) { canvas ->
            canvas.concat(matrixOf(inverse(forward)))
            // Nearest-neighbour sampling: every transform here moves whole pixels, so nothing is blended.
            canvas.drawImageRect(upright, Rect.makeWH(upright.width.toFloat(), upright.height.toFloat()), Rect.makeWH(upright.width.toFloat(), upright.height.toFloat()), SamplingMode.DEFAULT, null, true)
        }
    }

    /** The picture's pixels as stored (no orientation). */
    fun pixelsOf(image: Image): Pixels = storedFor(image, Orientation.NORMAL)

    /** Encodes pixels with a Skia encoder. */
    fun encode(pixels: Pixels, format: EncodedImageFormat, quality: Int): ByteArray =
        toImage(pixels).use { checkNotNull(it.encodeToData(format, quality)) { "Skia could not encode $format" }.bytes }

    private fun toImage(pixels: Pixels): Image =
        Image.makeRaster(ImageInfo(pixels.width, pixels.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL), pixels.rgba, pixels.width * 4)

    private fun draw(width: Int, height: Int, block: (Canvas) -> Unit): Image =
        Surface.makeRasterN32Premul(width, height).use { surface ->
            block(surface.canvas)
            surface.makeImageSnapshot()
        }

    private fun render(width: Int, height: Int, block: (Canvas) -> Unit): Pixels {
        val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        Surface.makeRaster(ImageInfo(width, height, ColorType.N32, ColorAlphaType.PREMUL)).use { surface ->
            surface.canvas.clear(Color.WHITE)
            block(surface.canvas)
            surface.makeImageSnapshot().use { snapshot ->
                Bitmap().use { bitmap ->
                    check(bitmap.allocPixels(info) && snapshot.readPixels(bitmap)) { "Could not read the drawn pixels" }
                    return Pixels(width, height, checkNotNull(bitmap.readPixels(info, width * 4, 0, 0)))
                }
            }
        }
    }

    private fun paint(r: Int, g: Int, b: Int) = Paint().apply { color = Color.makeRGB(r, g, b) }

    private fun fill(canvas: Canvas, rect: Rect, r: Int, g: Int, b: Int) = paint(r, g, b).use { canvas.drawRect(rect, it) }

    private fun matrixOf(t: AffineTransform) = Matrix33(t.scaleX, t.skewX, t.transX, t.skewY, t.scaleY, t.transY, 0f, 0f, 1f)

    /** The inverse of an affine transform. */
    private fun inverse(t: AffineTransform): AffineTransform {
        val determinant = t.scaleX * t.scaleY - t.skewX * t.skewY
        val scaleX = t.scaleY / determinant
        val skewX = -t.skewX / determinant
        val skewY = -t.skewY / determinant
        val scaleY = t.scaleX / determinant
        return AffineTransform(
            scaleX, skewX, -(scaleX * t.transX + skewX * t.transY),
            skewY, scaleY, -(skewY * t.transX + scaleY * t.transY),
        )
    }
}
