package photopher.ui.folders

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.album.AlbumId
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.place.TrackedFolderId
import photopher.core.ports.SaveResult
import photopher.core.tracking.StopImpact
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.services.tracking.FolderStopping
import photopher.ui.album
import photopher.ui.dialogs.FolderDialog
import photopher.ui.nav.Section
import photopher.ui.shell.ActionMessage
import photopher.ui.shell.FolderAddedNotice
import photopher.ui.shell.MessagesState
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.time.Instant
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class StopFolderFlowTest {
    private val pictures = trackedFolder(1, "C:\\Pictures", "Pictures")
    private val scans = trackedFolder(2, "C:\\Pictures\\Scans", "scans", reachedByOuter = true)
    private val holidays = trackedFolder(3, "C:\\Pictures\\Holidays", "Holidays", reachedByOuter = true)

    private inner class Rig(scope: TestScope) : FolderStopping {
        val snapshot = MutableStateFlow(
            snapshotOf(1, listOf(pictures, scans, holidays)).copy(albums = listOf(album(1, "zoo"), album(2, "Family"), album(3, "Best")).associateBy { it.id }),
        )
        val section = MutableStateFlow<Section>(Section.Folders)
        val lock = MutableStateFlow<LockState>(LockState.Idle)
        val messages = MessagesState()
        val stopped = mutableListOf<Long>()
        val problems = mutableListOf<String>()
        var otherDialog = false
        var impact: suspend () -> StopImpact? = { StopImpact(pictures, null, 5, setOf(AlbumId(1), AlbumId(2)), forgetsChoices = true, staying = listOf(scans, holidays)) }
        var answer: suspend () -> SaveResult<Boolean> = { SaveResult.Ok(true) }

        override suspend fun stopImpact(library: LibrarySnapshot, id: TrackedFolderId) = impact()

        override suspend fun stop(id: TrackedFolderId): SaveResult<Boolean> {
            stopped += id.value
            return answer()
        }

        val flow = StopFolderFlow(
            this, Grouping(Locale.ROOT), snapshot, section, lock, messages, StandardTestDispatcher(scope.testScheduler), scope.backgroundScope,
            otherDialogOpen = { otherDialog }, reportProblem = { problems += it },
        )
        val dialog: FolderDialog.StopUsing? get() = flow.dialog.value
    }

    @Test
    fun `the dialog says what is lost and what stays, with the names A to Z`() = runTest {
        val r = Rig(this)
        r.flow.open(pictures.id); runCurrent()
        assertEquals(FolderDialog.StopUsing("Pictures", null, 5, listOf("Family", "zoo"), forgetsChoices = true, staying = listOf("Holidays", "scans")), r.dialog)
    }

    @Test
    fun `for a folder still shown inside another it names that one`() = runTest {
        val r = Rig(this)
        r.impact = { StopImpact(holidays, pictures, 0, emptySet(), forgetsChoices = false, staying = emptyList()) }
        r.flow.open(holidays.id); runCurrent()
        assertEquals(FolderDialog.StopUsing("Holidays", "Pictures", 0, emptyList(), forgetsChoices = false, staying = emptyList()), r.dialog)
    }

    @Test
    fun `confirming closes the dialog, stops the folder and then says so`() = runTest {
        val r = Rig(this)
        r.messages.addNotice(FolderAddedNotice(pictures.id, "Pictures", FolderAddedNotice.Found(3)))
        val gate = CompletableDeferred<SaveResult<Boolean>>()
        r.answer = { gate.await() }
        r.flow.open(pictures.id); runCurrent()
        r.flow.confirm()
        assertNull(r.dialog)
        runCurrent()
        assertEquals(listOf(1L), r.stopped)
        assertNull(r.messages.action.value)
        gate.complete(SaveResult.Ok(true)); runCurrent()
        assertEquals(ActionMessage.FolderStopped("Pictures"), r.messages.action.value)
        assertEquals(emptyList(), r.messages.notices.value)
    }

    @Test
    fun `cancel stops nothing, and it can be opened again`() = runTest {
        val r = Rig(this)
        r.flow.open(pictures.id); runCurrent()
        r.flow.dismiss()
        r.flow.confirm(); runCurrent()
        assertNull(r.dialog)
        assertEquals(emptyList(), r.stopped)
        r.flow.open(pictures.id); runCurrent()
        assertNotNull(r.dialog)
    }

    @Test
    fun `nothing opens during a lock, a second time, while a folder is being stopped, or for one that is gone`() = runTest {
        val r = Rig(this)
        val locked = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.EPOCH)
        r.lock.value = locked
        r.flow.open(pictures.id); runCurrent()
        assertNull(r.dialog)
        r.lock.value = LockState.Idle

        var asked = 0
        val found = r.impact
        r.impact = { asked++; found() }
        r.flow.open(pictures.id); r.flow.open(pictures.id); runCurrent()
        r.flow.open(pictures.id); runCurrent()
        assertEquals(1, asked)

        val gate = CompletableDeferred<SaveResult<Boolean>>()
        r.answer = { gate.await() }
        r.flow.confirm(); runCurrent()
        r.flow.open(scans.id); runCurrent()
        assertNull(r.dialog)
        gate.complete(SaveResult.Ok(true)); runCurrent()

        r.impact = { null }
        r.flow.open(pictures.id); runCurrent()
        assertNull(r.dialog)
        assertEquals(emptyList(), r.problems)
    }

    @Test
    fun `it does not open over what she turned to while it was being worked out`() = runTest {
        val changes = listOf<(Rig) -> Unit>(
            { it.section.value = Section.MyPhotos }, { it.otherDialog = true }, { it.lock.value = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.EPOCH) },
        )
        for (change in changes) {
            val r = Rig(this)
            r.flow.open(pictures.id)
            change(r)
            runCurrent()
            assertNull(r.dialog)
        }
    }

    @Test
    fun `when it can't be worked out what is lost, nothing opens, and it is reported and can be tried again`() = runTest {
        val r = Rig(this)
        val found = r.impact
        r.impact = { error("broken") }
        r.flow.open(pictures.id); runCurrent()
        assertNull(r.dialog)
        assertEquals(1, r.problems.size)
        r.impact = found
        r.flow.open(pictures.id); runCurrent()
        assertNotNull(r.dialog)
    }

    @Test
    fun `a full disk or an unexpected failure is reported once without a message, and it can be tried again`() = runTest {
        for (failing in listOf<suspend () -> SaveResult<Boolean>>({ SaveResult.DiskFull }, { error("broken") })) {
            val r = Rig(this)
            r.messages.showAction(ActionMessage.Copied)
            r.answer = failing
            r.flow.open(pictures.id); runCurrent()
            r.flow.confirm(); runCurrent()
            assertEquals(1, r.problems.size)
            assertEquals(ActionMessage.Copied, r.messages.action.value)
            r.answer = { SaveResult.Ok(true) }
            r.flow.open(pictures.id); runCurrent()
            r.flow.confirm(); runCurrent()
            assertEquals(ActionMessage.FolderStopped("Pictures"), r.messages.action.value)
        }
    }

    @Test
    fun `a folder that was gone already raises no message`() = runTest {
        val r = Rig(this)
        r.answer = { SaveResult.Ok(false) }
        r.flow.open(pictures.id); runCurrent()
        r.flow.confirm(); runCurrent()
        assertNull(r.messages.action.value)
        assertEquals(emptyList(), r.problems)
    }
}
