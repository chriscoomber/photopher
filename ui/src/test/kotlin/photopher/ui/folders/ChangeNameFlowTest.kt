package photopher.ui.folders

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.place.TrackedFolderId
import photopher.core.ports.SaveResult
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.services.tracking.FolderNaming
import photopher.ui.dialogs.FolderDialog
import photopher.ui.dialogs.NamePurpose
import photopher.ui.dialogs.NameReason
import photopher.ui.snapshotOf
import photopher.ui.trackedFolder
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChangeNameFlowTest {
    private val snaps = TrackedFolderId(1)

    private class Rig(scope: TestScope) {
        val snapshot = MutableStateFlow(snapshotOf(1, listOf(trackedFolder(1, "D:\\Photos", "Holiday snaps"), trackedFolder(2, "C:\\Pictures", "Pictures"))))
        val lock = MutableStateFlow<LockState>(LockState.Idle)
        val saved = mutableListOf<Pair<Long, String>>()
        val problems = mutableListOf<String>()
        var answer: suspend () -> SaveResult<Boolean> = { SaveResult.Ok(true) }
        private val naming = FolderNaming { id, name ->
            saved += id.value to name
            answer()
        }
        val flow = ChangeNameFlow(naming, snapshot, lock, scope.backgroundScope) { problems += it }

        val dialog: FolderDialog.NameIt get() = assertNotNull(flow.dialog.value)

        fun type(text: String) = dialog.name.edit(TextFieldValue(text))
    }

    @Test
    fun `it opens with the current name selected, and the folder's place`() = runTest {
        val r = Rig(this)
        r.flow.open(snaps)
        assertEquals(TextFieldValue("Holiday snaps", TextRange(0, 13)), r.dialog.name.field)
        assertEquals("D:\\Photos", r.dialog.place)
        assertEquals(NamePurpose.CHANGE_NAME, r.dialog.purpose)
        assertNull(r.dialog.name.reason)
        assertTrue(r.dialog.mainEnabled)
    }

    @Test
    fun `the name typed is saved for that folder, and the dialog closes first`() = runTest {
        val r = Rig(this)
        r.flow.open(snaps)
        r.type(" Summer ")
        r.flow.confirm()
        assertNull(r.flow.dialog.value)
        runCurrent()
        assertEquals(listOf(1L to "Summer"), r.saved)
        assertEquals(emptyList(), r.problems)
    }

    @Test
    fun `the folder's own name is not already used, also in other capitals or with end spaces`() = runTest {
        for ((typed, stored) in listOf("Holiday snaps" to "Holiday snaps", "HOLIDAY snaps" to "HOLIDAY snaps", "  holiday snaps " to "holiday snaps")) {
            val r = Rig(this)
            r.flow.open(snaps)
            r.type(typed)
            assertNull(r.dialog.name.reason)
            r.flow.confirm(); runCurrent()
            assertEquals(listOf(1L to stored), r.saved)
        }
    }

    @Test
    fun `an empty name or another folder's can't be saved, and the dialog stays`() = runTest {
        val r = Rig(this)
        r.flow.open(snaps)
        for ((typed, reason) in listOf("  " to NameReason.Empty, " pictures" to NameReason.Taken("Pictures"))) {
            r.type(typed)
            assertEquals(reason, r.dialog.name.reason)
            r.flow.confirm(); runCurrent()
            assertNotNull(r.flow.dialog.value)
        }
        assertEquals(emptyList(), r.saved)
    }

    @Test
    fun `cancel saves nothing, and it opens with the stored name again`() = runTest {
        val r = Rig(this)
        r.flow.open(snaps)
        r.type("Summer")
        r.flow.dismiss(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertEquals(emptyList(), r.saved)
        r.flow.open(snaps)
        assertEquals("Holiday snaps", r.dialog.name.field.text)
    }

    @Test
    fun `nothing opens during a lock, over the open dialog, while a name is being saved or for a folder that is not there`() = runTest {
        val r = Rig(this)
        r.lock.value = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.EPOCH)
        r.flow.open(snaps)
        assertNull(r.flow.dialog.value)
        r.lock.value = LockState.Idle
        r.flow.open(TrackedFolderId(9))
        assertNull(r.flow.dialog.value)
        r.flow.open(snaps)
        r.flow.open(TrackedFolderId(2))
        assertEquals("Holiday snaps", r.dialog.name.field.text)
        val gate = CompletableDeferred<SaveResult<Boolean>>()
        r.answer = { gate.await() }
        r.flow.confirm(); runCurrent()
        r.flow.open(snaps)
        assertNull(r.flow.dialog.value)
        gate.complete(SaveResult.Ok(true)); runCurrent()
        r.flow.open(snaps)
        assertNotNull(r.flow.dialog.value)
    }

    @Test
    fun `a full disk or an unexpected failure is reported once, and it can be tried again`() = runTest {
        for (failing in listOf<suspend () -> SaveResult<Boolean>>({ SaveResult.DiskFull }, { error("broken") })) {
            val r = Rig(this)
            r.answer = failing
            r.flow.open(snaps)
            r.flow.confirm(); runCurrent()
            assertNull(r.flow.dialog.value)
            assertEquals(1, r.problems.size)
            r.answer = { SaveResult.Ok(true) }
            r.flow.open(snaps)
            r.flow.confirm(); runCurrent()
            assertEquals(2, r.saved.size)
            assertEquals(1, r.problems.size)
        }
    }
}
