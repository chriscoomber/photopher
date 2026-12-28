package photopher.ui.dialogs

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import photopher.core.library.TrackedFolder
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.tracking.AddCheck
import photopher.ui.FakeFolderAdding
import photopher.ui.FakeFolderPicker
import photopher.ui.pickedFolder
import photopher.ui.testDrive
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FolderPickStepTest {
    private val holidays: Path = Path.of("C:/Users/Mum/Holidays")
    private val problems = mutableListOf<String>()

    private fun step(picker: FakeFolderPicker, adding: FakeFolderAdding = FakeFolderAdding()) =
        FolderPickStep(picker, adding) { problems += it }

    @Test
    fun `cancelling the picker gives nothing and checks nothing`() = runTest {
        val adding = FakeFolderAdding()
        assertEquals(PickResult.Nothing, step(FakeFolderPicker(null), adding).pick())
        assertEquals(emptyList(), adding.checked)
    }

    @Test
    fun `a folder that can be added is given to be named`() = runTest {
        assertEquals(PickResult.Name(pickedFolder(holidays.toString())), step(FakeFolderPicker(holidays)).pick())
    }

    @Test
    fun `a folder already tracked is given with its name in Photopher`() = runTest {
        val tracked = TrackedFolder(TrackedFolderId(3), testDrive.identity, holidays.toString(), UpperCaseUtf16PathKeys.keyOf(holidays.toString()), "Holiday snaps", false)
        val adding = FakeFolderAdding().also { it.checks[holidays] = AddCheck.AlreadyTracked(tracked) }
        assertEquals(PickResult.AlreadyIn("Holiday snaps", holidays.toString()), step(FakeFolderPicker(holidays), adding).pick())
    }

    @Test
    fun `the top of a drive gives nothing, with no message`() = runTest {
        val adding = FakeFolderAdding().also { it.checks[holidays] = AddCheck.DriveTop }
        assertEquals(PickResult.Nothing, step(FakeFolderPicker(holidays), adding).pick())
        assertEquals(emptyList(), problems)
    }

    @Test
    fun `a place that can't be used gives nothing and tells the developer why`() = runTest {
        val adding = FakeFolderAdding().also { it.checks[holidays] = AddCheck.CantUse("not a folder") }
        assertEquals(PickResult.Nothing, step(FakeFolderPicker(holidays), adding).pick())
        assertTrue(problems.single().contains("not a folder"))
    }

    @Test
    fun `a check that throws gives nothing and is reported once`() = runTest {
        val adding = FakeFolderAdding().also { it.checkAnswer = { throw IllegalStateException("broken") } }
        assertEquals(PickResult.Nothing, step(FakeFolderPicker(holidays), adding).pick())
        assertTrue(problems.single().contains("broken"))
    }

    @Test
    fun `a picker that fails to link gives nothing and is reported once`() = runTest {
        val picker = FakeFolderPicker().also { it.answer = { throw UnsatisfiedLinkError("no dll") } }
        assertEquals(PickResult.Nothing, step(picker).pick())
        assertTrue(problems.single().contains("no dll"))
    }

    @Test
    fun `cancellation is not swallowed`() = runTest {
        val picker = FakeFolderPicker().also { it.answer = { throw CancellationException("gone") } }
        assertFailsWith<CancellationException> { step(picker).pick() }
    }
}
