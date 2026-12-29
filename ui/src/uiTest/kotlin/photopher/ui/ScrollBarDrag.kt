package photopher.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performMouseInput
import kotlin.math.abs
import kotlin.test.assertTrue

/**
 * Drags the scroll bar of the one lazy grid on screen by the mouse, and reads from the pixels where the bar really is, so that
 * a test sees what a user sees. The tops and pointer places are in pixels from the top of the grid.
 */
@OptIn(ExperimentalTestApi::class)
class ScrollBarDrag(private val test: DesktopComposeUiTest, private val grid: SemanticsMatcher = hasScrollToIndexAction()) {
    private val bounds get() = test.onNode(grid).fetchSemanticsNode().boundsInRoot
    private var pointer = 0f

    /** Where on the bar the pointer holds it. */
    private var hold = 0f

    /** The height of the track, which is the grid's. */
    val track: Int get() = bounds.height.toInt()

    /** The part of the track the bar covers now. */
    fun bar(): IntRange {
        val area = bounds
        val picture = test.onAllNodes(isRoot())[0].captureToImage().toPixelMap()
        val x = area.right.toInt() - BAR_MIDDLE
        val top = area.top.toInt()
        // The bar's round ends leave the track's colour only beside its middle, so the track is what the first or last pixel isn't.
        val rows = 0 until area.height.toInt()
        val colours = rows.map { picture[x, top + it] }
        val trackColour = colours.groupingBy { it }.eachCount().maxBy { it.value }.key
        val covered = rows.filter { colours[it] != trackColour }
        check(covered.isNotEmpty()) { "the scroll bar is not on its track" }
        return covered.first()..covered.last()
    }

    /** Presses the mouse button on the middle of the bar. */
    fun grab() {
        val now = bar()
        pointer = (now.first + now.last) / 2f
        hold = pointer - now.first
        mouse { moveTo(at()); press() }
    }

    fun letGo() = mouse { release() }

    /** Moves the pointer by [by] and says how far the bar now is from under the place it is held at. */
    fun move(by: Float): Float {
        pointer += by
        mouse { moveTo(at()) }
        return bar().first + hold - pointer
    }

    /** Whether the pointer is where the bar, held where it is, can be: not past an end of the track. */
    fun withinTrack(): Boolean = pointer - hold >= 0 && pointer + hold <= track

    /**
     * Drags from here to [down]'s end and a bit further, [step] pixels at a time, and lets go. The bar must stay within
     * [slack] of the place it is held at all the way, and never come out from under the pointer.
     */
    fun toEnd(down: Boolean, step: Float, slack: Float) {
        grab()
        val goal = if (down) track + PAST_END else -PAST_END
        while (if (down) pointer < goal else pointer > goal) {
            val off = move(if (down) step else -step)
            if (withinTrack()) assertTrue(abs(off) <= slack, "the bar is $off from where it is held, at $pointer of $track")
        }
        letGo()
        val end = bar()
        assertTrue(if (down) end.last >= track - 2 else end.first <= 1, "the bar ends at $end of $track")
    }

    private fun at() = Offset(bounds.right - BAR_MIDDLE, bounds.top + pointer)

    private fun mouse(body: androidx.compose.ui.test.MouseInjectionScope.() -> Unit) {
        test.onAllNodes(isRoot())[0].performMouseInput(body)
        test.waitForIdle()
    }

    private companion object {
        const val BAR_MIDDLE = 6
        const val PAST_END = 30f
    }
}
