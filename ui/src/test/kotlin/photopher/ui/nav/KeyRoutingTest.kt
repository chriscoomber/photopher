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
    fun `in the left-out images no key and no back button does anything`() {
        for (input in BackInput.entries) assertNull(KeyRouting.route(input, Where.LEFT_OUT_IMAGES, locked = false), "$input")
        for (key in PhotoKey.entries) assertNull(KeyRouting.route(key, Where.LEFT_OUT_IMAGES, locked = false), "$key")
    }

    @Test
    fun `while selecting Escape stops selecting, and the mouse's back button only moves`() {
        for (where in listOf(Where.TOP_LEVEL, Where.INSIDE_A_GROUP, Where.ALBUM)) {
            assertEquals(RoutedAction.StopSelecting, KeyRouting.route(BackInput.ESCAPE, where, locked = false, selecting = true), "$where")
        }
        assertEquals(RoutedAction.Up, KeyRouting.route(BackInput.MOUSE_BACK, Where.INSIDE_A_GROUP, locked = false, selecting = true))
        for (where in listOf(Where.TOP_LEVEL, Where.ALBUM)) {
            assertNull(KeyRouting.route(BackInput.MOUSE_BACK, where, locked = false, selecting = true), "$where")
        }
        for (input in BackInput.entries) assertNull(KeyRouting.route(input, Where.INSIDE_A_GROUP, locked = true, selecting = true), "$input")
    }

    @Test
    fun `during a lock nothing does anything`() {
        for (where in Where.entries) {
            for (input in BackInput.entries) assertNull(KeyRouting.route(input, where, locked = true), "$input in $where")
            for (key in PhotoKey.entries) assertNull(KeyRouting.route(key, where, locked = true), "$key in $where")
        }
    }
}

class DialogKeyRoutingTest {
    @Test
    fun `Escape in a dialog is its safe button`() {
        assertEquals(RoutedAction.DialogSafe, KeyRouting.routeInDialog(DialogKey.ESCAPE, mainEnabled = false, locked = false))
    }

    @Test
    fun `Enter in a dialog is its main button when that works`() {
        assertEquals(RoutedAction.DialogMain, KeyRouting.routeInDialog(DialogKey.ENTER, mainEnabled = true, locked = false))
    }

    @Test
    fun `Enter does nothing while the main button is greyed out`() {
        assertEquals(null, KeyRouting.routeInDialog(DialogKey.ENTER, mainEnabled = false, locked = false))
    }

    @Test
    fun `during a lock Escape and Enter do nothing`() {
        assertEquals(null, KeyRouting.routeInDialog(DialogKey.ESCAPE, mainEnabled = true, locked = true))
        assertEquals(null, KeyRouting.routeInDialog(DialogKey.ENTER, mainEnabled = true, locked = true))
    }

    @Test
    fun `in an album nothing leads up or back, and the photo view's keys do nothing`() {
        for (input in BackInput.entries) assertNull(KeyRouting.route(input, Where.ALBUM, locked = false), "$input")
        for (key in PhotoKey.entries) assertNull(KeyRouting.route(key, Where.ALBUM, locked = false), "$key")
    }
}
