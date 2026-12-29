package photopher.ui.select

import photopher.core.photo.PhotoId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SelectionStateTest {
    private val selection = SelectionState()
    private val ticked get() = selection.photos.value
    private var opened = 0

    private fun press(id: Long) = selection.pressed(PhotoId(id)) { opened++ }
    private fun ids(vararg ids: Long) = ids.map(::PhotoId).toSet()

    @Test
    fun `she is not selecting until it starts, and a press opens the photo`() {
        assertFalse(selection.isSelecting)
        press(1)
        assertEquals(1, opened)
        assertNull(ticked)
    }

    @Test
    fun `Select starts with nothing ticked`() {
        selection.select()
        assertEquals(emptySet(), ticked)
    }

    @Test
    fun `a long-click starts with that photo ticked`() {
        selection.longPressed(PhotoId(2))
        assertEquals(ids(2), ticked)
    }

    @Test
    fun `while selecting a press ticks or unticks the photo instead of opening it`() {
        selection.select()
        for (id in 1L..3L) press(id)
        assertEquals(ids(1, 2, 3), ticked)
        press(2)
        assertEquals(ids(1, 3), ticked)
        assertEquals(0, opened)
    }

    @Test
    fun `a long-click while selecting ticks or unticks like any click`() {
        selection.select()
        press(1)
        selection.longPressed(PhotoId(2))
        assertEquals(ids(1, 2), ticked)
        selection.longPressed(PhotoId(1))
        assertEquals(ids(2), ticked)
    }

    @Test
    fun `stopping forgets what was ticked`() {
        selection.longPressed(PhotoId(1))
        selection.stop()
        assertNull(ticked)
        selection.select()
        assertEquals(emptySet(), ticked)
    }
}
