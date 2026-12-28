package photopher.ui.select

import kotlinx.coroutines.flow.StateFlow
import photopher.core.photo.PhotoId
import photopher.ui.nav.NavState
import photopher.ui.shell.ActionMessage
import photopher.ui.shell.MessagesState

/**
 * Every way into selecting and out of it, and what a press on a photo does: **Select**, a long-click, ticking,
 * **Stop selecting**, and bringing a selection back with an **Undo**. What to do with the photos ticked is for others, such as
 * `AlbumFlow`.
 *
 * Starting to select removes a message whose **Undo** would bring an older selection back in place of the new one.
 *
 * It never uses the window's double-press guard, which would keep quick ticks from counting: the second click of a
 * double-click is kept from the photos and the bars by `SameSpotGuard`. Nothing here is saved, so nothing can fail. Main thread
 * only.
 */
class SelectFlow(private val selection: SelectionState, private val nav: NavState, private val messages: MessagesState) {
    /** The photos ticked; null while not selecting. */
    val photos: StateFlow<Set<PhotoId>?> get() = selection.photos

    /** True while selecting. */
    val isSelecting: Boolean get() = selection.isSelecting

    /** **Select**: starts with nothing ticked. */
    fun select() = start(emptySet())

    /** A long-click on photo [id]: starts with it ticked. While already selecting it is a click like any other. */
    fun longPressed(id: PhotoId) {
        if (isSelecting) selection.toggle(id) else start(setOf(id))
    }

    /** A click on photo [id], or Enter or Space on it: ticks or unticks it while selecting; otherwise it is [open]ed. */
    fun pressed(id: PhotoId, open: () -> Unit) {
        if (isSelecting) selection.toggle(id) else open()
    }

    /** **Stop selecting**, or Escape. If photos were ticked a message says so, whose **Undo** is [undoStop]. */
    fun stop() {
        val ticked = selection.stop() ?: return
        if (ticked.isNotEmpty()) messages.showAction(ActionMessage.StoppedSelecting(ticked))
    }

    /** The photos ticked have been dealt with: ends selecting with no message, and gives them; null when it had ended already. */
    fun finish(): Set<PhotoId>? = selection.stop()

    /** **Undo** on [message]: the same selection is back, and the message goes. */
    fun undoStop(message: ActionMessage.StoppedSelecting) {
        messages.dismissAction(message)
        bringBack(message.photos)
    }

    /**
     * Selecting again with [photos] ticked, less any that have gone. From a screen where nothing can be selected it first goes to
     * My photos, where she last was.
     */
    fun bringBack(photos: Set<PhotoId>) {
        nav.goWherePhotosCanBeSelected()
        start(photos)
    }

    private fun start(ticked: Set<PhotoId>) {
        messages.selectingStarted()
        selection.start(ticked)
    }
}
