package photopher.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import photopher.ui.theme.Theme

/** The words of a heading in a [KitHeadedGrid]: its [text], one short line, and under it a [reason], as long as it needs to be, if any. */
data class HeadingWords(val text: String, val reason: String? = null)

/**
 * A lazy grid like [KitScrollingGrid], whose cells come in [parts], each starting on a new row under a heading across the whole
 * width. The cells are [cells], in order; [cellKey] names each for the lazy grid and [cell] draws it, [cellSize] square.
 * [headingOf] gives a part's words; only headings near the view are asked for them. [reasonOf] gives the reason among those words
 * on its own, for every part, as it decides how tall the heading is.
 *
 * When [parts] and [cells] change, a grid at its very top stays there and shows what is new; anywhere else the first item in view
 * stays where it is, however many came before it. The lists must be new ones then, not changed in place.
 *
 * The heights of the headings are worked out here, and given to the headings as well as to the scroll bar's [HeadedGridSums], so
 * the two can't differ. [bar] tells the scroll bar where the grid is. That is done again only for other lists, another width or another appearance, never while scrolling.
 */
@Composable
internal fun <T : Any> KitHeadedGrid(
    state: LazyGridState,
    parts: List<GridPart>,
    cells: List<T>,
    cellKey: (T) -> Any,
    reasonOf: (GridPart) -> String?,
    headingOf: @Composable (GridPart) -> HeadingWords,
    cellSize: Dp,
    gap: Dp,
    padding: PaddingValues,
    bar: HeadedGridScrollbarAdapter = remember(state) { HeadedGridScrollbarAdapter(state) },
    cell: @Composable (T) -> Unit,
) {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val measurer = rememberTextMeasurer()
    val styles = HeadingStyles(styleOf(TextKind.HEADING), styleOf(TextKind.BODY), Theme.spacing.s4)
    val items = remember(parts, cells) { HeadedGridItems(parts, cells) }
    val columns = remember(cellSize) { GridCells.FixedSize(cellSize) }
    KeepInView(state, items)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewport = constraints.maxHeight
        val width = with(density) {
            constraints.maxWidth - padding.calculateStartPadding(direction).roundToPx() - padding.calculateEndPadding(direction).roundToPx()
        }.coerceAtLeast(0)
        // The grid's own way of choosing its columns, asked with the same width.
        val columnWidths = remember(columns, width, density, gap) {
            with(density) { with(columns) { calculateCrossAxisCellSizes(width, gap.roundToPx()) } }
        }
        // A heading is as wide as the columns and the gaps between them, which is less than the grid's width when that isn't
        // a whole number of columns.
        val lineWidth = columnWidths.sum() + with(density) { gap.roundToPx() } * (columnWidths.size - 1)
        val reasons = parts.map(reasonOf)
        val headingHeights = remember(reasons, lineWidth, density, styles) {
            val byReason = reasons.distinct().associateWith { styles.heightOf(it, lineWidth, measurer, density) }
            IntArray(reasons.size) { byReason.getValue(reasons[it]) }
        }
        val sums = remember(items, headingHeights, columnWidths, density, cellSize, gap) {
            with(density) { HeadedGridSums(items, columnWidths.size, headingHeights, cellSize.roundToPx(), gap.roundToPx()) }
        }
        val around = with(density) { padding.calculateTopPadding().roundToPx() + padding.calculateBottomPadding().roundToPx() }
        SideEffect { bar.layout = HeadedGridScrollbarAdapter.Layout(sums, around, viewport) }
        LazyVerticalGrid(
            columns = columns,
            state = state,
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier.fillMaxSize(),
        ) {
            parts.forEachIndexed { index, part ->
                item(key = part.key, span = { GridItemSpan(maxLineSpan) }, contentType = HEADING) {
                    val words = headingOf(part)
                    SectionHeading(words.text, words.reason, Modifier.height(with(density) { headingHeights[index].toDp() }))
                }
                val first = items.firstCell(index)
                items(part.cells, key = { cellKey(cells[first + it]) }, contentType = { CELL }) { place ->
                    Box(Modifier.height(cellSize)) { cell(cells[first + place]) }
                }
            }
        }
        BarWhileItScrolls(state, bar)
    }
}

/** The scroll bar while there is something to scroll to. A part of its own, so that coming and going draws nothing else again. */
@Composable
private fun BoxScope.BarWhileItScrolls(state: LazyGridState, bar: HeadedGridScrollbarAdapter) {
    if (state.canScrollForward || state.canScrollBackward) KitScrollbar(bar)
}

/**
 * Keeps what is in view where it is when [items] change. The lazy grid does this by itself only for items close to where they
 * were, so not when hundreds come before them at once; and at the top it would keep the old first item instead of showing what is new.
 */
@Composable
private fun <T : Any> KeepInView(state: LazyGridState, items: HeadedGridItems<T>) {
    val last = remember(state) { LastItems(items) }
    // After the new items are in place, and before they are laid out, so no frame shows them anywhere else.
    SideEffect {
        val old = last.items
        if (old === items) return@SideEffect
        last.items = items
        val spot = Snapshot.withoutReadObservation { GridSpot(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset) }
        items.spotAfter(old, spot)?.let { state.requestScrollToItem(it.item, it.offset) }
    }
}

/** The items the grid showed last. Not state: nothing is drawn from it. */
private class LastItems<T : Any>(var items: HeadedGridItems<T>)

/** What decides how tall a [SectionHeading] is: its type styles and the room [above] it. */
private data class HeadingStyles(val text: TextStyle, val reason: TextStyle, val above: Dp) {
    /** The height, in pixels, of a heading of one line with [reasonWords] under it, wrapped at [width]. */
    fun heightOf(reasonWords: String?, width: Int, measurer: TextMeasurer, density: Density): Int {
        val line = measurer.measure("0", text, density = density).size.height
        val under = reasonWords?.let { measurer.measure(it, reason, constraints = Constraints(maxWidth = width), density = density).size.height } ?: 0
        return with(density) { above.roundToPx() } + line + under
    }
}

private const val HEADING = "heading"
private const val CELL = "cell"
