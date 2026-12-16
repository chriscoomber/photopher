package photopher.ai.clip

import photopher.core.ports.RgbaPicture
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClipPreprocessingTest {
    private val plane = 224 * 224

    private fun solid(width: Int, height: Int, r: Int, g: Int, b: Int, a: Int = 255): RgbaPicture {
        val rgba = ByteArray(width * height * 4)
        for (i in 0 until width * height) {
            rgba[i * 4] = r.toByte(); rgba[i * 4 + 1] = g.toByte(); rgba[i * 4 + 2] = b.toByte(); rgba[i * 4 + 3] = a.toByte()
        }
        return RgbaPicture(width, height, rgba)
    }

    private fun normalised(value: Int, channel: Int) = (value / 255f - ClipPreprocessing.MEAN[channel]) / ClipPreprocessing.STD[channel]

    private fun assertNear(expected: Float, actual: Float, what: String) =
        assertTrue(abs(expected - actual) < 1e-3f, "$what: expected $expected but was $actual")

    @Test
    fun `gives three planes of 224 by 224`() {
        assertEquals(3 * plane, ClipPreprocessing.toInput(solid(300, 240, 1, 2, 3)).size)
    }

    @Test
    fun `a plain picture gives each plane the colour normalised by CLIP's mean and deviation`() {
        val input = ClipPreprocessing.toInput(solid(400, 400, 200, 100, 50))
        listOf(200, 100, 50).forEachIndexed { channel, value ->
            assertNear(normalised(value, channel), input[channel * plane], "start of plane $channel")
            assertNear(normalised(value, channel), input[channel * plane + plane - 1], "end of plane $channel")
        }
    }

    @Test
    fun `the planes are red, then green, then blue`() {
        val input = ClipPreprocessing.toInput(solid(224, 224, 255, 0, 0))
        assertNear(normalised(255, 0), input[0], "red plane")
        assertNear(normalised(0, 1), input[plane], "green plane")
        assertNear(normalised(0, 2), input[2 * plane], "blue plane")
    }

    /** Left third red, middle third green, right third blue (of a picture [width] wide). */
    private fun stripes(width: Int, height: Int): RgbaPicture {
        val rgba = ByteArray(width * height * 4)
        for (y in 0 until height) for (x in 0 until width) {
            val at = (y * width + x) * 4
            when {
                x < width / 3 -> rgba[at] = 255.toByte()
                x < 2 * width / 3 -> rgba[at + 1] = 255.toByte()
                else -> rgba[at + 2] = 255.toByte()
            }
            rgba[at + 3] = 255.toByte()
        }
        return RgbaPicture(width, height, rgba)
    }

    @Test
    fun `a wide picture is cropped to its centre`() {
        // 672 x 224: only the middle 224 columns (the green stripe) are kept.
        val input = ClipPreprocessing.toInput(stripes(672, 224))
        assertNear(normalised(255, 1), input[plane + 100], "green in the middle")
        assertNear(normalised(0, 0), input[100], "no red in the middle")
    }

    @Test
    fun `a tall picture is cropped to its centre`() {
        // Rows are the stripes here: transpose the wide case by building the picture the other way round.
        val wide = stripes(224, 672)
        val tall = RgbaPicture(224, 672, ByteArray(224 * 672 * 4).also { out ->
            for (y in 0 until 672) for (x in 0 until 224) {
                val colour = if (y < 224) 0 else if (y < 448) 1 else 2
                out[(y * 224 + x) * 4 + colour] = 255.toByte(); out[(y * 224 + x) * 4 + 3] = 255.toByte()
            }
        })
        assertEquals(wide.rgba.size, tall.rgba.size)
        val input = ClipPreprocessing.toInput(tall)
        assertNear(normalised(255, 1), input[plane + 100 * 224 + 5], "green in the middle")
        assertNear(normalised(0, 0), input[100 * 224 + 5], "no red in the middle")
    }

    @Test
    fun `alpha is ignored`() {
        assertTrue(ClipPreprocessing.toInput(solid(224, 224, 90, 80, 70, a = 0)).contentEquals(ClipPreprocessing.toInput(solid(224, 224, 90, 80, 70, a = 255))))
    }
}
