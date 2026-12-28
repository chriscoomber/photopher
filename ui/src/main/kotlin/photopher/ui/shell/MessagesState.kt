package photopher.ui.shell

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.photo.PhotoId
import photopher.services.review.Mark

/** Why a photo can't be copied, for the second part of the "can't be copied" message. */
enum class CantCopyReason { DAMAGED }

/** A message saying what the user's own last action did. */
sealed interface ActionMessage {
    /** The photo is on the clipboard. */
    data object Copied : ActionMessage

    /** Nothing was copied; [reason] is null when there is no reason to give (another program held the clipboard). */
    data class CantCopy(val reason: CantCopyReason?) : ActionMessage

    /**
     * The photo [fileName] was taken out of My photos by [mark], which its **Undo** takes back. [wasInAlbum]: it was in at
     * least one album, and is not shown there any more either.
     */
    data class TakenOut(val fileName: String, val mark: Mark, val wasInAlbum: Boolean = false) : ActionMessage

    /** A photo was added to the album called [album]; its **Undo** takes it out of that [place] again. */
    data class AddedToAlbum(val album: String, val place: AlbumPlace) : ActionMessage

    /**
     * Photos she had selected were put in the [album] called [name]: [added], while [alreadyIn] more were in it before. Its
     * **Undo** takes out those added and brings the whole [selection] back.
     */
    data class SelectionAdded(
        val name: String, val album: AlbumId, val added: Set<PhotoId>, val alreadyIn: Int, val selection: Set<PhotoId>,
    ) : ActionMessage

    /** She stopped selecting with [photos] ticked; its **Undo** brings them back. */
    data class StoppedSelecting(val photos: Set<PhotoId>) : ActionMessage

    /** A photo was taken out of the album called [album]; its **Undo** puts it back in that [place]. */
    data class TakenOutOfAlbum(val album: String, val place: AlbumPlace) : ActionMessage

    /** The album called [album] was deleted, with [photoCount] photos shown in it. It can't be undone: the user was asked first. */
    data class AlbumDeleted(val album: String, val photoCount: Int) : ActionMessage
}

/**
 * The message area's rules. Two kinds of message:
 * - one **action message** at a time: a new one replaces the one showing, and only its **OK** removes it, except that a
 *   photo-taken-out message also goes when it is undone or its image is marked elsewhere, and a message about a photo
 *   added to or taken out of an album when it is undone. One whose **Undo** would bring a selection back also goes when she
 *   starts selecting again, as that would replace the new selection;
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

    /** [message]'s own button did its work: it goes, unless another has taken its place. */
    fun dismissAction(message: ActionMessage) {
        actionState.update { shown -> shown.takeUnless { it == message } }
    }

    /** The user marked the images [ids] herself: a message about one of them having been taken out no longer holds, and goes. */
    fun imagesMarked(ids: Set<PhotoId>) {
        actionState.update { shown -> shown.takeUnless { it is ActionMessage.TakenOut && it.mark.images.any(ids::contains) } }
    }

    /** She starts selecting: a message whose **Undo** brings an older selection back goes. */
    fun selectingStarted() {
        actionState.update { shown -> shown.takeUnless { it is ActionMessage.StoppedSelecting || it is ActionMessage.SelectionAdded } }
    }

    /** Shows [notice] in its place in the stack, unless the same notice is already showing. */
    fun addNotice(notice: Notice) {
        noticeState.update { shown -> NoticeStack.with(shown, notice, Notice::kind) }
    }

    /** The user pressed [notice]'s **OK**: it goes. */
    fun dismiss(notice: Notice) {
        noticeState.update { shown -> shown - notice }
    }
}
