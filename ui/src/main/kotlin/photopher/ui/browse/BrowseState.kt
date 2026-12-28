package photopher.ui.browse

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import photopher.core.grouping.GroupLevel
import photopher.core.work.LockState
import photopher.ui.nav.NavState

/** What the content area of My photos shows. */
sealed interface BrowseView {
    /** The first snapshot has not been worked out yet: nothing is drawn. */
    data object Loading : BrowseView

    /** No folder is tracked: the "No photos yet." empty state. */
    data object NoFolders : BrowseView

    /** A lock is on and nothing is there to show yet: nothing is drawn under the busy sign or panel. */
    data object StillLooking : BrowseView

    /** Folders are tracked, the lock is over and no photos were found; [leftOut] images were left out. */
    data class NothingFound(val leftOut: Int) : BrowseView

    /** A level with something to show: its tiles, then its photos (its own, or loose ones). [soFar] while a lock is still filling them in. */
    data class Level(val level: GroupLevel, val soFar: Boolean) : BrowseView
}

/**
 * Picks what the content area of My photos shows from the level on screen ([shown], worked out by [NavState]) and
 * the lock. Cheap: it only chooses, so it runs on the main thread in [scope].
 */
class BrowseState(shown: StateFlow<NavState.Shown?>, lockState: StateFlow<LockState>, scope: CoroutineScope) {
    /** What to show now. */
    val view: StateFlow<BrowseView> = combine(shown, lockState) { level, lock -> pick(level, lock) }
        .stateIn(scope, SharingStarted.Eagerly, pick(shown.value, lockState.value))

    private fun pick(shown: NavState.Shown?, lock: LockState): BrowseView = when {
        shown == null -> BrowseView.Loading
        shown.level.tiles.isNotEmpty() || shown.level.photos.isNotEmpty() ->
            BrowseView.Level(shown.level, soFar = lock is LockState.Locked)
        // After Welcome the lock is on before the library has published the new tracked folders, so a lock
        // beats "no folders": "No photos yet." must not flash then.
        lock is LockState.Locked -> BrowseView.StillLooking
        !shown.anyTracked -> BrowseView.NoFolders
        else -> BrowseView.NothingFound(shown.leftOut)
    }
}
