package photopher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.appearance.Appearance
import photopher.ui.kit.GridPart
import photopher.ui.kit.HeadedGridScrollbarAdapter
import photopher.ui.kit.HeadingWords
import photopher.ui.kit.KitHeadedGrid
import photopher.ui.kit.PhotoTile
import photopher.ui.kit.SectionHeading
import photopher.ui.kit.headingHeights
import photopher.ui.theme.PhotopherTheme
import photopher.ui.theme.Theme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The grid with headings by itself: its position sums against what is really laid out, and dragging while it changes. */
@OptIn(ExperimentalTestApi::class)
class HeadedGridUiTest {
    /** A grid on screen whose lists, width and appearance a test can change. Cells are numbers; the last part has a reason. */
    private class Shown(months: List<Int>, width: Dp = 800.dp) {
        var width by mutableStateOf(width)
        var parts by mutableStateOf(partsOf(months))
        var cells by mutableStateOf((0 until months.sum()).toList())
        val state = LazyGridState()
        val bar = HeadedGridScrollbarAdapter(state)

        fun change(parts: List<GridPart>, cells: List<Int>) = Snapshot.withMutableSnapshot { this.parts = parts; this.cells = cells }

        /** The key and the top of the first item in view. */
        fun first(): Pair<Any, Int> = state.layoutInfo.visibleItemsInfo.first { it.index == state.firstVisibleItemIndex }.let { it.key to it.offset.y }

        /** Every item laid out is where the sums say it is, and as tall as they take it to be. */
        fun assertSumsAreRight(what: String) {
            val layout = checkNotNull(bar.layout)
            val info = state.layoutInfo
            assertTrue(info.visibleItemsInfo.isNotEmpty(), what)
            for (item in info.visibleItemsInfo) {
                assertEquals(item.offset.y + bar.scrollOffset.roundToInt(), layout.sums.topOf(item.index), "$what: the top of item ${item.index}")
                val next = item.index + 1
                if (next < info.totalItemsCount && layout.sums.topOf(next) > layout.sums.topOf(item.index)) {
                    assertEquals(item.size.height + info.mainAxisItemSpacing, layout.sums.topOf(next) - layout.sums.topOf(item.index), "$what: the row of item ${item.index}")
                }
            }
            assertEquals(info.viewportSize.height, layout.viewport, what)
            if (!state.canScrollForward) assertEquals(bar.contentSize - bar.viewportSize, bar.scrollOffset, "$what: the end")
        }
    }

