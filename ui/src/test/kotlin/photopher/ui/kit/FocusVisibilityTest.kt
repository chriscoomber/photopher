package photopher.ui.kit

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FocusVisibilityTest {
    private val focus = FocusVisibility()

    private val keysThatMoveOrPress = listOf(
        "Tab" to Key.Tab,
        "arrow up" to Key.DirectionUp,
        "arrow down" to Key.DirectionDown,
        "arrow left" to Key.DirectionLeft,
        "arrow right" to Key.DirectionRight,
        "Space" to Key.Spacebar,
        "Enter" to Key.Enter,
        "keypad Enter" to Key.NumPadEnter,
    )

    @Test
    fun `focus is hidden at first`() {
        assertFalse(focus.visible.value)
    }

    @Test
    fun `focus shows after a key that moves or presses`() {
        for ((name, key) in keysThatMoveOrPress) {
            val fresh = FocusVisibility()
            fresh.onKeyDown(key)
            assertTrue(fresh.visible.value, "after $name")
        }
    }

    @Test
    fun `focus hides after a pointer press`() {
        focus.onKeyDown(Key.Tab)
        focus.onPointerPress()
        assertFalse(focus.visible.value)
    }

    @Test
    fun `a pointer press while focus is hidden keeps it hidden`() {
        focus.onPointerPress()
        assertFalse(focus.visible.value)
    }

    @Test
    fun `focus shows again after a key that follows a pointer press`() {
        focus.onKeyDown(Key.DirectionDown)
        focus.onPointerPress()
        focus.onKeyDown(Key.Spacebar)
        assertTrue(focus.visible.value)
    }

    @Test
    fun `other keys leave focus hidden when it was hidden`() {
        for (key in listOf(Key.A, Key.Escape, Key.F4, Key.ShiftLeft, Key.Backspace)) focus.onKeyDown(key)
        assertFalse(focus.visible.value)
    }

    @Test
    fun `other keys leave focus showing when it was showing`() {
        focus.onKeyDown(Key.Tab)
        for (key in listOf(Key.A, Key.Escape, Key.F4, Key.ShiftLeft, Key.Backspace)) focus.onKeyDown(key)
        assertTrue(focus.visible.value)
    }
}
