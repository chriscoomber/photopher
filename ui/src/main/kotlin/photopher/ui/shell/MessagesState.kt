package photopher.ui.shell

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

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
 * The message area's rules. Two kinds of message:
 * - one **action message** at a time: a new one replaces the one showing, and only its **OK** removes it;
 * - any number of **notices**, each until its own **OK**. The same notice (an equal one) is never added while it
 *   shows. They are kept in the fixed order of [NoticeKind], whatever order they came in; two of one kind keep the
 *   order they came in.
 *
 * Moving between views removes nothing. The action message sits below the notices ([MessageSlot.stackOf]).
 * Held for the whole window. Main thread only.
 */
class MessagesState {
    private val actionState = MutableStateFlow<ActionMessage?>(null)
    private val noticeState = MutableStateFlow<List<Notice>>(emptyList())

    /** The action message showing, or null. */
    val action: StateFlow<ActionMessage?> get() = actionState

    /** The notices showing, in stacking order. */
    val notices: StateFlow<List<Notice>> get() = noticeState

    /** Shows [message], replacing any action message showing. */
    fun showAction(message: ActionMessage) {
        actionState.value = message
    }

    /** The user pressed the action message's **OK**: it goes. */
    fun ok() {
        actionState.value = null
    }

    /** Shows [notice] in its place in the stack, unless the same notice is already showing. */
    fun addNotice(notice: Notice) {
        noticeState.update { shown ->
            if (notice in shown) shown
            // A stable sort: notices of one kind keep the order they came in.
            else (shown + notice).sortedBy { it.kind.ordinal }
        }
    }

    /** The user pressed [notice]'s **OK**: it goes. */
    fun dismiss(notice: Notice) {
        noticeState.update { shown -> shown - notice }
    }
}
