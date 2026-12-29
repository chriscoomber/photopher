package photopher.ui.fullwindow

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.ui.kit.EdgeSide
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class EdgeControlsStateTest {
    private val none = emptySet<EdgeSide>()

    @Test
    fun `a control comes at once and goes 300 ms after the pointer has left its edge`() = runTest {
        val state = EdgeControlsState(backgroundScope)
        assertEquals(none, state.shown.value)
        state.pointerAt(EdgeSide.LEFT)
        assertEquals(setOf(EdgeSide.LEFT), state.shown.value)
        advanceTimeBy(5_000)
        assertEquals(setOf(EdgeSide.LEFT), state.shown.value)
        state.pointerAt(null)
        advanceTimeBy(300)
        assertEquals(setOf(EdgeSide.LEFT), state.shown.value)
        runCurrent()
        assertEquals(none, state.shown.value)
    }

    @Test
    fun `a pointer that wobbles over the inner side of the strip doesn't make it go`() = runTest {
        val state = EdgeControlsState(backgroundScope)
        repeat(5) {
            state.pointerAt(EdgeSide.RIGHT)
            advanceTimeBy(100)
            state.pointerAt(null)
            advanceTimeBy(200)
            assertEquals(setOf(EdgeSide.RIGHT), state.shown.value)
        }
    }

    @Test
    fun `moving about away from the edges doesn't put off the going`() = runTest {
        val state = EdgeControlsState(backgroundScope)
        state.pointerAt(EdgeSide.LEFT)
        repeat(4) {
            state.pointerAt(null)
            advanceTimeBy(100)
        }
        assertEquals(none, state.shown.value)
    }

    @Test
    fun `each side goes by itself when the pointer crosses to the other`() = runTest {
        val state = EdgeControlsState(backgroundScope)
        state.pointerAt(EdgeSide.LEFT)
        state.pointerAt(EdgeSide.RIGHT)
        advanceTimeBy(301)
        assertEquals(setOf(EdgeSide.RIGHT), state.shown.value)
    }
}
