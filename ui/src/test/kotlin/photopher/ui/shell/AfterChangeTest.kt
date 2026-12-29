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
    )

    private suspend fun TestScope.rig(showBy: ShowBy = ShowBy.FOLDER): Rig {
        val outcomes = MutableSharedFlow<LockOutcome>(extraBufferCapacity = 8)
        val snapshot = MutableStateFlow(library)
        val grouping = spyk(Grouping(Locale.ROOT))
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val nav = NavState(snapshot, grouping, cpu, backgroundScope, showBy)
        val messages = MessagesState()
        val file = FakeSettingsFile(Settings(showBy))
        val prefs = Prefs.load(file)
        val choice = ShowByChoice(prefs, nav, MutableStateFlow(LockState.Idle), backgroundScope) {}
        val after = AfterChange(outcomes, messages, nav, snapshot, grouping, choice, cpu, backgroundScope)
        runCurrent()
        return Rig(outcomes, messages, nav, after, file, prefs, snapshot, grouping, cpu, choice)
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
}
