package photopher.ui.select

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import photopher.core.grouping.GroupKey
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import kotlin.coroutines.CoroutineContext

/**
 * How many selected photos each group holds, for the words on its tile. It covers the groups of every level, so it is worked out
 * when the [photos] ticked or the [snapshot] change and not when she goes to another level. The work is done on [cpu], which takes
 * a moment: the tiles follow a tick just after it.
 *
 * Read on the main thread, where [scope] runs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SelectedPerGroup(
    photos: StateFlow<Set<PhotoId>?>, snapshot: StateFlow<LibrarySnapshot>, grouping: Grouping, cpu: CoroutineContext, scope: CoroutineScope,
) {
    private val state = MutableStateFlow<Map<GroupKey, Int>>(emptyMap())

    /** The count of each group that holds selected photos; a group that holds none is not in it. Empty while not selecting. */
    val counts: StateFlow<Map<GroupKey, Int>> get() = state

    init {
        combine(photos, snapshot) { ticked, library -> ticked.orEmpty() to library }
            // A newer tick cancels an older count that is still running.
            .mapLatest { (ticked, library) -> if (ticked.isEmpty()) emptyMap() else withContext(cpu) { grouping.countPerGroup(library, ticked) } }
            .onEach { state.value = it }
            .launchIn(scope)
    }
}
