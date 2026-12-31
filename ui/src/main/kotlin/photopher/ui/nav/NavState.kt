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
import photopher.core.album.AlbumId
import photopher.core.grouping.GroupKey
import photopher.core.grouping.GroupLevel
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId

/** The places of the side bar: what the main part of the window shows. */
sealed interface Section {
    /** My photos, in its groups. */
    data object MyPhotos : Section

    /** Images left out. */
    data object LeftOut : Section

    /** The album [id]. */
    data class Album(val id: AlbumId) : Section

    /** Folders: the folders Photopher looks in. */
    data object Folders : Section

    /** Settings. */
    data object Settings : Section
}

/** What a photo was opened from: whose photos the photo view steps through, and where Back goes. */
sealed interface PhotoSource {
    /** A level of My photos: the group's own photos, or loose ones. */
    data class Level(val key: GroupKey) : PhotoSource

    /** The album [id]. */
    data class Album(val id: AlbumId) : PhotoSource
}

/** Where a level's grid was scrolled to: its first visible item and how far past that item's top, in pixels. */
data class ScrollSpot(val index: Int, val offset: Int) {
    companion object {
        /** Not scrolled at all. */
        val TOP = ScrollSpot(0, 0)
    }
}

/** The photo open in the photo view: what it was opened from, and the photo on screen now. */
data class OpenPhoto(val from: PhotoSource, val photo: PhotoId)

/**
 * Where in the window the user is: the side bar place, the place in My photos ([group], also while another side bar place shows) and the
 * open photo, if any.
 */
data class Whereabouts(val section: Section, val group: GroupKey, val photo: OpenPhoto?)

