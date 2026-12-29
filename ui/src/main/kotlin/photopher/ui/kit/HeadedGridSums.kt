package photopher.ui.kit

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.v2.ScrollbarAdapter
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/**
 * Where every row of a grid with headings is, in pixels from the top of the first: the real heights added up, once, when this is
 * made. Looking a position up afterwards costs next to nothing, so scrolling can ask on every frame. Immutable.
 *
 * @param headingHeights the height of each part's heading
 * @param gap the space between two rows, a heading's included
 */
internal class HeadedGridSums(private val items: HeadedGridItems<*>, private val columns: Int, headingHeights: IntArray, cellHeight: Int, gap: Int) {
    private val cellRow = cellHeight + gap
    private val headingRows = IntArray(headingHeights.size) { headingHeights[it] + gap }

    // One more than there are parts: the last entry is where another part would start.
    private val partTops = IntArray(headingHeights.size + 1).also { tops ->
        items.parts.forEachIndexed { part, it -> tops[part + 1] = tops[part] + headingRows[part] + (it.cells + columns - 1) / columns * cellRow }
    }

    /** The height of all rows together, with no gap after the last. */
    val height: Int = (partTops.last() - gap).coerceAtLeast(0)

    /** The top of the row that [item] is in. */
    fun topOf(item: Int): Int {
        val part = items.partOf(item)
        if (part < 0) return 0
        val cell = item - items.headingItem(part) - 1
        return if (cell < 0) partTops[part] else partTops[part] + headingRows[part] + cell / columns * cellRow
    }

    /** The first item of the row at [y], and how far [y] is below that row's top. The gap under a row belongs to it. */
    fun itemAt(y: Int): GridSpot {
        val part = lastAtMost(items.parts.size, y) { partTops[it] }
        if (part < 0 || items.parts.isEmpty()) return GridSpot(0, 0)
        val heading = items.headingItem(part)
        val intoPart = y - partTops[part]
        if (intoPart < headingRows[part]) return GridSpot(heading, intoPart)
        val intoCells = intoPart - headingRows[part]
        return GridSpot(heading + 1 + intoCells / cellRow * columns, intoCells % cellRow)
    }
}

/**
 * Tells Compose's scroll bar where a grid with headings is scrolled to, and scrolls the grid where the bar is dragged, from the grid's
 * [HeadedGridSums]. The bar's usual adapter takes the number of rows to be items ÷ columns, which is only so while every
 * row is full: with headings, dragging would never reach the end or would throw the bar off its track.
 *
 * One adapter lasts as long as its grid, so a drag goes on while the grid changes. Main thread only.
 */
internal class HeadedGridScrollbarAdapter(private val state: LazyGridState) : ScrollbarAdapter {
    /** What the bar needs to know of the grid as it is laid out now: its [sums], and its padding and own height in pixels. */
    data class Layout(val sums: HeadedGridSums, val padding: Int, val viewport: Int)

    /** Set by the grid each time it changes, before it is laid out. */
    var layout: Layout? by mutableStateOf(null)

    override val scrollOffset: Double
        get() = (layout?.sums?.topOf(state.firstVisibleItemIndex) ?: 0).toDouble() + state.firstVisibleItemScrollOffset

    override val contentSize: Double get() = layout?.run { sums.height + padding }?.toDouble() ?: 0.0

    override val viewportSize: Double get() = layout?.viewport?.toDouble() ?: 0.0

    override suspend fun scrollTo(scrollOffset: Double) {
        val sums = layout?.sums ?: return
        val end = (contentSize - viewportSize).coerceAtLeast(0.0)
        val spot = sums.itemAt(scrollOffset.coerceIn(0.0, end).roundToInt())
        state.scrollToItem(spot.item, spot.offset)
    }
}
