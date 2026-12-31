package photopher.ui.nav

import io.mockk.every
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.album.AlbumId
import photopher.core.grouping.GroupKey
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.library.FolderNode
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.ui.RecordingDispatcher
import photopher.ui.folderNode
import photopher.ui.photoSummary
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.time.LocalDateTime
import java.time.Month
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class NavStateTest {
    private val top = GroupKey.Top(ShowBy.FOLDER)

    private fun key(folder: Long) = GroupKey.Folder(FolderId(folder))

    /**
     * Pictures (10) holds a photo and Holidays (11, a photo, with 2019 (12) holding a photo) and Scans (13, nothing
     * of its own) › Family (14, a photo).
     */
    private val pictureFolders = listOf(
        folderNode(10, "C:\\Pictures"),
        folderNode(11, "C:\\Pictures\\Holidays", parent = 10),
        folderNode(12, "C:\\Pictures\\Holidays\\2019", parent = 11),
        folderNode(13, "C:\\Pictures\\Scans", parent = 10),
        folderNode(14, "C:\\Pictures\\Scans\\Family", parent = 13),
    )
    private val picturePhotos = listOf(
        photoSummary(1, 10, "a.jpg"),
        photoSummary(2, 11, "b.jpg"),
        photoSummary(3, 12, "c.jpg"),
        photoSummary(4, 14, "d.jpg"),
    )

    private fun library(
        version: Long,
        folders: List<FolderNode> = pictureFolders,
        photos: List<PhotoSummary> = picturePhotos,
    ): LibrarySnapshot = snapshotOf(version, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")), folders, photos)

    private class Rig(
        val snapshot: MutableStateFlow<LibrarySnapshot>,
        val grouping: Grouping,
        val cpu: RecordingDispatcher,
        val nav: NavState,
    ) {
        val pathNames: List<String> get() = assertNotNull(nav.shown.value).level.path.map { it.name }
    }

    private fun TestScope.rig(first: LibrarySnapshot = library(1), showBy: ShowBy = ShowBy.FOLDER): Rig {
        val snapshot = MutableStateFlow(first)
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val grouping = spyk(Grouping(Locale.ENGLISH))
        val nav = NavState(snapshot, grouping, cpu, backgroundScope, showBy)
        runCurrent()
        return Rig(snapshot, grouping, cpu, nav)
    }

    // ---- Where the user is ----

    @Test
    fun `shows nothing until the first real snapshot is worked out`() = runTest {
        val r = rig(snapshotOf(0))
        assertNull(r.nav.shown.value)
        r.snapshot.value = library(1)
        runCurrent()
        assertEquals(emptyList(), r.pathNames)
    }

    @Test
    fun `starts at the top level`() = runTest {
        val r = rig()
        val shown = assertNotNull(r.nav.shown.value)
        assertEquals(listOf("Pictures"), shown.level.tiles.map { it.name })
        assertEquals(true, shown.anyTracked)
        assertEquals(true, r.nav.atTopLevel)
    }

    @Test
    fun `says when no folder is tracked`() = runTest {
        val r = rig(snapshotOf(1))
        assertEquals(false, assertNotNull(r.nav.shown.value).anyTracked)
    }

    @Test
    fun `opening a tile shows that level with its path`() = runTest {
        val r = rig()
        r.nav.open(key(10))
        runCurrent()
        assertEquals(listOf("Pictures"), r.pathNames)
        assertEquals(listOf("Holidays", "Scans › Family"), r.nav.shown.value!!.level.tiles.map { it.name })
        assertEquals(false, r.nav.atTopLevel)
    }

    @Test
    fun `opening a chain tile goes into its last folder and the path shows the chain as one part`() = runTest {
        val r = rig()
        r.nav.open(key(10))
        runCurrent()
        r.nav.open(key(14))
        runCurrent()
        assertEquals(listOf("Pictures", "Scans › Family"), r.pathNames)
    }

    @Test
    fun `showing a top-level group from deep inside another closes the photo and starts the group at the top`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(11)); runCurrent()
        r.nav.openPhoto(PhotoId(2))
        r.nav.scrolled(key(10), ScrollSpot(3, 40))
        r.nav.showTopLevelFolder(key(10)); runCurrent()
        assertEquals(listOf("Pictures"), r.pathNames)
        assertNull(r.nav.photo.value)
        assertEquals(ScrollSpot.TOP, r.nav.scrollFor(key(10)))
    }

    @Test
    fun `showing no group goes to the top level`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.showTopLevelFolder(null); runCurrent()
        assertEquals(true, r.nav.atTopLevel)
    }

    @Test
    fun `up goes to the level above, and from a chain to the level above the chain`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(14)); runCurrent()
        r.nav.up(); runCurrent()
        assertEquals(listOf("Pictures"), r.pathNames)
        r.nav.up(); runCurrent()
        assertEquals(emptyList(), r.pathNames)
    }

    @Test
    fun `up at the top level does nothing`() = runTest {
        val r = rig()
        r.nav.up(); runCurrent()
        assertEquals(emptyList(), r.pathNames)
        assertEquals(true, r.nav.atTopLevel)
    }

    @Test
    fun `a path part goes straight to its level and no part goes to the top`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(11)); runCurrent()
        r.nav.open(key(12)); runCurrent()
        assertEquals(listOf("Pictures", "Holidays", "2019"), r.pathNames)
        r.nav.goTo(key(10)); runCurrent()
        assertEquals(listOf("Pictures"), r.pathNames)
        r.nav.open(key(11)); runCurrent()
        r.nav.goTo(null); runCurrent()
        assertEquals(emptyList(), r.pathNames)
    }

    @Test
    fun `a path part not on the path does nothing`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.goTo(key(12)); runCurrent()
        assertEquals(listOf("Pictures"), r.pathNames)
    }

    // ---- Following the snapshot ----

    @Test
    fun `when the shown folder goes, the nearest existing level shows and Up goes on from there`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(11)); runCurrent()
        r.nav.open(key(12)); runCurrent()
        r.snapshot.value = library(2, pictureFolders.filter { it.id != FolderId(12) }, picturePhotos.filter { it.folder != FolderId(12) })
        runCurrent()
        assertEquals(listOf("Pictures", "Holidays"), r.pathNames)
        r.nav.up(); runCurrent()
        assertEquals(listOf("Pictures"), r.pathNames)
    }

    @Test
    fun `when a chain splits the path takes its new shape`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(14)); runCurrent()
        r.snapshot.value = library(2, photos = picturePhotos + photoSummary(5, 13, "scan.jpg"))
        runCurrent()
        assertEquals(listOf("Pictures", "Scans", "Family"), r.pathNames)
        r.nav.up(); runCurrent()
        assertEquals(listOf("Pictures", "Scans"), r.pathNames)
    }

    @Test
    fun `a level that changed but still exists is shown again in its new form`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.snapshot.value = library(2, photos = picturePhotos + photoSummary(5, 10, "new.jpg"))
        runCurrent()
        assertEquals(2, r.nav.shown.value!!.level.photos.size)
        assertEquals(listOf("Pictures"), r.pathNames)
    }

    @Test
    fun `works out the level on the CPU dispatcher`() = runTest {
        val onCpu = mutableListOf<Boolean>()
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val grouping = spyk(Grouping(Locale.ENGLISH))
        every { grouping.levelOrNearest(any(), any(), any()) } answers {
            onCpu += cpu.isRunningOnIt
            callOriginal()
        }
        NavState(MutableStateFlow(library(1)), grouping, cpu, backgroundScope, ShowBy.FOLDER)
        runCurrent()
        assertEquals(listOf(true), onCpu)
    }

    @Test
    fun `a failure working out a level is not hidden`() = runTest {
        val failures = mutableListOf<Throwable>()
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob() + CoroutineExceptionHandler { _, e -> failures += e })
        val grouping = spyk(Grouping(Locale.ENGLISH))
        every { grouping.levelOrNearest(any(), any(), any()) } throws IllegalStateException("broken grouping")
        val nav = NavState(MutableStateFlow(library(1)), grouping, RecordingDispatcher(StandardTestDispatcher(testScheduler)), scope, ShowBy.FOLDER)
        runCurrent()
        assertEquals(listOf("broken grouping"), failures.map { it.message })
        assertNull(nav.shown.value)
        scope.cancel()
    }

    @Test
    fun `works out the level again only when the snapshot's version or the place changes`() = runTest {
        val r = rig()
        verify(exactly = 1) { r.grouping.levelOrNearest(any(), any(), any()) }
        r.snapshot.value = r.snapshot.value.copy()
        runCurrent()
        verify(exactly = 1) { r.grouping.levelOrNearest(any(), any(), any()) }
        r.snapshot.value = library(2)
        runCurrent()
        verify(exactly = 2) { r.grouping.levelOrNearest(any(), any(), any()) }
        r.nav.open(key(10)); runCurrent()
        verify(exactly = 3) { r.grouping.levelOrNearest(any(), any(), any()) }
    }

    // ---- Scroll positions ----

    @Test
    fun `a level opened from a tile starts at the top`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        assertEquals(ScrollSpot.TOP, r.nav.scrollFor(key(10)))
    }

    @Test
    fun `a level left for one inside it ignores what its grid reports as it goes`() = runTest {
        val r = rig()
        r.nav.scrolled(top, ScrollSpot(3, 40))
        r.nav.open(key(10))
        // The top level's grid is still on screen for a frame, and may move as the path row above it grows.
        r.nav.scrolled(top, ScrollSpot(3, 21))
        runCurrent()
        r.nav.up(); runCurrent()
        assertEquals(ScrollSpot(3, 40), r.nav.scrollFor(top))
    }

    @Test
    fun `going up returns to the scroll position the level above had`() = runTest {
        val r = rig()
        r.nav.scrolled(top, ScrollSpot(3, 40))
        r.nav.open(key(10)); runCurrent()
        r.nav.scrolled(key(10), ScrollSpot(7, 12))
        r.nav.open(key(11)); runCurrent()
        r.nav.scrolled(key(11), ScrollSpot(2, 0))
        r.nav.up(); runCurrent()
        assertEquals(ScrollSpot(7, 12), r.nav.scrollFor(key(10)))
        r.nav.up(); runCurrent()
        assertEquals(ScrollSpot(3, 40), r.nav.scrollFor(top))
    }

    @Test
    fun `the positions of levels below are forgotten on the way up`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(11)); runCurrent()
        r.nav.scrolled(key(11), ScrollSpot(9, 9))
        r.nav.up(); runCurrent()
        r.nav.open(key(11)); runCurrent()
        assertEquals(ScrollSpot.TOP, r.nav.scrollFor(key(11)))
    }

    @Test
    fun `a path part returns to that level's position`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.scrolled(key(10), ScrollSpot(5, 1))
        r.nav.open(key(11)); runCurrent()
        r.nav.open(key(12)); runCurrent()
        r.nav.goTo(key(10)); runCurrent()
        assertEquals(ScrollSpot(5, 1), r.nav.scrollFor(key(10)))
    }

    @Test
    fun `a position reported for a level no longer on the path is ignored`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(11)); runCurrent()
        r.nav.up(); runCurrent()
        // The grid of the level just left may report once more as it goes.
        r.nav.scrolled(key(11), ScrollSpot(4, 4))
        r.nav.open(key(11)); runCurrent()
        assertEquals(ScrollSpot.TOP, r.nav.scrollFor(key(11)))
    }

    @Test
    fun `the nearest existing level keeps its remembered position`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(11)); runCurrent()
        r.nav.scrolled(key(11), ScrollSpot(6, 2))
        r.nav.open(key(12)); runCurrent()
        r.snapshot.value = library(2, pictureFolders.filter { it.id != FolderId(12) }, picturePhotos.filter { it.folder != FolderId(12) })
        runCurrent()
        assertEquals(ScrollSpot(6, 2), r.nav.scrollFor(key(11)))
    }

    // ---- The open photo ----

    @Test
    fun `opening a photo remembers the group it was opened from and leaves the level and its scroll position alone`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.scrolled(key(10), ScrollSpot(5, 9))
        r.nav.openPhoto(PhotoId(1))
        runCurrent()
        assertEquals(OpenPhoto(PhotoSource.Level(key(10)), PhotoId(1)), r.nav.photo.value)
        assertEquals(listOf("Pictures"), r.pathNames)
        assertEquals(ScrollSpot(5, 9), r.nav.scrollFor(key(10)))
    }

    @Test
    fun `stepping to another photo keeps the group it was opened from`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.openPhoto(PhotoId(1))
        r.nav.stepTo(PhotoId(7))
        assertEquals(OpenPhoto(PhotoSource.Level(key(10)), PhotoId(7)), r.nav.photo.value)
    }

    @Test
    fun `closing the photo goes back to the same level at the same scroll position`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.scrolled(key(10), ScrollSpot(5, 9))
        r.nav.openPhoto(PhotoId(1))
        r.nav.closePhoto()
        runCurrent()
        assertNull(r.nav.photo.value)
        assertEquals(listOf("Pictures"), r.pathNames)
        assertEquals(ScrollSpot(5, 9), r.nav.scrollFor(key(10)))
    }

    @Test
    fun `stepping with no photo open does nothing`() = runTest {
        val r = rig()
        r.nav.stepTo(PhotoId(2))
        assertNull(r.nav.photo.value)
    }

    // ---- Changing Show by ----

    /** Two dated photos in different years and one with no date, all in Pictures and all by one Canon. */
    private fun datedLibrary(version: Long = 1, years: List<Int> = listOf(2019, 2021)) = library(
        version,
        photos = years.map { photoSummary(it.toLong(), 10, "$it.jpg", LocalDateTime.of(it, 12, 25, 10, 0), Camera("Canon", "EOS")) } +
            photoSummary(9, 11, "undated.jpg", camera = Camera("Canon", null)),
    )

    private val byDate = GroupKey.Top(ShowBy.DATE_TAKEN)
    private val year2019 = GroupKey.Year(2019)
    private val december2019 = GroupKey.Month(2019, Month.DECEMBER)

    @Test
    fun `starts at the top level of the Show by it is given, and never shows another first`() = runTest {
        val seen = mutableListOf<GroupKey>()
        val snapshot = MutableStateFlow(snapshotOf(0))
        val nav = NavState(snapshot, Grouping(Locale.ENGLISH), StandardTestDispatcher(testScheduler), backgroundScope, ShowBy.DATE_TAKEN)
        backgroundScope.launch { nav.shown.collect { if (it != null) seen += it.level.key } }
        assertEquals(ShowBy.DATE_TAKEN, nav.showBy)
        runCurrent()
        snapshot.value = datedLibrary(); runCurrent()
        assertEquals(listOf<GroupKey>(byDate), seen)
    }

    @Test
    fun `changing Show by from deep inside a group goes to the top level of the new one`() = runTest {
        val r = rig(datedLibrary())
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(11)); runCurrent()
        r.nav.changeShowBy(ShowBy.DATE_TAKEN); runCurrent()
        assertEquals(byDate, r.nav.shown.value!!.level.key)
        assertEquals(ShowBy.DATE_TAKEN, r.nav.showBy)
        assertEquals(true, r.nav.atTopLevel)
        r.nav.up(); runCurrent()
        assertEquals(byDate, r.nav.shown.value!!.level.key, "nothing leads back to the group she left")
    }

    @Test
    fun `the top level of a Show by starts at the top each time, whatever was scrolled before`() = runTest {
        val r = rig(datedLibrary())
        r.nav.scrolled(top, ScrollSpot(4, 2))
        r.nav.changeShowBy(ShowBy.CAMERA); runCurrent()
        r.nav.scrolled(GroupKey.Top(ShowBy.CAMERA), ScrollSpot(1, 1))
        r.nav.changeShowBy(ShowBy.FOLDER); runCurrent()
        assertEquals(ScrollSpot.TOP, r.nav.scrollFor(top))
        r.nav.changeShowBy(ShowBy.CAMERA); runCurrent()
        assertEquals(ScrollSpot.TOP, r.nav.scrollFor(GroupKey.Top(ShowBy.CAMERA)))
    }

    @Test
    fun `years and months open, go up and keep their scroll positions like folders`() = runTest {
        val r = rig(datedLibrary(), ShowBy.DATE_TAKEN)
        r.nav.scrolled(byDate, ScrollSpot(1, 5))
        r.nav.open(year2019); runCurrent()
        r.nav.scrolled(year2019, ScrollSpot(0, 7))
        r.nav.open(december2019); runCurrent()
        assertEquals(listOf("2019", "December"), r.pathNames)
        r.nav.up(); runCurrent()
        assertEquals(listOf("2019"), r.pathNames)
        assertEquals(ScrollSpot(0, 7), r.nav.scrollFor(year2019))
        r.nav.goTo(null); runCurrent()
        assertEquals(byDate, r.nav.shown.value!!.level.key)
        assertEquals(ScrollSpot(1, 5), r.nav.scrollFor(byDate))
    }

    @Test
    fun `when the last photo of a month goes the nearest level of the same Show by shows`() = runTest {
        val r = rig(datedLibrary(), ShowBy.DATE_TAKEN)
        r.nav.open(year2019); runCurrent()
        r.nav.open(december2019); runCurrent()
        r.snapshot.value = datedLibrary(2, years = listOf(2021)); runCurrent()
        assertEquals(byDate, r.nav.shown.value!!.level.key)
    }

    @Test
    fun `a click on the old level while the new Show by is being worked out is ignored`() = runTest {
        val r = rig(datedLibrary())
        r.nav.changeShowBy(ShowBy.DATE_TAKEN)
        r.nav.open(key(10))
        r.nav.openPhoto(PhotoId(2019))
        runCurrent()
        assertEquals(byDate, r.nav.shown.value!!.level.key)
        assertNull(r.nav.photo.value)
    }

    @Test
    fun `a loose photo opens from its level, the top level included`() = runTest {
        val r = rig(datedLibrary(), ShowBy.DATE_TAKEN)
        r.nav.scrolled(byDate, ScrollSpot(3, 3))
        r.nav.openPhoto(PhotoId(9))
        assertEquals(OpenPhoto(PhotoSource.Level(byDate), PhotoId(9)), r.nav.photo.value)
        r.nav.closePhoto(); runCurrent()
        assertEquals(ScrollSpot(3, 3), r.nav.scrollFor(byDate))
    }

    @Test
    fun `showing a top-level folder group from another Show by goes to it in one move`() = runTest {
        val r = rig(datedLibrary(), ShowBy.CAMERA)
        val seen = mutableListOf<GroupKey>()
        backgroundScope.launch { r.nav.shown.collect { seen += it!!.level.key } }
        runCurrent()
        r.nav.showTopLevelFolder(key(10)); runCurrent()
        assertEquals(listOf(GroupKey.Top(ShowBy.CAMERA), key(10)), seen)
        assertEquals(ShowBy.FOLDER, r.nav.showBy)
    }

    // ---- My photos and Images left out ----

    @Test
    fun `starts in My photos`() = runTest {
        assertEquals(Section.MyPhotos, rig().nav.section.value)
    }

    @Test
    fun `coming back from the left-out images shows the same group at the same scroll position, in each Show by`() = runTest {
        val places = mapOf(ShowBy.FOLDER to key(10), ShowBy.DATE_TAKEN to year2019, ShowBy.CAMERA to GroupKey.Top(ShowBy.CAMERA))
        for ((showBy, group) in places) {
            val r = rig(datedLibrary(), showBy)
            if (group !is GroupKey.Top) { r.nav.open(group); runCurrent() }
            r.nav.scrolled(group, ScrollSpot(3, 12))
            r.nav.goToLeftOut(); runCurrent()
            assertEquals(Section.LeftOut, r.nav.section.value)
            r.nav.goToMyPhotos(); runCurrent()
            assertEquals(Section.MyPhotos, r.nav.section.value)
            assertEquals(group, r.nav.shown.value!!.level.key, "$showBy")
            assertEquals(ScrollSpot(3, 12), r.nav.scrollFor(group), "$showBy")
        }
    }

    @Test
    fun `going to the left-out images from the photo view comes back to the photo's group`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.openPhoto(PhotoId(1))
        r.nav.goToLeftOut()
        r.nav.goToMyPhotos(); runCurrent()
        assertNull(r.nav.photo.value)
        assertEquals(key(10), r.nav.shown.value!!.level.key)
    }

    @Test
    fun `showing a top-level folder group from the left-out images goes to My photos`() = runTest {
        val r = rig()
        r.nav.goToLeftOut()
        r.nav.showTopLevelFolder(key(10)); runCurrent()
        assertEquals(Section.MyPhotos, r.nav.section.value)
        assertEquals(key(10), r.nav.shown.value!!.level.key)
    }

    @Test
    fun `a Show by that is saved only after she went to the left-out images leaves her there`() = runTest {
        val r = rig(datedLibrary())
        r.nav.goToLeftOut()
        r.nav.changeShowBy(ShowBy.DATE_TAKEN); runCurrent()
        assertEquals(Section.LeftOut, r.nav.section.value)
        assertEquals(byDate, r.nav.shown.value!!.level.key)
    }

    @Test
    fun `says how many images were left out`() = runTest {
        val r = rig(library(1).copy(leftOutCount = 4))
        assertEquals(4, assertNotNull(r.nav.shown.value).leftOut)
    }

    // ---- Albums ----

    private val holiday = AlbumId(1)
    private val pets = AlbumId(2)

    @Test
    fun `going to an album from the photo view closes the photo, and My photos comes back to its group and scroll position`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.scrolled(key(10), ScrollSpot(3, 12))
        r.nav.openPhoto(PhotoId(1))
        r.nav.goToAlbum(holiday)
        assertEquals(Section.Album(holiday), r.nav.section.value)
        assertNull(r.nav.photo.value)
        r.nav.goToMyPhotos(); runCurrent()
        assertEquals(key(10), r.nav.shown.value!!.level.key)
        assertEquals(ScrollSpot(3, 12), r.nav.scrollFor(key(10)))
    }

    @Test
    fun `a photo opened from an album goes back to the album at the same scroll position`() = runTest {
        val r = rig()
        r.nav.goToAlbum(holiday)
        r.nav.albumScrolled(holiday, ScrollSpot(9, 4))
        r.nav.openAlbumPhoto(PhotoId(2))
        assertEquals(OpenPhoto(PhotoSource.Album(holiday), PhotoId(2)), r.nav.photo.value)
        r.nav.stepTo(PhotoId(3))
        assertEquals(OpenPhoto(PhotoSource.Album(holiday), PhotoId(3)), r.nav.photo.value)
        r.nav.closePhoto()
        assertEquals(Section.Album(holiday), r.nav.section.value)
        assertEquals(ScrollSpot(9, 4), r.nav.albumScroll)
    }

    @Test
    fun `an album opens at its top, whatever was scrolled before`() = runTest {
        val r = rig()
        r.nav.goToAlbum(holiday)
        r.nav.albumScrolled(holiday, ScrollSpot(9, 4))
        r.nav.goToAlbum(pets)
        assertEquals(ScrollSpot.TOP, r.nav.albumScroll)
        r.nav.albumScrolled(holiday, ScrollSpot(9, 4))
        assertEquals(ScrollSpot.TOP, r.nav.albumScroll, "a late report of the album just left is ignored")
        r.nav.albumScrolled(pets, ScrollSpot(2, 0))
        r.nav.goToMyPhotos()
        r.nav.goToAlbum(pets)
        assertEquals(ScrollSpot.TOP, r.nav.albumScroll)
    }

    @Test
    fun `leaving an album's photo for My photos or the left-out images closes it`() = runTest {
        for (leave in listOf<NavState.() -> Unit>({ goToMyPhotos() }, { goToLeftOut() }, { showTopLevelFolder(null) })) {
            val r = rig()
            r.nav.goToAlbum(holiday)
            r.nav.openAlbumPhoto(PhotoId(2))
            r.nav.leave()
            assertNull(r.nav.photo.value)
        }
    }

    @Test
    fun `a Show by that is saved only after she opened a photo of an album leaves the photo open`() = runTest {
        val r = rig(datedLibrary())
        r.nav.goToAlbum(holiday)
        r.nav.openAlbumPhoto(PhotoId(2))
        r.nav.changeShowBy(ShowBy.DATE_TAKEN); runCurrent()
        assertEquals(OpenPhoto(PhotoSource.Album(holiday), PhotoId(2)), r.nav.photo.value)
        assertEquals(byDate, r.nav.shown.value!!.level.key)
    }

    @Test
    fun `an album's photo opens only from an album`() = runTest {
        val r = rig()
        r.nav.openAlbumPhoto(PhotoId(1))
        assertNull(r.nav.photo.value)
    }

    // ---- Settings and full window mode ----

    @Test
    fun `going to Settings or to Folders closes an open photo, and My photos comes back to its group`() = runTest {
        for ((section, go) in listOf<Pair<Section, NavState.() -> Unit>>(Section.Settings to { goToSettings() }, Section.Folders to { goToFolders() })) {
            val r = rig()
            r.nav.open(key(10)); runCurrent()
            r.nav.openPhoto(PhotoId(1))
            r.nav.go()
            assertEquals(section, r.nav.section.value)
            assertNull(r.nav.photo.value)
            r.nav.goToMyPhotos()
            assertEquals(listOf("Pictures"), r.pathNames)
        }
    }

    @Test
    fun `full window mode is entered from an open photo only, and left at the photo reached`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.enterFullWindow()
        assertEquals(false, r.nav.fullWindow.value)
        r.nav.openPhoto(PhotoId(1))
        r.nav.enterFullWindow()
        assertEquals(true, r.nav.fullWindow.value)
        r.nav.stepTo(PhotoId(2))
        r.nav.leaveFullWindow()
        assertEquals(false, r.nav.fullWindow.value)
        assertEquals(PhotoId(2), r.nav.photo.value?.photo)
    }

    @Test
    fun `closing the photo by any way ends full window mode`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        for (close in listOf(r.nav::closePhoto, r.nav::goToLeftOut, r.nav::goToSettings, { r.nav.changeShowBy(ShowBy.CAMERA) }, { r.nav.goToAlbum(photopher.core.album.AlbumId(1)) })) {
            r.nav.goToMyPhotos()
            r.nav.changeShowBy(ShowBy.FOLDER); runCurrent()
            r.nav.openPhoto(PhotoId(1))
            r.nav.enterFullWindow()
            assertEquals(true, r.nav.fullWindow.value)
            close()
            assertEquals(false, r.nav.fullWindow.value)
        }
    }

    // ---- Where she was before the library moved her ----

    private val withoutHolidays = picturePhotos.filter { it.folder == FolderId(10) || it.folder == FolderId(14) }

    @Test
    fun `where she was is where she is while the library has moved nothing`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.openPhoto(PhotoId(1))
        assertEquals(Whereabouts(Section.MyPhotos, key(10), OpenPhoto(PhotoSource.Level(key(10)), PhotoId(1))), r.nav.whereSheWas(versionBefore = 1))
    }

    @Test
    fun `after the library took the group and the photo away in steps, she was where she was before the first`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(11)); runCurrent()
        r.nav.open(key(12)); runCurrent()
        r.nav.openPhoto(PhotoId(3))
        r.nav.photoLeft(version = 2)
        r.snapshot.value = library(2, photos = picturePhotos.filter { it.folder != FolderId(12) }); runCurrent()
        r.snapshot.value = library(3, photos = withoutHolidays); runCurrent()
        assertEquals(listOf("Pictures"), r.pathNames)
        assertEquals(Whereabouts(Section.MyPhotos, key(12), OpenPhoto(PhotoSource.Level(key(12)), PhotoId(3))), r.nav.whereSheWas(versionBefore = 1))
    }

    @Test
    fun `a move made for an earlier library is no longer where she was`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(11)); runCurrent()
        r.snapshot.value = library(2, photos = withoutHolidays); runCurrent()
        assertEquals(Whereabouts(Section.MyPhotos, key(10), null), r.nav.whereSheWas(versionBefore = 2))
        assertEquals(Whereabouts(Section.MyPhotos, key(11), null), r.nav.whereSheWas(versionBefore = 1), "asking forgets nothing")
        r.nav.forgetMovesUpTo(2)
        assertEquals(Whereabouts(Section.MyPhotos, key(10), null), r.nav.whereSheWas(versionBefore = 1))
    }

    @Test
    fun `closing one photo that has gone leaves another open one, and ends full window mode with its own`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.openPhoto(PhotoId(1))
        r.nav.enterFullWindow()
        assertEquals(false, r.nav.closeIfOpen(PhotoId(2)))
        assertEquals(PhotoId(1), r.nav.photo.value?.photo)
        assertEquals(true, r.nav.closeIfOpen(PhotoId(1)))
        assertEquals(null, r.nav.photo.value)
        assertEquals(false, r.nav.fullWindow.value)
        assertEquals(false, r.nav.closeIfOpen(PhotoId(1)))
    }

    @Test
    fun `where she goes herself after the library moved her does not change where she was`() = runTest {
        val r = rig()
        r.nav.open(key(10)); runCurrent()
        r.nav.open(key(11)); runCurrent()
        r.snapshot.value = library(2, photos = withoutHolidays); runCurrent()
        r.nav.goToSettings()
        assertEquals(Whereabouts(Section.MyPhotos, key(11), null), r.nav.whereSheWas(versionBefore = 1))
    }
}
