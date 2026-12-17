package photopher.ui.nav

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KeyRoutingTest {
    @Test
    fun `Escape inside a group goes up`() {
        assertEquals(RoutedAction.Up, KeyRouting.route(BackInput.ESCAPE, Where.INSIDE_A_GROUP, locked = false))
    }

    @Test
    fun `the mouse's back button inside a group goes up`() {
        assertEquals(RoutedAction.Up, KeyRouting.route(BackInput.MOUSE_BACK, Where.INSIDE_A_GROUP, locked = false))
    }

    @Test
    fun `at the top level neither does anything`() {
        for (input in BackInput.entries) assertNull(KeyRouting.route(input, Where.TOP_LEVEL, locked = false), "$input")
    }

    @Test
    fun `in the photo view Escape and the mouse's back button go back`() {
        for (input in BackInput.entries) assertEquals(RoutedAction.Back, KeyRouting.route(input, Where.PHOTO_VIEW, locked = false), "$input")
    }

    @Test
    fun `in the photo view the arrows step and Ctrl+C copies`() {
        assertEquals(RoutedAction.Previous, KeyRouting.route(PhotoKey.LEFT_ARROW, Where.PHOTO_VIEW, locked = false))
        assertEquals(RoutedAction.Next, KeyRouting.route(PhotoKey.RIGHT_ARROW, Where.PHOTO_VIEW, locked = false))
        assertEquals(RoutedAction.Copy, KeyRouting.route(PhotoKey.CTRL_C, Where.PHOTO_VIEW, locked = false))
    }

    @Test
    fun `outside the photo view the arrows and Ctrl+C do nothing`() {
        for (key in PhotoKey.entries) {
            assertNull(KeyRouting.route(key, Where.TOP_LEVEL, locked = false), "$key")
            assertNull(KeyRouting.route(key, Where.INSIDE_A_GROUP, locked = false), "$key")
        }
    }

    @Test
    fun `during a lock nothing does anything`() {
        for (where in Where.entries) {
            for (input in BackInput.entries) assertNull(KeyRouting.route(input, where, locked = true), "$input in $where")
            for (key in PhotoKey.entries) assertNull(KeyRouting.route(key, where, locked = true), "$key in $where")
        }
    }
}
