package photopher.ui.shell

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Why a photo can't be copied, for the second part of the "can't be copied" message. */
enum class CantCopyReason { DAMAGED }

/** A message saying what the user's own last action did. */
sealed interface ActionMessage {
    /** The photo is on the clipboard. */
    data object Copied : ActionMessage

    /** Nothing was copied; [reason] is null when there is no reason to give (another program held the clipboard). */
    data class CantCopy(val reason: CantCopyReason?) : ActionMessage
}

/**
 * The message area's rules, first version: one action message at a time. A new one replaces the one showing; only
 * **OK** removes it, so moving between views leaves it in place. Held for the whole window. Main thread only.
 */
class MessagesState {
    private val actionState = MutableStateFlow<ActionMessage?>(null)

    /** The action message showing, or null. */
    val action: StateFlow<ActionMessage?> get() = actionState

    /** Shows [message], replacing any action message showing. */
    fun showAction(message: ActionMessage) {
        actionState.value = message
    }

    /** The user pressed **OK**: the action message goes. */
    fun ok() {
        actionState.value = null
    }
}
