package photopher.ui.nav

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import photopher.core.grouping.GroupKey
import photopher.core.grouping.GroupLevel
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId

/** Where a level's grid was scrolled to: its first visible item and how far past that item's top, in pixels. */
data class ScrollSpot(val index: Int, val offset: Int) {
    companion object {
        /** Not scrolled at all. */
        val TOP = ScrollSpot(0, 0)
    }
}

/** The photo open in the photo view: the group it was opened from, and the photo on screen now. */
data class OpenPhoto(val from: GroupKey, val photo: PhotoId)

/**
 * Where the user is in My photos: the place (the keys of the path parts after "My photos"; empty at the top level)
 * and the scroll position of each level on the way down to it.
 *
 * It works out the level shown from the library snapshot and the place, on [cpu], and keeps the place valid as the
 * snapshot changes: a place that is no longer a level gives way to the nearest level above it that still exists,
 * and a path that changed shape (a chain that split or formed) is taken from the level worked out.
 *
 * It also holds the open photo, if any ([photo]): opening one leaves the place and the scroll positions alone, so
 * closing it shows the same level at the same position.
 *
 * Scroll positions: a level opened from a tile starts at the top; going up or to a path part returns to the
 * position the level had; the positions of levels below the place are forgotten.
 *
 * Main thread only: its methods are called from the UI, and [scope] collects on the main thread.
 *
 * Working out a level reads only the in-memory snapshot, so nothing expected can fail. An exception there is a bug:
 * it is not caught, so it reaches [scope]'s handling of uncaught failures, like any failure while drawing the UI.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NavState(
    snapshot: StateFlow<LibrarySnapshot>,
    grouping: Grouping,
    cpu: CoroutineDispatcher,
    scope: CoroutineScope,
) {
    /** The level on screen, and whether the snapshot it came from has any tracked folder. */
    data class Shown(val level: GroupLevel, val anyTracked: Boolean)

    /** One finished computation, with the place it was asked for. */
    private class Worked(val asked: List<GroupKey>, val shown: Shown)

    private val place = MutableStateFlow<List<GroupKey>>(emptyList())
    private val shownState = MutableStateFlow<Shown?>(null)
    private val spots = HashMap<GroupKey?, ScrollSpot>()
    private val photoState = MutableStateFlow<OpenPhoto?>(null)

    /** The level on screen; null until the first real snapshot has been worked out. */
    val shown: StateFlow<Shown?> get() = shownState

    /** The photo open in the photo view, or null while My photos shows a level. */
    val photo: StateFlow<OpenPhoto?> get() = photoState

    /** True while the top level is on screen (or nothing is yet): there is nowhere to go up to. */
    val atTopLevel: Boolean get() = shownState.value?.level?.path.isNullOrEmpty()

    init {
        val snapshots = snapshot
            // Version 0 is the empty snapshot before loading: there is nothing to work out yet.
            .filter { it.version > 0 }
            .distinctUntilChangedBy { it.version }
        combine(snapshots, place) { current, asked -> current to asked }
            // A newer snapshot or place cancels an older computation that is still running.
            .mapLatest { (current, asked) ->
                withContext(cpu) {
                    Worked(asked, Shown(grouping.levelOrNearest(current, asked), current.trackedFolders.isNotEmpty()))
                }
            }
            .onEach(::show)
            .launchIn(scope)
    }

    /** Goes into the group of a tile on the shown level. The new level starts at the top. */
    fun open(key: GroupKey) {
        val here = shownPath() ?: return
        spots.remove(key)
        moveTo(here + key)
    }

    /** Goes up one level; does nothing at the top level. From a combined chain it goes to the level above the chain. */
    fun up() {
        val here = shownPath() ?: return
        if (here.isEmpty()) return
        moveTo(here.dropLast(1))
    }

    /** Goes straight to the path part [key] of the shown level, or to the top level when [key] is null. */
    fun goTo(key: GroupKey?) {
        val here = shownPath() ?: return
        if (key == null) return moveTo(emptyList())
        val index = here.indexOf(key)
        if (index >= 0) moveTo(here.subList(0, index + 1))
    }

    /**
     * Leaves the photo view, if open, and shows the top-level group [key] from its top; null shows the top level.
     * Used to go straight to a group from a message, from wherever the user is.
     */
    fun showTopLevelGroup(key: GroupKey?) {
        closePhoto()
        if (key == null) return moveTo(emptyList())
        spots.remove(key)
        moveTo(listOf(key))
    }

    /** Opens photo [id] of the shown level in the photo view. Does nothing at the top level, which has no photos of its own. */
    fun openPhoto(id: PhotoId) {
        val from = shownState.value?.level?.key ?: return
        photoState.value = OpenPhoto(from, id)
    }

    /** Shows photo [id] instead of the open one, from the same group. Does nothing while no photo is open. */
    fun stepTo(id: PhotoId) {
        val open = photoState.value ?: return
        photoState.value = open.copy(photo = id)
    }

    /** Leaves the photo view for the level it was opened from. */
    fun closePhoto() {
        photoState.value = null
    }

    /** Records where the grid of level [key] (null: the top level) is scrolled to. Ignored for any level but the one shown. */
    fun scrolled(key: GroupKey?, spot: ScrollSpot) {
        // Only the level being shown: a level just left (for one above or inside it) may still report for a frame,
        // moved by the layout changing round it, and that is not where the user left it.
        if (key == place.value.lastOrNull()) spots[key] = spot
    }

    /** Where the grid of level [key] (null: the top level) should start: its remembered position, or the top. */
    fun scrollFor(key: GroupKey?): ScrollSpot = spots[key] ?: ScrollSpot.TOP

    private fun shownPath(): List<GroupKey>? = shownState.value?.level?.path?.map { it.key }

    private fun moveTo(target: List<GroupKey>) {
        forgetBelow(target)
        place.value = target
    }

    private fun show(worked: Worked) {
        shownState.value = worked.shown
        val actual = worked.shown.level.path.map { it.key }
        // Only settle the place the computation was for: a newer place asked for meanwhile wins.
        if (place.value == worked.asked && actual != worked.asked) moveTo(actual)
    }

    /** Keeps the positions of the top level and of the levels on [path] only. */
    private fun forgetBelow(path: List<GroupKey>) {
        spots.keys.retainAll { it == null || it in path }
    }
}