/**
 * Where the user is: which side bar place is showing ([section]), and in My photos how the photos are shown ([ShowBy]), the place in it (the keys of the path parts
 * after "My photos"; empty at the top level) and the scroll position of each level on the way down to it.
 *
 * It works out the level shown from the library snapshot and the place, on [cpu], and keeps the place valid as the
 * snapshot changes: a place that is no longer a level gives way to the nearest level above it that still exists,
 * and a path that changed shape (a chain that split or formed) is taken from the level worked out.
 *
 * Images left out keeps nothing here: going there closes an open photo and leaves the place in My photos and its
 * scroll positions alone, so coming back shows the same group where it was. Folders and Settings do the same. An album does the same, and has a scroll
 * position of its own ([albumScroll]): it opens at its top, and keeps the position while one of its photos is open.
 *
 * It also holds the open photo, if any ([photo]): opening one leaves the place and the scroll positions alone, so
 * closing it shows the same level at the same position. While one is open it can fill the window ([fullWindow]); that ends
 * with the photo, whatever closes it.
 *
 * Scroll positions: a level opened from a tile starts at the top; going up or to a path part returns to the
 * position the level had; the positions of levels below the place are forgotten. Changing Show by forgets them all.
 *
 * When the library itself moves her (her group or photo is no longer there), it remembers where she was, so that a message
 * can explain it ([whereSheWas]).
 *
 * It only moves; saving the Show by chosen is the caller's, before it calls [changeShowBy].
 *
 * Main thread only: its methods are called from the UI, and [scope] collects on the main thread.
 *
 * Working out a level reads only the in-memory snapshot, so nothing expected can fail. An exception there is a bug:
 * it is not caught, so it reaches [scope]'s handling of uncaught failures, like any failure while drawing the UI.
 *
 * @param startShowBy the way of showing photos to start with, at its top level; no other is ever shown before it
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NavState(
    snapshot: StateFlow<LibrarySnapshot>,
    grouping: Grouping,
    cpu: CoroutineDispatcher,
    scope: CoroutineScope,
    startShowBy: ShowBy,
) {
    /** The level on screen, whether the snapshot it came from has any tracked folder, and how many images it has left out. */
    data class Shown(val level: GroupLevel, val anyTracked: Boolean, val leftOut: Int = 0)

    /** A place in My photos: the [path] of keys under the top level of [showBy]. */
    private data class Place(val showBy: ShowBy, val path: List<GroupKey>) {
        /** The level at this place. */
        val key: GroupKey get() = path.lastOrNull() ?: GroupKey.Top(showBy)
    }

    /** One finished computation, with the place it was asked for and the snapshot [version] it used. */
    private class Worked(val asked: Place, val version: Long, val shown: Shown)

    /** The library moved her: [version] is the snapshot that did, [from] where she was just before. */
    private class MovedByLibrary(val version: Long, val from: Whereabouts)

    private val place = MutableStateFlow(Place(startShowBy, emptyList()))
    private val sectionState = MutableStateFlow<Section>(Section.MyPhotos)
    private val shownState = MutableStateFlow<Shown?>(null)
    private val spots = HashMap<GroupKey, ScrollSpot>()
    private val photoState = MutableStateFlow<OpenPhoto?>(null)
    private val fullWindowState = MutableStateFlow(false)
    private val movedByLibrary = ArrayList<MovedByLibrary>()

    /** Where the grid of the album on screen is scrolled to, and so where it starts again after its photo closes. */
    var albumScroll: ScrollSpot = ScrollSpot.TOP
        private set

    /** The side bar place showing now. */
    val section: StateFlow<Section> get() = sectionState

    /** The level on screen; null until the first real snapshot has been worked out. */
    val shown: StateFlow<Shown?> get() = shownState

    /** The photo open in the photo view, or null while My photos shows a level. */
    val photo: StateFlow<OpenPhoto?> get() = photoState

    /** Whether the open photo fills the window. Never true while no photo is open. */
    val fullWindow: StateFlow<Boolean> get() = fullWindowState

    /** How the photos are shown, or about to be: the [shown] level follows a moment after a change. */
    val showBy: ShowBy get() = place.value.showBy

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
                    val level = grouping.levelOrNearest(current, asked.showBy, asked.path)
                    Worked(asked, current.version, Shown(level, current.trackedFolders.isNotEmpty(), current.leftOutCount))
                }
            }
            .onEach(::show)
            .launchIn(scope)
    }

    /** Shows My photos, at the group and scroll position it was left at. An open photo of an album closes. */
    fun goToMyPhotos() {
        if (photoState.value?.from is PhotoSource.Album) closePhoto()
        sectionState.value = Section.MyPhotos
    }

    /** Shows album [id], from its top. An open photo closes, so My photos comes back to its group. */
    fun goToAlbum(id: AlbumId) {
        closePhoto()
        albumScroll = ScrollSpot.TOP
        sectionState.value = Section.Album(id)
    }

    /** Shows Images left out. An open photo closes, so My photos comes back to its group. */
    fun goToLeftOut() {
        closePhoto()
        sectionState.value = Section.LeftOut
    }

    /** Shows Folders. An open photo closes, so My photos comes back to its group. */
    fun goToFolders() {
        closePhoto()
        sectionState.value = Section.Folders
    }

    /** Shows Settings. An open photo closes, so My photos comes back to its group. */
    fun goToSettings() {
        closePhoto()
        sectionState.value = Section.Settings
    }

    /** Goes into the group of a tile on the shown level. The new level starts at the top. */
    fun open(key: GroupKey) {
        val here = shownPlace() ?: return
        spots.remove(key)
        moveTo(here.copy(path = here.path + key))
    }

    /** Goes up one level; does nothing at the top level. From a combined chain it goes to the level above the chain. */
    fun up() {
        val here = shownPlace() ?: return
        if (here.path.isEmpty()) return
        moveTo(here.copy(path = here.path.dropLast(1)))
    }

    /** Goes straight to the path part [key] of the shown level, or to the top level when [key] is null. */
    fun goTo(key: GroupKey?) {
        val here = shownPlace() ?: return
        if (key == null) return moveTo(here.copy(path = emptyList()))
        val index = here.path.indexOf(key)
        if (index >= 0) moveTo(here.copy(path = here.path.subList(0, index + 1)))
    }

    /**
     * Goes to the top level of [showBy], scrolled to the top, from wherever the user is in My photos. Nothing leads back
     * to the place she left. If she has gone to Images left out or an album meanwhile she stays there, also on a photo.
     */
    fun changeShowBy(showBy: ShowBy) {
        if (photoState.value?.from is PhotoSource.Level) closePhoto()
        spots.clear()
        moveTo(Place(showBy, emptyList()))
    }

    /**
     * Leaves the photo view, Images left out or an album, and shows the top-level group [key] by folder, from its
     * top; null shows the top level by folder. Used to go straight to a folder from a message, from wherever the user
     * is and however the photos are shown.
     */
    fun showTopLevelFolder(key: GroupKey?) {
        closePhoto()
        goToMyPhotos()
        if (key != null) spots.remove(key)
        moveTo(Place(ShowBy.FOLDER, listOfNotNull(key)))
    }

    /** Opens photo [id] of the shown level in the photo view: one of the group's own photos, or a loose one. */
    fun openPhoto(id: PhotoId) {
        val here = shownPlace() ?: return
        photoState.value = OpenPhoto(PhotoSource.Level(here.key), id)
    }

    /** Opens photo [id] of the album on screen. Does nothing when no album is. */
    fun openAlbumPhoto(id: PhotoId) {
        val album = sectionState.value as? Section.Album ?: return
        photoState.value = OpenPhoto(PhotoSource.Album(album.id), id)
    }

    /** Shows photo [id] instead of the open one, from the same level or album. Does nothing while no photo is open. */
    fun stepTo(id: PhotoId) {
        val open = photoState.value ?: return
        photoState.value = open.copy(photo = id)
    }

    /** Fills the window with the open photo. Does nothing while none is open. */
    fun enterFullWindow() {
        if (photoState.value != null) fullWindowState.value = true
    }

    /** Back to the photo view, at the photo open now. */
    fun leaveFullWindow() {
        fullWindowState.value = false
    }

    /** Leaves the photo view, and full window mode with it, for the level or album the photo was opened from. */
    fun closePhoto() {
        leaveFullWindow()
        photoState.value = null
    }

    /**
     * Leaves the photo view as [closePhoto] does if photo [id] is open in it, because its file has gone. Doesn't wait for a snapshot without
     * it. True when it was open.
     */
    fun closeIfOpen(id: PhotoId): Boolean = (photoState.value?.photo == id).also { if (it) closePhoto() }

    /** Leaves the photo view as [closePhoto] does, because the library's snapshot [version] no longer has the open photo in its group. */
    fun photoLeft(version: Long) {
        movedByLibrary += MovedByLibrary(version, whereabouts())
        closePhoto()
    }

    /**
     * Where she was before any snapshot after version [versionBefore] moved her, wherever she has gone since; where she is
     * when none has (yet). Snapshots only move her a moment after they are published, so the screen may still show the old place.
     */
    fun whereSheWas(versionBefore: Long): Whereabouts = movedByLibrary.firstOrNull { it.version > versionBefore }?.from ?: whereabouts()

    /** Forgets the moves made for snapshots up to [version], which nothing will ask about any more. */
    fun forgetMovesUpTo(version: Long) {
        movedByLibrary.removeAll { it.version <= version }
    }

    private fun whereabouts() = Whereabouts(sectionState.value, place.value.key, photoState.value)

    /** Records where the grid of level [key] is scrolled to. Ignored for any level but the one shown. */
    fun scrolled(key: GroupKey, spot: ScrollSpot) {
        // Only the level being shown: a level just left (for one above or inside it) may still report for a frame,
        // moved by the layout changing round it, and that is not where the user left it.
        if (key == place.value.key) spots[key] = spot
    }

    /** Records where the grid of album [id] is scrolled to. Ignored for any album but the one on screen. */
    fun albumScrolled(id: AlbumId, spot: ScrollSpot) {
        if (sectionState.value == Section.Album(id)) albumScroll = spot
    }

    /** Where the grid of level [key] should start: its remembered position, or the top. */
    fun scrollFor(key: GroupKey): ScrollSpot = spots[key] ?: ScrollSpot.TOP

    /**
     * The place of the level on screen. Null while nothing is, and for the moment after a change of Show by when the
     * old level is still on screen: a click on it then must not bring the old way of showing back.
     */
    private fun shownPlace(): Place? {
        val level = shownState.value?.level ?: return null
        return placeOf(level).takeIf { it.showBy == showBy }
    }

    private fun placeOf(level: GroupLevel) = Place(level.key.showBy, level.path.map { it.key })

    private fun moveTo(target: Place) {
        // Only the positions of the levels on the way down to the target are kept.
        spots.keys.retainAll { it == GroupKey.Top(target.showBy) || it in target.path }
        place.value = target
    }

    private fun show(worked: Worked) {
        shownState.value = worked.shown
        val actual = placeOf(worked.shown.level)
        // Only settle the place the computation was for: a newer place asked for meanwhile wins.
        if (place.value == worked.asked && actual != worked.asked) {
            movedByLibrary += MovedByLibrary(worked.version, whereabouts())
            moveTo(actual)
        }
    }
}
