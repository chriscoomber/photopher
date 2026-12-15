package photopher.media

import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import photopher.core.ports.RgbaPicture
import kotlin.test.assertTrue

/** Small helpers shared by the media tests: pictures made with Skia in the test, and pixel checks. */
object TestPictures {
    /** A [width] x [height] picture whose left half is [left] and right half is [right], as RGBA. */
    fun twoColours(width: Int, height: Int, left: Int, right: Int): RgbaPicture {
        val rgba = ByteArray(width * height * 4)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val colour = if (x < width / 2) left else right
                val at = (y * width + x) * 4
                rgba[at] = (colour shr 16).toByte()
                rgba[at + 1] = (colour shr 8).toByte()
                rgba[at + 2] = colour.toByte()
                rgba[at + 3] = 0xFF.toByte()
            }
        }
        return RgbaPicture(width, height, rgba)
    }

    /** A solid [colour] picture encoded in [format] by Skia. */
    fun encoded(width: Int, height: Int, colour: Int, format: EncodedImageFormat, quality: Int = 90): ByteArray =
        Surface.makeRasterN32Premul(width, height).use { surface ->
            surface.canvas.clear(colour)
            surface.makeImageSnapshot().use { image -> checkNotNull(image.encodeToData(format, quality)).bytes }
        }

    /** A picture with a red left half and a blue right half, encoded in [format]. */
    fun redBlueEncoded(width: Int, height: Int, format: EncodedImageFormat, quality: Int = 90): ByteArray =
        Surface.makeRasterN32Premul(width, height).use { surface ->
            surface.canvas.clear(Color.makeRGB(255, 0, 0))
            Paint().use { paint ->
                paint.color = Color.makeRGB(0, 0, 255)
                surface.canvas.drawRect(Rect.makeLTRB(width / 2f, 0f, width.toFloat(), height.toFloat()), paint)
            }
            surface.makeImageSnapshot().use { image -> checkNotNull(image.encodeToData(format, quality)).bytes }
        }

    fun rgb(r: Int, g: Int, b: Int): Int = Color.makeRGB(r, g, b)

    /** Asserts the pixel at ([x], [y]) is within 40 per channel of the expected colour. */
    fun assertPixelNear(picture: RgbaPicture, x: Int, y: Int, r: Int, g: Int, b: Int, what: String = "") {
        val at = (y * picture.width + x) * 4
        val actual = listOf(0, 1, 2).map { picture.rgba[at + it].toInt() and 0xFF }
        val expected = listOf(r, g, b)
        assertTrue(
            actual.zip(expected).all { (a, e) -> kotlin.math.abs(a - e) <= 40 },
            "$what pixel ($x, $y) was ${actual.joinToString(",", "(", ")")}, expected about ${expected.joinToString(",", "(", ")")}",
        )
    }
}
