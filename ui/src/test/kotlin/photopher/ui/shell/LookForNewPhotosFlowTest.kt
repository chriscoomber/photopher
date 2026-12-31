package photopher.ui.shell

import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.place.TrackedFolderId
import photopher.core.ports.LockJobs
import photopher.core.ports.SaveResult
import photopher.core.tracking.StopImpact
import photopher.core.work.LockJob
import photopher.core.work.LockState
import photopher.core.tracking.AddCheck
import photopher.services.tracking.FolderNaming
import photopher.services.tracking.FolderStopping
import photopher.ui.FakeAlbums
import photopher.ui.FakeFolderAdding
import photopher.ui.FakeFolderPicker
import photopher.ui.albums.AlbumFlow
import photopher.ui.dialogs.AddFolderFlow
import photopher.ui.folderNode
import photopher.ui.folders.ChangeNameFlow
import photopher.ui.folders.StopFolderFlow
import photopher.ui.nav.NavState
import photopher.ui.photoSummary
import photopher.ui.pickedFolder
import photopher.ui.select.SelectionState
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.nio.file.Path
import java.time.Instant
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The button's press beside the real flows it must never cross. */
@OptIn(ExperimentalCoroutinesApi::class)
class LookForNewPhotosFlowTest {
    private val pictures = trackedFolder(1, "C:\\Pictures", "Pictures")
    private val holidays = Path.of("C:\\Holidays")

    private inner class Rig(scope: TestScope, library: LibrarySnapshot) : FolderStopping, LockJobs {
        val snapshot = MutableStateFlow(library)
        val lock = MutableStateFlow<LockState>(LockState.Idle)
        val sent = mutableListOf<LockJob>()
        val messages = MessagesState()
        val selecting = SelectionState()
        val picker = FakeFolderPicker(holidays)
        val adding = FakeFolderAdding()
        var impact: suspend () -> StopImpact? = { StopImpact(pictures, null, 0, emptySet(), forgetsChoices = false, staying = emptyList()) }
        var stopAnswer: suspend () -> SaveResult<Boolean> = { SaveResult.Ok(true) }
        var nameAnswer: suspend () -> SaveResult<Boolean> = { SaveResult.Ok(true) }
        private val grouping = Grouping(Locale.ROOT)
        private val cpu = StandardTestDispatcher(scope.testScheduler)
        private val main = scope.backgroundScope
        private val doublePress = DoublePressGuard(main)
        val nav = NavState(snapshot, grouping, cpu, main, ShowBy.FOLDER)
        val addFolder = AddFolderFlow(picker, adding, lock, main) {}
        val changeName = ChangeNameFlow({ _, _ -> nameAnswer() }, snapshot, lock, main) {}
        val stopFolder = StopFolderFlow(this, grouping, snapshot, nav.section, lock, messages, cpu, main, otherDialogOpen = { false }) {}
        val albumFlow = AlbumFlow(FakeAlbums(), MutableStateFlow(emptyList()), nav, messages, selecting, DoublePressGuard(main), lock, main) {}
        val look = LookForNewPhotosFlow(this, snapshot, lock, nav, selecting, listOf(addFolder, changeName, stopFolder, albumFlow), messages, doublePress, main)

        override suspend fun stopImpact(library: LibrarySnapshot, id: TrackedFolderId) = impact()
        override suspend fun stop(id: TrackedFolderId) = stopAnswer()

        /** As the work queue: the lock is on before this returns. */
        override suspend fun send(job: LockJob) {
            sent += job
            lock.value = LockState.Locked(job.kind, 0, 0, Instant.EPOCH)
        }
    }

    private fun TestScope.rig(
        library: LibrarySnapshot = snapshotOf(1, listOf(pictures), listOf(folderNode(10, "C:\\Pictures")), listOf(photoSummary(1, 10, "a.jpg"))),
    ) = Rig(this, library).also { runCurrent() }

    private val oneLook = listOf<LockJob>(LockJob.LookForNewPhotos)

    /** A press now does nothing; checked at each moment of a flow. */
    private fun Rig.assertPressDoesNothing(moment: String) {
        look.start()
        assertEquals(emptyList(), sent, moment)
        assertIs<LockState.Idle>(lock.value, moment)
    }

    @Test
    fun `a press puts the lock on before anything else can happen`() = runTest {
        val r = rig()
        r.look.start()
        assertIs<LockState.Locked>(r.lock.value)
        assertEquals(oneLook, r.sent)
    }

    @Test
    fun `without folders, during a lock, while selecting and in full window mode a press does nothing`() = runTest {
        val none = rig(snapshotOf(1))
        none.assertPressDoesNothing("no folders")
        val locked = rig()
        locked.look.start()
        locked.look.start()
        assertEquals(oneLook, locked.sent)
        val selecting = rig()
        selecting.selecting.select()
        selecting.assertPressDoesNothing("selecting")
        val filling = rig()
        filling.nav.openPhoto(PhotoId(1)); runCurrent()
        filling.nav.enterFullWindow(); runCurrent()
        filling.assertPressDoesNothing("full window")
    }

