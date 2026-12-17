package photopher.media.decode

import photopher.core.photo.PixelSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoverScalingTest {
    @Test
    fun `scales a large picture so its short side is the edge`() {
        assertEquals(PixelSize(320, 240), CoverScaling.coverSize(1600, 1200, 240))
    }

    @Test
    fun `scales a small picture up so its short side is the edge`() {
        assertEquals(PixelSize(480, 240), CoverScaling.coverSize(100, 50, 240))
    }

    @Test
    fun `takes the centre square of a landscape picture`() {
        assertEquals(IntSquare(left = 60, top = 0, side = 240), CoverScaling.centreSquare(360, 240))
    }

    @Test
    fun `takes the centre square of a portrait picture`() {
        assertEquals(IntSquare(left = 0, top = 60, side = 240), CoverScaling.centreSquare(240, 360))
    }

    @Test
    fun `rounds an odd margin down`() {
        assertEquals(IntSquare(left = 30, top = 0, side = 240), CoverScaling.centreSquare(301, 240))
    }

    @Test
    fun `fit-within scales a wide picture down to the width`() {
        assertEquals(PixelSize(1920, 1080), CoverScaling.fitWithin(4000, 2250, 1920, 1200))
    }

    @Test
    fun `fit-within scales a tall picture down to the height`() {
        assertEquals(PixelSize(810, 1080), CoverScaling.fitWithin(3000, 4000, 1920, 1080))
    }

    @Test
    fun `fit-within never scales up`() {
        assertEquals(PixelSize(320, 240), CoverScaling.fitWithin(320, 240, 1920, 1080))
    }

    @Test
    fun `at-most-pixels scales a large picture down to no more than the pixel count, keeping its shape`() {
        val size = CoverScaling.atMostPixels(8000, 6000, 24_000_000)
        assertTrue(size.width.toLong() * size.height <= 24_000_000, "$size is more than 24 megapixels")
        assertEquals(5656, size.width)
        assertEquals(4242, size.height)
    }

    @Test
    fun `at-most-pixels leaves a picture that is small enough at its own size`() {
        assertEquals(PixelSize(4000, 3000), CoverScaling.atMostPixels(4000, 3000, 24_000_000))
    }

    @Test
    fun `at-most-pixels keeps each side at least one pixel and still keeps to the count`() {
        assertEquals(PixelSize(1, 1), CoverScaling.atMostPixels(100_000, 1, 1))
    }
}
