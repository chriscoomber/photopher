package photopher.ui.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A row across the whole width with [start] at its left and [end] at its right. When they don't fit beside each other, [end]
 * moves as a whole to a row of its own, still at the right; only one that is too wide for a whole row has to wrap by itself.
 */
@Composable
internal fun StartEndRow(gap: Dp, rowGap: Dp, start: @Composable () -> Unit, end: @Composable () -> Unit) {
    // Not a FlowRow: that keeps the end group on the first row for as long as its narrowest form fits, and squeezes it there.
    Layout(content = { Box { start() }; Box { end() } }, modifier = Modifier.fillMaxWidth()) { (startPart, endPart), constraints ->
        val width = constraints.maxWidth
        val wanted = startPart.maxIntrinsicWidth(Constraints.Infinity) + gap.roundToPx() + endPart.maxIntrinsicWidth(Constraints.Infinity)
        val loose = Constraints(maxWidth = width)
        val placedStart = startPart.measure(loose)
        val placedEnd = endPart.measure(loose)
        if (wanted <= width) {
            val height = maxOf(placedStart.height, placedEnd.height)
            layout(width, height) {
                placedStart.place(0, (height - placedStart.height) / 2)
                placedEnd.place(width - placedEnd.width, (height - placedEnd.height) / 2)
            }
        } else {
            val endTop = placedStart.height + rowGap.roundToPx()
            layout(width, endTop + placedEnd.height) {
                placedStart.place(0, 0)
                placedEnd.place(width - placedEnd.width, endTop)
            }
        }
    }
}

/**
 * A screen's [bar], its [pathRow] under that, and its [grid] in all the height that is left. The grid always keeps room for
 * about one row of photos: under a very long path in a small window the path row scrolls by itself instead of pushing the
 * photos out of the window.
 */
@Composable
fun BarsOverGrid(modifier: Modifier, bar: @Composable BoxScope.() -> Unit, pathRow: @Composable BoxScope.() -> Unit, grid: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    Layout(
        content = {
            Box { bar() }
            Box {
                Box(Modifier.fillMaxWidth().verticalScroll(scroll)) { pathRow() }
                if (scroll.canScrollForward || scroll.canScrollBackward) {
                    Box(Modifier.matchParentSize()) { KitScrollbar(rememberScrollbarAdapter(scroll)) }
                }
            }
            Box(propagateMinConstraints = true) { grid() }
        },
        modifier = modifier,
    ) { (barPart, pathPart, gridPart), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val placedBar = barPart.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = height))
        val pathRoom = (height - placedBar.height - MIN_GRID_HEIGHT.roundToPx()).coerceAtLeast(0)
        val placedPath = pathPart.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = pathRoom))
        val gridTop = placedBar.height + placedPath.height
        val placedGrid = gridPart.measure(Constraints.fixed(width, (height - gridTop).coerceAtLeast(0)))
        layout(width, height) {
            placedBar.place(0, 0)
            placedPath.place(0, placedBar.height)
            placedGrid.place(0, gridTop)
        }
    }
}

private val MIN_GRID_HEIGHT = 140.dp
