package photopher.media.decode

import photopher.core.photo.PixelSize
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
