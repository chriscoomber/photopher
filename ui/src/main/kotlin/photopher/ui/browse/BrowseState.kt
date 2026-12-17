package photopher.ui.browse

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import photopher.core.grouping.GroupLevel
import photopher.core.grouping.GroupTile
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.work.LockState

/** What the content area of My photos shows. */
sealed interface BrowseView {
    /** The first snapshot has not been worked out yet: nothing is drawn. */
    data object Loading : BrowseView

    /** No folder is tracked: the "No photos yet." empty state. */
    data object NoFolders : BrowseView

    /** A lock is on and nothing is there to show yet: nothing is drawn under the busy sign or panel. */
    data object StillLooking : BrowseView

    /** Folders are tracked, the lock is over and no photos were found. */
    data object NothingFound : BrowseView

    /** One tile per tracked folder that holds photos; [soFar] while a lock is still filling them in. */
    data class Tiles(val tiles: List<GroupTile>, val soFar: Boolean) : BrowseView
}

/**
 * Works out what My photos shows from the library snapshot and the lock. The grouping is recomputed (on [cpu])
 * only when the snapshot's version changes; a change of lock only re-picks the view from the last result.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowseState(
    snapshot: StateFlow<LibrarySnapshot>,
    lockState: StateFlow<LockState>,
    grouping: Grouping,
    cpu: CoroutineDispatcher,
    scope: CoroutineScope,
) {
    /** The latest finished grouping, and whether any folder was tracked in the snapshot it came from. */
    private data class Worked(val level: GroupLevel, val anyTracked: Boolean)

    private val worked = MutableStateFlow<Worked?>(null)

    /** What to show now. */
    val view: StateFlow<BrowseView>

    init {
        snapshot
            // Version 0 is the empty snapshot before loading: there is nothing to work out yet.
            .filter { it.version > 0 }
            .distinctUntilChangedBy { it.version }
            // A newer snapshot cancels an older computation that is still running.
            .mapLatest { current ->
                Worked(withContext(cpu) { grouping.folderTopLevel(current) }, current.trackedFolders.isNotEmpty())
            }
            .onEach { worked.value = it }
            .launchIn(scope)
        view = combine(worked, lockState) { result, lock -> pick(result, lock) }
            .stateIn(scope, SharingStarted.Eagerly, BrowseView.Loading)
    }

    private fun pick(result: Worked?, lock: LockState): BrowseView = when {
        result == null -> BrowseView.Loading
        result.level.tiles.isNotEmpty() -> BrowseView.Tiles(result.level.tiles, soFar = lock is LockState.Locked)
        // After Welcome the lock is on before the library has published the new tracked folders, so a lock
        // beats "no folders": "No photos yet." must not flash then.
        lock is LockState.Locked -> BrowseView.StillLooking
        !result.anyTracked -> BrowseView.NoFolders
        else -> BrowseView.NothingFound
    }
}
