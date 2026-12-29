package photopher.ui.kit

import kotlin.test.Test
import kotlin.test.assertEquals

class EdgeStripsTest {
    private fun sideAt(x: Float, y: Float) = EdgeStrips.sideAt(x, y, windowWidth = 1024f, stripWidth = 120f, stripTop = 76f)

    @Test
    fun `the strips run along the left and right edges, below the way out at the top`() {
        assertEquals(EdgeSide.LEFT, sideAt(0f, 76f))
        assertEquals(EdgeSide.LEFT, sideAt(119f, 639f))
        assertEquals(EdgeSide.RIGHT, sideAt(904f, 300f))
        assertEquals(EdgeSide.RIGHT, sideAt(1023f, 300f))
        for ((x, y) in listOf(120f to 300f, 903f to 300f, 512f to 300f, 10f to 75f, 1000f to 20f)) assertEquals(null, sideAt(x, y), "$x, $y")
    }
}
