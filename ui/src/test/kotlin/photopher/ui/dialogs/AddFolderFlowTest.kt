package photopher.ui.dialogs

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import photopher.core.library.TrackedFolder
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.SaveResult
import photopher.core.tracking.AddCheck
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.FakeFolderAdding
import photopher.ui.FakeFolderPicker
import photopher.ui.pickedFolder
import photopher.ui.testDrive
import java.nio.file.Path
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AddFolderFlowTest {
    private val holidays: Path = Path.of("C:/Users/Mum/Holidays")

    private class Rig(val picker: FakeFolderPicker, val adding: FakeFolderAdding, val lock: MutableStateFlow<LockState>, val flow: AddFolderFlow) {
        val problems = mutableListOf<String>()
    }

    private fun TestScope.rig(picker: FakeFolderPicker = FakeFolderPicker(holidays), adding: FakeFolderAdding = FakeFolderAdding()): Rig {
        val lock = MutableStateFlow<LockState>(LockState.Idle)
        lateinit var rig: Rig
        val flow = AddFolderFlow(picker, adding, lock, backgroundScope) { rig.problems += it }
        rig = Rig(picker, adding, lock, flow)
        return rig
    }

    private fun Rig.nameDialog(): FolderDialog.NameIt = assertIs<FolderDialog.NameIt>(flow.dialog.value)

    @Test
    fun `a picked folder opens the naming dialog with its own name, its place and the names in use`() = runTest {
        val adding = FakeFolderAdding().also {
            it.checks[holidays] = AddCheck.CanAdd(pickedFolder(holidays.toString(), namesInUse = listOf("Holidays")))
        }
        val r = rig(adding = adding)
        r.flow.start(); runCurrent()
        val dialog = r.nameDialog()
        assertEquals(NamePurpose.ADD_FOLDER, dialog.purpose)
        assertEquals("Holidays", dialog.name.field.text)
        assertEquals(holidays.toString(), dialog.name.place)
        assertEquals(NameReason.Taken("Holidays"), dialog.name.reason)
    }

    @Test
    fun `cancelling the picker changes nothing`() = runTest {
        val r = rig(picker = FakeFolderPicker(null))
        r.flow.start(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertEquals(emptyList(), r.adding.checked)
    }

    @Test
    fun `adding tracks the folder under the name typed and closes the dialog`() = runTest {
        val r = rig()
        r.flow.start(); runCurrent()
        r.nameDialog().name.edit(androidx.compose.ui.text.input.TextFieldValue(" Summer "))
        r.flow.confirm(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertEquals(listOf(pickedFolder(holidays.toString()) to "Summer"), r.adding.added)
    }

    @Test
    fun `the dialog closes before the folder is added, so the lock never starts under it`() = runTest {
        val gate = CompletableDeferred<SaveResult<TrackedFolderId>>()
        val adding = FakeFolderAdding().also { it.addAnswer = { _, _ -> gate.await() } }
        val r = rig(adding = adding)
        r.flow.start(); runCurrent()
        r.flow.confirm(); runCurrent()
        assertNull(r.flow.dialog.value)
        gate.complete(SaveResult.Ok(TrackedFolderId(1)))
    }

    @Test
    fun `a name that can't be used adds nothing and keeps the dialog`() = runTest {
        val r = rig()
        r.flow.start(); runCurrent()
        r.nameDialog().name.edit(androidx.compose.ui.text.input.TextFieldValue(""))
        r.flow.confirm(); runCurrent()
        assertIs<FolderDialog.NameIt>(r.flow.dialog.value)
        assertEquals(emptyList(), r.adding.added)
    }

    @Test
    fun `cancel tracks nothing`() = runTest {
        val r = rig()
        r.flow.start(); runCurrent()
        r.flow.dismiss(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertEquals(emptyList(), r.adding.added)
    }

    @Test
    fun `a folder already tracked shows the already-in dialog, and OK closes it with nothing added`() = runTest {
        val tracked = TrackedFolder(TrackedFolderId(3), testDrive.identity, holidays.toString(), UpperCaseUtf16PathKeys.keyOf(holidays.toString()), "Holiday snaps", false)
        val adding = FakeFolderAdding().also { it.checks[holidays] = AddCheck.AlreadyTracked(tracked) }
        val r = rig(adding = adding)
        r.flow.start(); runCurrent()
        assertEquals(FolderDialog.AlreadyIn("Holiday snaps", holidays.toString()), r.flow.dialog.value)
        r.flow.confirm(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertEquals(emptyList(), r.adding.added)
    }

    @Test
    fun `the top of a drive opens no dialog and adds nothing`() = runTest {
        val adding = FakeFolderAdding().also { it.checks[holidays] = AddCheck.DriveTop }
        val r = rig(adding = adding)
        r.flow.start(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertEquals(emptyList(), r.adding.added)
    }

    @Test
    fun `nothing starts during a lock`() = runTest {
        val r = rig()
        r.lock.value = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.EPOCH)
        r.flow.start(); runCurrent()
        assertEquals(0, r.picker.opens)
    }

    @Test
    fun `a second press while the picker is open opens no second picker`() = runTest {
        val gate = CompletableDeferred<Path?>()
        val picker = FakeFolderPicker().also { it.answer = { gate.await() } }
        val r = rig(picker = picker)
        r.flow.start(); runCurrent()
        r.flow.start(); runCurrent()
        assertEquals(1, picker.opens)
        gate.complete(null); runCurrent()
        r.flow.start(); runCurrent()
        assertEquals(2, picker.opens)
    }

    @Test
    fun `a full disk adds nothing more and tells the developer`() = runTest {
        val adding = FakeFolderAdding().also { it.addAnswer = { _, _ -> SaveResult.DiskFull } }
        val r = rig(adding = adding)
        r.flow.start(); runCurrent()
        r.flow.confirm(); runCurrent()
        assertNull(r.flow.dialog.value)
        assertTrue(r.problems.single().contains("disk is full"))
    }

    @Test
    fun `an add that throws is reported once and the button works again`() = runTest {
        var calls = 0
        val adding = FakeFolderAdding().also { it.addAnswer = { _, _ -> calls++; throw IllegalStateException("broken") } }
        val r = rig(picker = FakeFolderPicker(holidays, holidays), adding = adding)
        r.flow.start(); runCurrent()
        r.flow.confirm(); runCurrent()
        assertTrue(r.problems.single().contains("broken"))
        r.flow.start(); runCurrent()
        assertIs<FolderDialog.NameIt>(r.flow.dialog.value)
    }

    @Test
    fun `the main button of the dialog works only when its name can be used`() = runTest {
        val r = rig()
        r.flow.start(); runCurrent()
        assertTrue(r.nameDialog().mainEnabled)
        r.nameDialog().name.edit(androidx.compose.ui.text.input.TextFieldValue(" "))
        assertEquals(false, r.nameDialog().mainEnabled)
    }
}
