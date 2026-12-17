package photopher.ui.nav

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KeyRoutingTest {
    @Test
    fun `Escape inside a group goes up`() {
        assertEquals(RoutedAction.Up, KeyRouting.route(BackInput.ESCAPE, atTopLevel = false, locked = false))
    }

    @Test
    fun `the mouse's back button inside a group goes up`() {
        assertEquals(RoutedAction.Up, KeyRouting.route(BackInput.MOUSE_BACK, atTopLevel = false, locked = false))
    }

    @Test
    fun `at the top level neither does anything`() {
        for (input in BackInput.entries) assertNull(KeyRouting.route(input, atTopLevel = true, locked = false), "$input")
    }

    @Test
    fun `during a lock neither does anything`() {
        for (input in BackInput.entries) {
            assertNull(KeyRouting.route(input, atTopLevel = false, locked = true), "$input")
            assertNull(KeyRouting.route(input, atTopLevel = true, locked = true), "$input")
        }
    }
}
