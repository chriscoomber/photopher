package photopher.ui.shell

import io.mockk.every
import io.mockk.spyk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.grouping.GroupKey
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.library.TrackedFolder
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.place.TrackedFolderId
import photopher.core.ports.SaveResult
import photopher.core.scan.AddedFolderSummary
import photopher.core.scan.ScanResult
import photopher.core.settings.Settings
import photopher.core.work.LibraryChange
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import photopher.core.work.LockState
import photopher.core.work.StopReason
import photopher.services.settings.Prefs
import photopher.ui.FakeSettingsFile
import photopher.ui.RecordingDispatcher
import photopher.ui.browse.ShowByChoice
import photopher.ui.folderNode
import photopher.ui.nav.NavState
import photopher.ui.nav.Section
import photopher.ui.photoSummary
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class AfterChangeTest {
    private val holidaysId = TrackedFolderId(2)

    /** Pictures (tracked 1, folder 10, a photo) and Holidays (tracked 2, folder 20) › 2020 (21, a photo): a chain. */
    private val library: LibrarySnapshot = snapshotOf(
        1,
        listOf(trackedFolder(1, "C:\\Pictures", "Pictures"), trackedFolder(2, "C:\\Holidays", "Holidays")),
        listOf(folderNode(10, "C:\\Pictures"), folderNode(20, "C:\\Holidays"), folderNode(21, "C:\\Holidays\\2020", parent = 20)),
        listOf(photoSummary(1, 10, "a.jpg"), photoSummary(2, 21, "b.jpg")),
    )

    private class Rig(
        val outcomes: MutableSharedFlow<LockOutcome>,
        val messages: MessagesState,
        val nav: NavState,
        val after: AfterChange,
        val file: FakeSettingsFile,
        val prefs: Prefs,
        val snapshot: MutableStateFlow<LibrarySnapshot>,
        val grouping: Grouping,
        val cpu: RecordingDispatcher,
        val choice: ShowByChoice,
        val filesChanged: List<Set<PhotoId>>,
    )

    private suspend fun TestScope.rig(showBy: ShowBy = ShowBy.FOLDER): Rig {
        val outcomes = MutableSharedFlow<LockOutcome>(extraBufferCapacity = 8)
        val snapshot = MutableStateFlow(library)
        val grouping = spyk(Grouping(Locale.ROOT))
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val nav = NavState(snapshot, grouping, cpu, backgroundScope, showBy)
        val messages = MessagesState()
        val filesChanged = mutableListOf<Set<PhotoId>>()
        val file = FakeSettingsFile(Settings(showBy))
        val prefs = Prefs.load(file)
        val choice = ShowByChoice(prefs, nav, MutableStateFlow(LockState.Idle), backgroundScope) {}
        val after = AfterChange(outcomes, messages, nav, snapshot, grouping, choice, cpu, backgroundScope) { filesChanged += it }
        runCurrent()
        return Rig(outcomes, messages, nav, after, file, prefs, snapshot, grouping, cpu, choice, filesChanged)
    }

    private val outer = trackedFolder(7, "C:\\Pictures", "Pictures")

    private fun finished(photos: Int, alreadyInsideOf: TrackedFolder? = null, newPhotos: Int = photos, leftOut: Int = 0) =
        LockOutcome.Finished(
            LockJob.FolderAdded(holidaysId, "Holidays"),
            ScanResult.Finished(emptyList(), emptyList(), newPhotos, 0, addedFolder = AddedFolderSummary(photos, alreadyInsideOf, leftOut)),
        )

    @Test
    fun `an added folder with photos raises the found notice with its name and count`() = runTest {
        val r = rig()
        r.outcomes.emit(finished(340)); runCurrent()
        assertEquals(listOf<Notice>(FolderAddedNotice(holidaysId, "Holidays", FolderAddedNotice.Found(340))), r.messages.notices.value)
    }

    @Test
    fun `an added folder with nothing in it raises the nothing-found notice`() = runTest {
        val r = rig()
        r.outcomes.emit(finished(0)); runCurrent()
        assertEquals(FolderAddedNotice.NothingFound, (r.messages.notices.value.single() as FolderAddedNotice).outcome)
    }

    @Test
    fun `an added folder with only left-out images raises the left-out notice with their count`() = runTest {
        val r = rig()
        r.outcomes.emit(finished(0, leftOut = 4)); runCurrent()
        assertEquals(FolderAddedNotice.OnlyLeftOut(4), (r.messages.notices.value.single() as FolderAddedNotice).outcome)
    }

    @Test
    fun `an added folder with photos and left-out images counts only the photos`() = runTest {
        val r = rig()
        r.outcomes.emit(finished(340, leftOut = 4)); runCurrent()
        assertEquals(FolderAddedNotice.Found(340), (r.messages.notices.value.single() as FolderAddedNotice).outcome)
    }

    @Test
    fun `a folder already inside another keeps its own wording, whatever was left out`() = runTest {
        val r = rig()
        r.outcomes.emit(finished(0, alreadyInsideOf = outer, newPhotos = 0, leftOut = 4)); runCurrent()
        assertEquals(FolderAddedNotice.AlreadyInside(outer.id, "Pictures"), (r.messages.notices.value.single() as FolderAddedNotice).outcome)
    }

    @Test
    fun `check them goes to the left-out images, out of the photo view, and leaves the notice in place`() = runTest {
        val r = rig()
        r.outcomes.emit(finished(0, leftOut = 4)); runCurrent()
        val notices = r.messages.notices.value
        r.nav.open(GroupKey.Folder(FolderId(10))); runCurrent()
        r.nav.openPhoto(PhotoId(1))
        r.after.checkThem(); runCurrent()
        assertEquals(Section.LeftOut, r.nav.section.value)
        assertNull(r.nav.photo.value)
        assertEquals(notices, r.messages.notices.value)
    }

    @Test
    fun `a folder whose photos were already in Photopher raises the already-inside notice naming the outer folder`() = runTest {
        val r = rig()
        r.outcomes.emit(finished(0, alreadyInsideOf = outer, newPhotos = 0)); runCurrent()
        assertEquals(FolderAddedNotice.AlreadyInside(outer.id, "Pictures"), (r.messages.notices.value.single() as FolderAddedNotice).outcome)
    }

    @Test
    fun `other jobs, and an added folder's look that stopped, raise no notice`() = runTest {
        val r = rig()
        r.outcomes.emit(LockOutcome.Finished(LockJob.StartupCheck, ScanResult.Finished(emptyList(), emptyList(), 3, 0)))
        r.outcomes.emit(LockOutcome.JobStopped(LockJob.FolderAdded(holidaysId, "Holidays"), StopReason.DISK_FULL))
        runCurrent()
        assertEquals(emptyList(), r.messages.notices.value)
    }

    @Test
    fun `show them goes to the folder's top-level group, a chain's included, out of the photo view`() = runTest {
        val r = rig()
        r.nav.open(GroupKey.Folder(FolderId(10))); runCurrent()
        r.nav.openPhoto(PhotoId(1))
        val notice = FolderAddedNotice(holidaysId, "Holidays", FolderAddedNotice.Found(1))
        r.after.showThem(notice); runCurrent()
        assertNull(r.nav.photo.value)
        assertEquals(listOf("Holidays › 2020"), r.nav.shown.value!!.level.path.map { it.name })
    }

    @Test
    fun `show them leaves the notice in place, only OK removes it`() = runTest {
        val r = rig()
        r.outcomes.emit(finished(1)); runCurrent()
        val notice = r.messages.notices.value.single() as FolderAddedNotice
        r.after.showThem(notice); runCurrent()
        assertEquals(listOf<Notice>(notice), r.messages.notices.value)
    }

    @Test
    fun `show them for a folder with no group goes to the top level`() = runTest {
        val r = rig()
        r.nav.open(GroupKey.Folder(FolderId(10))); runCurrent()
        r.after.showThem(FolderAddedNotice(TrackedFolderId(77), "Gone", FolderAddedNotice.Found(1))); runCurrent()
        assertEquals(true, r.nav.atTopLevel)
    }

    @Test
    fun `show them from another Show by saves Folder and then shows the folder's group`() = runTest {
        val r = rig(ShowBy.CAMERA)
        r.after.showThem(FolderAddedNotice(holidaysId, "Holidays", FolderAddedNotice.Found(1))); runCurrent()
        assertEquals(listOf(Settings(ShowBy.FOLDER)), r.file.saved)
        assertEquals(ShowBy.FOLDER, r.nav.showBy)
        assertEquals(listOf("Holidays › 2020"), r.nav.shown.value!!.level.path.map { it.name })
    }

    @Test
    fun `show them when the choice can't be saved leaves her where she is, an open photo included`() = runTest {
        val r = rig(ShowBy.CAMERA)
        r.nav.openPhoto(PhotoId(1)); runCurrent()
        r.file.answer = { SaveResult.DiskFull }
        r.after.showThem(FolderAddedNotice(holidaysId, "Holidays", FolderAddedNotice.Found(1))); runCurrent()
        assertEquals(PhotoId(1), r.nav.photo.value?.photo)
        assertEquals(GroupKey.Top(ShowBy.CAMERA), r.nav.shown.value!!.level.key)
        assertEquals(ShowBy.CAMERA, r.prefs.settings.value.showBy)
    }

    private val showHolidays = FolderAddedNotice(holidaysId, "Holidays", FolderAddedNotice.Found(1))

    /** Runs [meanwhile] once, while the group **Show them** goes to is being worked out. */
    private fun Rig.duringTheLookup(meanwhile: () -> Unit) {
        var first = true
        every { grouping.topLevelKeyOf(any(), any()) } answers {
            if (first) { first = false; meanwhile() }
            callOriginal()
        }
    }

    @Test
    fun `show them works out the group on the CPU dispatcher`() = runTest {
        val r = rig(ShowBy.CAMERA)
        val onCpu = mutableListOf<Boolean>()
        every { r.grouping.topLevelKeyOf(any(), any()) } answers { onCpu += r.cpu.isRunningOnIt; callOriginal() }
        r.after.showThem(showHolidays); runCurrent()
        assertEquals(listOf(true), onCpu)
    }

    @Test
    fun `show them goes to the folder's group as it is after a change that comes meanwhile`() = runTest {
        val r = rig(ShowBy.CAMERA)
        // A photo in Holidays itself splits the chain: its top-level group is then Holidays, not Holidays › 2020.
        r.duringTheLookup {
            val added = photoSummary(3, 20, "c.jpg")
            r.snapshot.value = library.copy(version = 2, photos = library.photos + (added.id to added))
        }
        r.after.showThem(showHolidays); runCurrent()
        assertEquals(listOf("Holidays"), r.nav.shown.value!!.level.path.map { it.name })
    }

    @Test
    fun `show them still goes to the folder when she opens a group or a photo meanwhile`() = runTest {
        for (click in listOf<(Rig) -> Unit>({ it.nav.openPhoto(PhotoId(1)) }, { it.nav.open(GroupKey.Folder(FolderId(10))) })) {
            val r = rig()
            r.duringTheLookup { click(r) }
            r.after.showThem(showHolidays); runCurrent()
            assertNull(r.nav.photo.value)
            assertEquals(listOf("Holidays › 2020"), r.nav.shown.value!!.level.path.map { it.name })
        }
    }

    @Test
    fun `a Show by button pressed while show them finds the group wins, on screen and in the file`() = runTest {
        val r = rig(ShowBy.CAMERA)
        r.duringTheLookup { r.choice.choose(ShowBy.DATE_TAKEN) }
        r.after.showThem(showHolidays); runCurrent()
        assertEquals(GroupKey.Top(ShowBy.DATE_TAKEN), r.nav.shown.value!!.level.key)
        assertEquals(Settings(ShowBy.DATE_TAKEN), r.file.content)
    }

    // ---- What went away while the app was locked ----

    /** The library without Holidays' only photo, as version [version]. */
    private fun withoutHolidays(version: Long) = library.copy(version = version, photos = library.photos - PhotoId(2))

    private val holidayPhoto = library.photos.getValue(PhotoId(2))
    private val holidays = GroupKey.Folder(FolderId(21))
    private val bothGone = listOf(OpenPhotoRemovedNotice("b.jpg", album = null), GroupEmptiedNotice)

    private fun checked(change: LibraryChange) =
        LockOutcome.Finished(LockJob.StartupCheck, ScanResult.Finished(emptyList(), emptyList(), 0, 0), change)

    private suspend fun TestScope.openHolidayPhoto(): Rig = rig().also { r ->
        r.nav.open(holidays); runCurrent()
        r.nav.openPhoto(PhotoId(2)); runCurrent()
    }

    @Test
    fun `an outcome that comes before the window has the new library already tells what went away`() = runTest {
        val r = openHolidayPhoto()
        r.outcomes.emit(checked(LibraryChange(1, withoutHolidays(2), listOf(holidayPhoto)))); runCurrent()
        assertEquals(bothGone, r.messages.notices.value)
    }

    @Test
    fun `an outcome that comes after the window moved to what is left tells the same`() = runTest {
        val r = openHolidayPhoto()
        r.nav.photoLeft(version = 2)
        r.snapshot.value = withoutHolidays(2); runCurrent()
        r.outcomes.emit(checked(LibraryChange(1, withoutHolidays(2), listOf(holidayPhoto)))); runCurrent()
        assertEquals(bothGone, r.messages.notices.value)
    }

    @Test
    fun `work that stopped early tells what went away until then`() = runTest {
        val r = openHolidayPhoto()
        r.outcomes.emit(LockOutcome.JobStopped(LockJob.StartupCheck, StopReason.UNEXPECTED, LibraryChange(1, withoutHolidays(2), listOf(holidayPhoto)))); runCurrent()
        assertEquals(bothGone, r.messages.notices.value)
    }

    @Test
    fun `what went away stacks above the added folder's own notice`() = runTest {
        val r = openHolidayPhoto()
        r.outcomes.emit(finished(3).copy(library = LibraryChange(1, withoutHolidays(2), listOf(holidayPhoto)))); runCurrent()
        assertEquals(listOf(NoticeKind.OPEN_PHOTO_REMOVED, NoticeKind.GROUP_GONE, NoticeKind.FOLDER_ADDED), r.messages.notices.value.map { it.kind })
    }

    @Test
    fun `one lock straight after another says it once, also when the window follows late`() = runTest {
        val r = openHolidayPhoto()
        r.outcomes.emit(checked(LibraryChange(1, withoutHolidays(2), listOf(holidayPhoto)))); runCurrent()
        r.messages.notices.value.forEach(r.messages::dismiss)
        // The window has not left the photo yet, and the second look finds another one gone.
        val nothing = library.copy(version = 3, photos = emptyMap())
        r.outcomes.emit(checked(LibraryChange(2, nothing, listOf(library.photos.getValue(PhotoId(1)))))); runCurrent()
        assertEquals(emptyList(), r.messages.notices.value)
    }

    @Test
    fun `a group she emptied herself and filled again by an undo is not where she was`() = runTest {
        val r = rig()
        r.nav.open(holidays); runCurrent()
        r.snapshot.value = withoutHolidays(2); runCurrent()
        r.snapshot.value = library.copy(version = 3); runCurrent()
        // She is at the top level since; now the file goes.
        r.outcomes.emit(checked(LibraryChange(3, withoutHolidays(4), listOf(holidayPhoto)))); runCurrent()
        assertEquals(emptyList(), r.messages.notices.value)
    }

    // ---- The end of a look for new photos ----

    private fun looked(newPhotos: Int = 0, newLeftOut: Int = 0, vararg notReached: Long) = LockOutcome.Finished(
        LockJob.LookForNewPhotos,
        ScanResult.Finished(emptyList(), emptyList(), newPhotos, 0, newLeftOut = newLeftOut, notReached = notReached.map(::TrackedFolderId).toSet()),
    )

    @Test
    fun `a look's end always says what it found, also nothing`() = runTest {
        for ((photos, leftOut) in listOf(0 to 0, 23 to 0, 1 to 8)) {
            val r = rig()
            r.outcomes.emit(looked(photos, leftOut)); runCurrent()
            assertEquals(listOf<Notice>(LookedForNewPhotosNotice(LookedForNewPhotosNotice.Outcome.Looked(photos, leftOut, emptyList()))), r.messages.notices.value)
        }
    }

    @Test
    fun `when no folder could be reached at the end but something was found before, it says what, and names the folders`() = runTest {
        for ((photos, leftOut) in listOf(3 to 0, 0 to 2, 3 to 2)) {
            val r = rig()
            r.outcomes.emit(looked(photos, leftOut, 1, 2)); runCurrent()
            assertEquals(LookedForNewPhotosNotice(LookedForNewPhotosNotice.Outcome.Looked(photos, leftOut, listOf("Holidays", "Pictures"))), r.messages.notices.value.single())
        }
    }

    @Test
    fun `it names the folders it couldn't look in, A to Z, or says it could look in none`() = runTest {
        val r = rig()
        r.outcomes.emit(looked(3, 0, 1)); runCurrent()
        assertEquals(LookedForNewPhotosNotice(LookedForNewPhotosNotice.Outcome.Looked(3, 0, listOf("Pictures"))), r.messages.notices.value.single())
        r.outcomes.emit(looked(0, 0, 1, 2)); runCurrent()
        assertEquals(LookedForNewPhotosNotice(LookedForNewPhotosNotice.Outcome.NothingReached), r.messages.notices.value.single())
        r.snapshot.value = library.copy(version = 2, trackedFolders = library.trackedFolders + trackedFolder(3, "D:\\Third", "Archive"))
        runCurrent()
        r.outcomes.emit(looked(0, 0, 1, 2)); runCurrent()
        assertEquals(LookedForNewPhotosNotice(LookedForNewPhotosNotice.Outcome.Looked(0, 0, listOf("Holidays", "Pictures"))), r.messages.notices.value.single())
    }

    @Test
    fun `a look that stopped early says nothing yet`() = runTest {
        val r = rig()
        r.outcomes.emit(LockOutcome.JobStopped(LockJob.LookForNewPhotos, StopReason.DISK_FULL)); runCurrent()
        assertEquals(emptyList(), r.messages.notices.value)
    }

    @Test
    fun `after any work the photos whose files changed are passed on, also when it stopped early`() = runTest {
        val r = rig()
        val change = LibraryChange(1, library, emptyList(), changed = setOf(PhotoId(2)))
        r.outcomes.emit(LockOutcome.Finished(LockJob.StartupCheck, ScanResult.Finished(emptyList(), emptyList(), 0, 0), change))
        r.outcomes.emit(LockOutcome.JobStopped(LockJob.LookForNewPhotos, StopReason.UNEXPECTED, change))
        runCurrent()
        assertEquals(listOf(setOf(PhotoId(2)), setOf(PhotoId(2))), r.filesChanged)
    }

    @Test
    fun `the startup check says nothing, whatever it found, when nothing she had open has gone`() = runTest {
        val r = rig()
        val gone = LibraryChange(1, library.copy(version = 2, photos = library.photos - PhotoId(2)), listOf(library.photos.getValue(PhotoId(2))))
        val found = ScanResult.Finished(listOf(holidaysId), emptyList(), newPhotos = 9, skippedItems = 4, madeMissing = 1, newLeftOut = 3)
        r.outcomes.emit(LockOutcome.Finished(LockJob.StartupCheck, found, gone)); runCurrent()
        assertEquals(emptyList(), r.messages.notices.value)
    }
}
