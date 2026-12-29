package photopher.ui.select

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import photopher.core.photo.PhotoId

/**
 * Whether the user is selecting and the photos she has ticked, with every way into selecting and out of it, and what a press on a
 * photo does. It knows nothing of where a photo was ticked: it is ticked once, wherever it is shown. What to do with the photos
 * ticked is for others, such as `AlbumFlow`.
 *
 * It doesn't look at the library, as nothing she can do while selecting takes a photo out of it. A change that was still being
 * saved when she started can; that photo then stays ticked, and whoever uses the selection leaves out a photo that has gone.
 *
 * It never uses the window's double-press guard, which would keep quick ticks from counting: the second click of a
 * double-click is kept from the photos and the bars by `SameSpotGuard`.
 *
 * Every change is a new set, so a screen can watch [photos] and a tile only its own photo in it. Main thread only.
 */
class SelectionState {
    private val state = MutableStateFlow<Set<PhotoId>?>(null)

    /** The photos ticked; null while she is not selecting. */
    val photos: StateFlow<Set<PhotoId>?> get() = state

    /** True while selecting. */
    val isSelecting: Boolean get() = state.value != null

    /** **Select**: starts with nothing ticked. */
    fun select() { state.value = emptySet() }

    /** A long-click on photo [id]: starts with it ticked. While already selecting it is a click like any other. */
    fun longPressed(id: PhotoId) = toggle(id)

    /** A click on photo [id], or Enter or Space on it: ticks or unticks it while selecting; otherwise it is [open]ed. */
    fun pressed(id: PhotoId, open: () -> Unit) {
        if (isSelecting) toggle(id) else open()
    }

    /** **Stop selecting**, Escape, or the photos ticked have been dealt with: ends selecting and forgets what was ticked. */
    fun stop() { state.value = null }

    private fun toggle(id: PhotoId) {
        val ticked = state.value.orEmpty()
        state.value = if (id in ticked) ticked - id else ticked + id
    }
}