    private fun DesktopComposeUiTest.show(shown: Shown, appearance: Appearance = Appearance.DEFAULT, scale: Float = 1f): Shown {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(scale)) {
                PhotopherTheme(appearance) {
                    Box(Modifier.width(shown.width).fillMaxHeight()) {
                        KitHeadedGrid(
                            state = shown.state, parts = shown.parts, cells = shown.cells, cellKey = { it },
                            reasonOf = { if (it.key == LAST) REASON else null },
                            headingOf = { HeadingWords("Month ${it.key}", REASON.takeIf { _ -> it.key == LAST }) },
                            cellSize = Theme.sizes.photoTile, gap = 8.dp, padding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                            bar = shown.bar,
                        ) { PhotoTile(null, ticked = null, onPress = {}, onLongPress = {}) }
                    }
                }
            }
        }
        waitForIdle()
        return shown
    }

    private fun DesktopComposeUiTest.assertRightAllTheWay(shown: Shown, what: String) {
        val end = shown.bar.contentSize - shown.bar.viewportSize
        for (share in listOf(0.0, 0.11, 0.37, 0.5, 0.83, 0.97, 1.0)) {
            runOnIdle { kotlinx.coroutines.runBlocking { shown.bar.scrollTo(end * share) } }
            waitForIdle()
            assertTrue(abs(shown.bar.scrollOffset - end * share) <= 0.5, "$what: asked for ${end * share}, went to ${shown.bar.scrollOffset}")
            shown.assertSumsAreRight("$what at $share")
        }
        assertFalse(shown.state.canScrollForward, "$what: the end is reached")
    }

    @Test
    fun `the sums equal the laid-out grid in every appearance and width, with the reason on one line or wrapped`() {
        for ((name, appearance) in appearanceCombinations) runDesktopComposeUiTest(1300, 640) {
            val shown = show(Shown(UNEVEN), appearance)
            val heights = mutableSetOf<Int>()
            // Resized while it is on screen, so the number of columns changes: two, three, six and nine.
            for (width in listOf(300, 420, 800, 1300)) {
                shown.width = width.dp
                waitForIdle()
                assertRightAllTheWay(shown, "$name, $width wide")
                heights += heightOfLastHeading(shown)
                assertNoTextClipped()
            }
            assertTrue(heights.size > 1, "$name: the reason wraps when narrow: $heights")
        }
    }

    /** Scrolls to the heading with the reason, and gives its height. */
    private fun DesktopComposeUiTest.heightOfLastHeading(shown: Shown): Int {
        runOnIdle { kotlinx.coroutines.runBlocking { shown.state.scrollToItem(shown.parts.dropLast(1).sumOf { it.cells + 1 }) } }
        waitForIdle()
        return shown.state.layoutInfo.visibleItemsInfo.first { it.key == LAST }.size.height
    }

    @Test
    fun `the reason is never cut off, also where the columns leave much of the width unused`() {
        val cutOff = mutableListOf<String>()
        for ((name, appearance) in appearanceCombinations) runDesktopComposeUiTest(800, 640) {
            val shown = show(Shown(UNEVEN), appearance)
            for (width in 280..800 step 8) {
                shown.width = width.dp
                waitForIdle()
                heightOfLastHeading(shown)
                if (runCatching { assertNoTextClipped() }.isFailure) cutOff += "$name, $width wide"
            }
        }
        assertEquals(emptyList(), cutOff, "where a text is cut off")
    }

    @Test
    fun `the worked-out height of a heading is the height it takes, also when its text wraps`() {
        val long = HeadingWords("Photos taken with a camera whose name goes on and on, and then on some more", REASON)
        for ((name, appearance) in appearanceCombinations) for (scale in listOf(1f, 1.1f, 1.25f, 1.5f, 2f)) runDesktopComposeUiTest(1300, 640) {
            var width by mutableStateOf(248)
            val worked = mutableListOf<Int>()
            var taken = 0
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(scale)) {
                    PhotopherTheme(appearance) {
                        worked += headingHeights(listOf(long), width).single()
                        Layout({ SectionHeading(long.text, long.reason) }) { content, _ ->
                            taken = content.single().measure(Constraints(maxWidth = width)).height
                            layout(width, taken) {}
                        }
                    }
                }
            }
            for (next in listOf(248, 376, 760, 1272)) {
                width = next
                waitForIdle()
                assertEquals(taken, worked.last(), "$name at $scale, $next wide")
            }
            assertTrue(worked.distinct().size > 1, "$name at $scale: it wraps when narrow")
        }
    }

    @ParameterizedTest
    @ValueSource(floats = [1.25f, 1.5f, 2f, 1.1f])
    fun `at other display scalings the sums equal the laid-out grid and the bar stays under the pointer to both ends`(scale: Float) =
        runDesktopComposeUiTest((800 * scale).toInt(), (520 * scale).toInt()) {
            val shown = show(Shown(UNEVEN), scale = scale)
            assertRightAllTheWay(shown, "at $scale")
            runOnIdle { kotlinx.coroutines.runBlocking { shown.state.scrollToItem(0) } }
            val drag = ScrollBarDrag(this)
            drag.toEnd(down = true, step = 7f, slack = 2f)
            assertFalse(shown.state.canScrollForward)
            drag.toEnd(down = false, step = 7f, slack = 2f)
            assertFalse(shown.state.canScrollBackward)
        }

    @Test
    fun `cells and headings arriving during a drag leave the first in view in place, and the drag goes on to the end`() = runDesktopComposeUiTest(800, 520) {
        val shown = show(Shown(UNEVEN))
        val drag = ScrollBarDrag(this)
        drag.grab()
        repeat(40) { drag.move(5f) }
        val before = shown.first()
        // Two new months above with 900 cells, 30 more in the first month, and a month taken out below.
        val more = (10_000 until 10_930).toList()
        val old = shown.parts
        runOnIdle {
            shown.change(
                listOf(GridPart("new 1", 600), GridPart("new 2", 300), old[0].copy(cells = old[0].cells + 30)) + old.drop(1).dropLast(2) + old.last(),
                more + shown.cells.take(shown.cells.size - old[old.size - 2].cells - old.last().cells) + shown.cells.takeLast(old.last().cells),
            )
        }
        waitForIdle()
        assertEquals(before, shown.first())
        shown.assertSumsAreRight("after the arrival")
        // What is in view stays, so the bar itself moves on its track. From here it follows the pointer from where it now is.
        val offset = drag.move(1f)
        while (drag.withinTrack()) {
            val now = drag.move(5f)
            if (drag.bar().last < drag.track - 1) assertTrue(abs(now - offset) <= 2f, "first $offset from the pointer, then $now")
        }
        repeat(60) { drag.move(5f) }
        drag.letGo()
        assertFalse(shown.state.canScrollForward, "the end is reached")
        drag.toEnd(down = false, step = 9f, slack = 1.5f)
        assertFalse(shown.state.canScrollBackward)
    }

    @Test
    fun `at the very top the grid stays there and shows what is new`() = runDesktopComposeUiTest(800, 520) {
        val shown = show(Shown(UNEVEN))
        runOnIdle { shown.change(listOf(GridPart("new", 2)) + shown.parts, listOf(-1, -2) + shown.cells) }
        waitForIdle()
        assertEquals("new", shown.first().first)
        assertFalse(shown.state.canScrollBackward)
    }

    private companion object {
        const val LAST = "last"
        const val REASON = "These photos don't have the date they were taken saved in them."
        val UNEVEN = listOf(3, 1, 40, 7, 210, 1, 1, 1, 96, 14, 333, 2, 58, 61)

        fun partsOf(months: List<Int>) = months.mapIndexed { index, cells -> GridPart(if (index == months.lastIndex) LAST else "month $index", cells) }
    }
}
