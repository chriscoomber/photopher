package photopher.ui.kit

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaceBreaksTest {
    @Test
    fun `a place may break after each separator`() {
        assertEquals("C:\\\u200BUsers\\\u200BMum", PlaceBreaks.breakable("C:\\Users\\Mum"))
    }

    @Test
    fun `forward slashes count as separators too`() {
        assertEquals("/\u200Bhome/\u200Bmum", PlaceBreaks.breakable("/home/mum"))
    }

    @Test
    fun `a place with no separator is kept as it is`() {
        assertEquals("Photos", PlaceBreaks.breakable("Photos"))
    }
}
