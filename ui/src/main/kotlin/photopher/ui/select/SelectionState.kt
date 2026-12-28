package photopher.ui.select

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId

/**
 * Whether the user is selecting, and the photos she has ticked. It knows nothing of where they were ticked: a photo is
 * ticked once, wherever it is shown.
 *
 * Only photos of the library [snapshot] can be ticked. It follows the snapshot in [scope]: a ticked photo that goes, for
 * whatever reason, is no longer ticked, and isn't ticked again if it comes back. She goes on selecting even when none is left.
 *
 * Every change is a new set, so a screen can watch [photos] and a tile only its own photo in it. Main thread only.
 */
class SelectionState(private val snapshot: StateFlow<LibrarySnapshot>, scope: CoroutineScope) {
    private val state = MutableStateFlow<Set<PhotoId>?>(null)

    /** The photos ticked; null while she is not selecting. */
    val photos: StateFlow<Set<PhotoId>?> get() = state

    /** True from [start] to [stop]. */
    val isSelecting: Boolean get() = state.value != null

    init {
        scope.launch {
            snapshot.collect { library ->
                val ticked = state.value.orEmpty()
                // Most changes take none of them, and then nothing is told to those who watch.
                if (ticked.any { it !in library.photos }) state.value = ticked.filterTo(LinkedHashSet(), library.photos::containsKey)
            }
        }
    }

    /** Starts selecting with those of [ticked] that are in the library, instead of any ticked now. */
    fun start(ticked: Set<PhotoId>) {
        state.value = ticked.filterTo(LinkedHashSet(), snapshot.value.photos::containsKey)
    }

    /** Ticks photo [id], or unticks it when it is ticked. Does nothing while not selecting, or for a photo that has gone. */
    fun toggle(id: PhotoId) {
        val ticked = state.value ?: return
        if (id in snapshot.value.photos) state.value = if (id in ticked) ticked - id else ticked + id
    }

    /** Ends selecting. Gives the photos that were ticked; null when she was not selecting. */
    fun stop(): Set<PhotoId>? = state.value.also { state.value = null }
}
