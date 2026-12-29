package photopher.ui.kit

import kotlin.test.Test
import kotlin.test.assertEquals

class HeadedGridSumsTest {
    /** Three columns of cells 120 high, 8 apart: seven cells under a heading of 44, one under 44, three under 68. */
    private val items = HeadedGridItems(listOf(GridPart("a", 7), GridPart("b", 1), GridPart("c", 3)), ('A'..'K').toList())
    private val sums = HeadedGridSums(items, columns = 3, headingHeights = intArrayOf(44, 44, 68), cellHeight = 120, gap = 8)

    @Test
    fun `a heading takes a row of its own, and a part-filled row is a whole row`() {
        // Heading a at 0, its rows at 52, 180 and 308; heading b at 436, its row at 488; heading c at 616, its row at 692.
        val tops = listOf(0, 52, 52, 52, 180, 180, 180, 308, 436, 488, 616, 692, 692, 692)
        assertEquals(tops, (0 until items.count).map(sums::topOf))
        assertEquals(812, sums.height)
    }

    @Test
    fun `a position gives the first item of the row there and how far into the row it is`() {
        val expected = mapOf(0 to (0 to 0), 43 to (0 to 43), 51 to (0 to 51), 52 to (1 to 0), 179 to (1 to 127), 180 to (4 to 0), 308 to (7 to 0), 435 to (7 to 127), 436 to (8 to 0), 700 to (11 to 8))
        assertEquals(expected, expected.keys.associateWith { y -> sums.itemAt(y).let { it.item to it.offset } })
    }

    @Test
    fun `every position goes to an item and back to itself`() {
        for (y in 0 until sums.height) sums.itemAt(y).let { assertEquals(y, sums.topOf(it.item) + it.offset) }
    }

    @Test
    fun `with one column every cell has its own row`() {
        val one = HeadedGridSums(items, columns = 1, headingHeights = intArrayOf(10, 10, 10), cellHeight = 100, gap = 0)
        assertEquals(3 * 10 + 11 * 100, one.height)
        assertEquals(10 + 7 * 100 + 10, one.topOf(9))
    }

    @Test
    fun `an empty grid has no height and stays at its start`() {
        val none = HeadedGridSums(HeadedGridItems(emptyList(), emptyList<Char>()), columns = 3, headingHeights = intArrayOf(), cellHeight = 120, gap = 8)
        assertEquals(0, none.height)
        assertEquals(0, none.topOf(0))
        assertEquals(GridSpot(0, 0), none.itemAt(50))
    }
}
