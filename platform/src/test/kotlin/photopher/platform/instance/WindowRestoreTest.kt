package photopher.platform.instance

import java.awt.Frame
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowRestoreTest {
    @Test
    fun `a minimised window is shown again`() {
        assertEquals(Frame.NORMAL, WindowRestore.shownAgain(Frame.ICONIFIED))
    }

    @Test
    fun `a window minimised while maximised comes back maximised`() {
        assertEquals(Frame.MAXIMIZED_BOTH, WindowRestore.shownAgain(Frame.ICONIFIED or Frame.MAXIMIZED_BOTH))
    }

    @Test
    fun `a window that is not minimised keeps its state`() {
        assertEquals(Frame.MAXIMIZED_BOTH, WindowRestore.shownAgain(Frame.MAXIMIZED_BOTH))
        assertEquals(Frame.NORMAL, WindowRestore.shownAgain(Frame.NORMAL))
    }
}
