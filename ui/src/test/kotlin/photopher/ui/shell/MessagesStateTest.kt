package photopher.ui.shell

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MessagesStateTest {
    @Test
    fun `starts with no message`() {
        assertNull(MessagesState().action.value)
    }

    @Test
    fun `an action message shows until OK`() {
        val messages = MessagesState()
        messages.showAction(ActionMessage.Copied)
        assertEquals(ActionMessage.Copied, messages.action.value)
        messages.ok()
        assertNull(messages.action.value)
    }

    @Test
    fun `a new action message replaces the one showing, so only one is ever shown`() {
        val messages = MessagesState()
        messages.showAction(ActionMessage.Copied)
        messages.showAction(ActionMessage.CantCopy(CantCopyReason.DAMAGED))
        assertEquals(ActionMessage.CantCopy(CantCopyReason.DAMAGED), messages.action.value)
    }
}