    @Test
    fun `the second click of a double-click starts no other look, however short the first one was`() = runTest {
        val r = rig()
        r.look.start()
        r.lock.value = LockState.Idle
        r.look.start()
        assertEquals(oneLook, r.sent)
        advanceTimeBy(DoublePressGuard.HOLD_MILLIS + 1)
        r.look.start()
        assertEquals(oneLook + oneLook, r.sent)
    }

    @Test
    fun `a press takes away the message of the look before, and one that does nothing leaves it`() = runTest {
        val notice = LookedForNewPhotosNotice(LookedForNewPhotosNotice.Outcome.Looked(3, 0, emptyList()))
        val r = rig()
        r.messages.addNotice(notice)
        r.selecting.select()
        r.look.start()
        assertEquals(listOf<Notice>(notice), r.messages.notices.value)
        r.selecting.stop()
        r.look.start()
        assertEquals(emptyList(), r.messages.notices.value)
    }

    @Test
    fun `a press does nothing from the moment a folder is being picked until it is added`() = runTest {
        val r = rig()
        val picked = CompletableDeferred<Path?>()
        val checked = CompletableDeferred<AddCheck>()
        val added = CompletableDeferred<SaveResult<TrackedFolderId>>()
        r.picker.answer = { picked.await() }
        r.adding.checkAnswer = { checked.await() }
        r.adding.addAnswer = { _, _ -> added.await() }
        r.addFolder.start()
        r.assertPressDoesNothing("just pressed")
        runCurrent()
        r.assertPressDoesNothing("the picker is open")
        picked.complete(holidays)
        r.assertPressDoesNothing("the picker has just closed")
        runCurrent()
        r.assertPressDoesNothing("the folder is being checked")
        checked.complete(AddCheck.CanAdd(pickedFolder(holidays.toString())))
        r.assertPressDoesNothing("the dialog is about to open")
        runCurrent()
        assertNotNull(r.addFolder.dialog.value)
        r.assertPressDoesNothing("the dialog is open")
        r.addFolder.confirm()
        r.assertPressDoesNothing("just confirmed")
        runCurrent()
        r.assertPressDoesNothing("the folder is being added")
        added.complete(SaveResult.DiskFull); runCurrent()
        r.look.start()
        assertEquals(oneLook, r.sent)
    }

    @Test
    fun `a press does nothing from the moment stopping a folder is asked for until it is stopped`() = runTest {
        val r = rig()
        val worked = CompletableDeferred<StopImpact?>()
        val stopped = CompletableDeferred<SaveResult<Boolean>>()
        r.impact = { worked.await() }
        r.stopAnswer = { stopped.await() }
        r.nav.goToFolders(); runCurrent()
        r.stopFolder.open(pictures.id)
        r.assertPressDoesNothing("just pressed")
        runCurrent()
        r.assertPressDoesNothing("what she would lose is being worked out")
        worked.complete(StopImpact(pictures, null, 0, emptySet(), forgetsChoices = false, staying = emptyList()))
        r.assertPressDoesNothing("the dialog is about to open")
        runCurrent()
        assertNotNull(r.stopFolder.dialog.value)
        r.assertPressDoesNothing("the dialog is open")
        r.stopFolder.confirm()
        r.assertPressDoesNothing("just confirmed")
        runCurrent()
        r.assertPressDoesNothing("the folder is being stopped")
        stopped.complete(SaveResult.Ok(true)); runCurrent()
        r.look.start()
        assertEquals(oneLook, r.sent)
    }

    @Test
    fun `a press does nothing while a folder's or an album's dialog is open, or what it confirmed is being saved`() = runTest {
        val r = rig()
        val saved = CompletableDeferred<SaveResult<Boolean>>()
        r.nameAnswer = { saved.await() }
        r.changeName.open(pictures.id)
        r.assertPressDoesNothing("the name box is open")
        r.changeName.confirm()
        r.assertPressDoesNothing("the name is being saved")
        saved.complete(SaveResult.Ok(true)); runCurrent()
        r.albumFlow.newAlbum()
        r.assertPressDoesNothing("the new album's name box is open")
        r.albumFlow.dismiss()
        r.look.start()
        assertEquals(oneLook, r.sent)
    }

    @Test
    fun `once a look is accepted no flow begins and no dialog opens`() = runTest {
        val r = rig()
        r.nav.goToFolders(); runCurrent()
        r.look.start()
        r.addFolder.start()
        r.changeName.open(pictures.id)
        r.stopFolder.open(pictures.id)
        r.albumFlow.newAlbum()
        runCurrent()
        assertEquals(0, r.picker.opens)
        assertNull(r.addFolder.dialog.value)
        assertNull(r.changeName.dialog.value)
        assertNull(r.stopFolder.dialog.value)
        assertNull(r.albumFlow.dialog.value)
    }
}
