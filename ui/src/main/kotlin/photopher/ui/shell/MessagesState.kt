package photopher.ui.shell

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.photo.PhotoId
import photopher.core.place.TrackedFolderId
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

    /**
     * The photos [added] were put in the [album] called [name], while [alreadyIn] more were in it before. Its **Undo** takes out
     * those added.
     */
    data class AddedToAlbum(val name: String, val album: AlbumId, val added: Set<PhotoId>, val alreadyIn: Int) : ActionMessage

    /** A photo was taken out of the album called [album]; its **Undo** puts it back in that [place]. */
    data class TakenOutOfAlbum(val album: String, val place: AlbumPlace) : ActionMessage

    /** The album called [album] was deleted, with [photoCount] photos shown in it. It can't be undone: the user was asked first. */
    data class AlbumDeleted(val album: String, val photoCount: Int) : ActionMessage

    /** The folder called [name] is no longer used. It can't be undone: the user was asked first. */
    data class FolderStopped(val name: String) : ActionMessage
}

/**
 * The message area's rules. Two kinds of message:
 * - one **action message** at a time: a new one replaces the one showing, and only its **OK** removes it, except that a
 *   photo-taken-out message also goes when it is undone or its image is marked elsewhere, and a message about photos
 *   added to or taken out of an album when it is undone;
 * - any number of **notices**, each until its own **OK**, or until the folder it is about is no longer used, or, for the end of a look for new
 *   photos, until the next look, or, for a photo whose file has gone, until the next such photo. The same notice (an equal one) is never added while it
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

    /**
     * The user stopped using the folder [id], called [name]: says so, and takes away the notices of it having been added, and
     * of the photos of others being inside it, which no longer hold.
     */
    fun folderStopped(id: TrackedFolderId, name: String) {
        showAction(ActionMessage.FolderStopped(name))
        noticeState.update { shown -> shown.filterNot { it is FolderAddedNotice && (it.folder == id || (it.outcome as? FolderAddedNotice.AlreadyInside)?.outer == id) } }
    }

    /**
     * Shows [notice] in its place in the stack, unless the same notice is already showing. The end of a look for new photos takes the
     * place of the one before, and so does a photo whose file has gone: several deleted together would fill the window.
     */
    fun addNotice(notice: Notice) {
        if (notice is LookedForNewPhotosNotice) lookStarted()
        noticeState.update { shown ->
            val staying = if (notice is PhotoFileGoneNotice) shown.filterNot { it is PhotoFileGoneNotice } else shown
            NoticeStack.with(staying, notice, Notice::kind)
        }
    }

    /** A new look for new photos has started: what the one before found is no longer the answer, and goes. */
    fun lookStarted() {
        noticeState.update { shown -> shown.filterNot { it is LookedForNewPhotosNotice } }
    }

    /** The user pressed [notice]'s **OK**: it goes. */
    fun dismiss(notice: Notice) {
        noticeState.update { shown -> shown - notice }
    }
}
