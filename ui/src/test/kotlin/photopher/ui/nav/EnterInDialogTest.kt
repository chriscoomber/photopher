package photopher.ui.nav

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EnterInDialogTest {
    private val enter = EnterInDialog()

    @Test
    fun `a press the dialog took is used up until the key is let go`() {
        assertFalse(enter.isUsedUp("dialog", goingDown = true))
        enter.taken()
        assertTrue(enter.isUsedUp("dialog", goingDown = true), "repeated while held, the dialog still open")
        assertTrue(enter.isUsedUp(null, goingDown = true), "and after it closed")
        assertTrue(enter.isUsedUp(null, goingDown = false), "letting go")
        assertFalse(enter.isUsedUp(null, goingDown = true), "the next press is a new one")
    }

    @Test
    fun `a press left to a control of the dialog reaches it whole, and nothing once the dialog has gone`() {
        for (after in listOf(null, "another dialog")) {
            assertFalse(enter.isUsedUp("dialog", goingDown = true))
            assertFalse(enter.isUsedUp("dialog", goingDown = true), "repeated")
            assertTrue(enter.isUsedUp(after, goingDown = true), "still held, then $after")
            assertTrue(enter.isUsedUp(after, goingDown = false))
        }
        assertFalse(enter.isUsedUp("dialog", goingDown = true))
        assertFalse(enter.isUsedUp("dialog", goingDown = false), "the control is pressed as the key is let go")
    }

    @Test
    fun `a press with no dialog open is left alone, but nothing in a dialog that opened meanwhile gets it`() {
        assertFalse(enter.isUsedUp(null, goingDown = true))
        assertFalse(enter.isUsedUp(null, goingDown = false))
        assertFalse(enter.isUsedUp(null, goingDown = true))
        assertTrue(enter.isUsedUp("dialog", goingDown = true))
        assertTrue(enter.isUsedUp("dialog", goingDown = false))
    }
}
