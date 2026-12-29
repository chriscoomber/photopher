package photopher.ui.kit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HeadedGridItemsTest {
    /** Items by number: 0 heading May, 1 a, 2 b, 3 heading April, 4 c, 5 heading March, 6 d, 7 e. */
    private val before = grid("May" to "ab", "April" to "c", "March" to "de")

    private fun grid(vararg parts: Pair<String, String>) =
        HeadedGridItems(parts.map { (key, cells) -> GridPart(key, cells.length) }, parts.flatMap { it.second.toList() })

    @Test
    fun `items are each heading followed by its cells`() {
        assertEquals(8, before.count)
        assertEquals(listOf(0, 0, 0, 1, 1, 2, 2, 2), (0 until 8).map(before::partOf))
        assertEquals(listOf(0, 3, 5), (0 until 3).map(before::headingItem))
        assertEquals(listOf('a', 'c', 'd'), (0 until 3).map { before.cells[before.firstCell(it)] })
    }

    @Test
    fun `at the very top it stays at the top, under whatever came there`() {
        val after = grid("June" to "z", "May" to "ab", "April" to "c", "March" to "de")
        assertEquals(GridSpot(0, 0), after.spotAfter(before, GridSpot(0, 0)))
    }

    @Test
    fun `further down the first item in view keeps its place, with cells and headings added above it`() {
        val after = grid("June" to "z", "May" to "abx", "April" to "c", "March" to "de")
        assertEquals(GridSpot(9, 30), after.spotAfter(before, GridSpot(6, 30)), "d")
        assertEquals(GridSpot(6, 5), after.spotAfter(before, GridSpot(3, 5)), "the heading April")
        assertEquals(GridSpot(2, 5), after.spotAfter(before, GridSpot(0, 5)), "just off the top is not the top")
    }

    @Test
    fun `when the first item in view is gone, the next one still there takes its place`() {
        assertEquals(GridSpot(3, 7), grid("May" to "ab", "March" to "de").spotAfter(before, GridSpot(3, 7)), "April and c gone: the heading March")
        assertEquals(GridSpot(6, 7), grid("May" to "ab", "April" to "c", "March" to "e").spotAfter(before, GridSpot(6, 7)), "d gone: e")
    }

    @Test
    fun `when nothing from there on is left it asks for nothing`() {
        assertNull(grid("May" to "ab").spotAfter(before, GridSpot(3, 7)))
    }
}
