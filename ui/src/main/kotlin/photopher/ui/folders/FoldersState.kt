package photopher.ui.folders

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import photopher.core.grouping.ChosenFolder
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.ui.nav.Section

/**
 * The rows of the Folders screen, worked out on [cpu] from each new library [snapshot] while the user is there ([section]),
 * so counts go up while a folder just added is looked through.
 *
 * It only reads the in-memory snapshot, so nothing expected can fail; an exception is a bug and reaches [scope]'s
 * handling of uncaught failures.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FoldersState(
    snapshot: StateFlow<LibrarySnapshot>,
    section: StateFlow<Section>,
    grouping: Grouping,
    cpu: CoroutineDispatcher,
    scope: CoroutineScope,
) {
    /** Every chosen folder, A to Z; null elsewhere in the app, and for the moment until they are worked out. */
    val rows: StateFlow<List<ChosenFolder>?> = combine(snapshot, section) { library, place ->
        // Before the first load an empty list would wrongly say that there are no folders.
        library.takeIf { place == Section.Folders && it.version > 0 }
    }
        .mapLatest { library -> library?.let { withContext(cpu) { grouping.chosenFolders(it) } } }
        .stateIn(scope, SharingStarted.Eagerly, null)
}
