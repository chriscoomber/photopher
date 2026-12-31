package photopher.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlinx.coroutines.flow.MutableStateFlow
import photopher.core.ports.SaveResult
import photopher.core.tracking.AddCheck
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.NAME_BOX_TAG
import photopher.ui.shell.ADD_FOLDER_TAG
import photopher.ui.welcome.CHOOSE_FOLDER_TAG
import java.nio.file.Path
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Adding a folder from My photos and from Welcome, through the window content with fake services. */
@OptIn(ExperimentalTestApi::class)
class AddFolderUiTest {
    private val holidays: Path = Path.of("C:\\Users\\Mum\\Holidays")
    private val pictures = "C:\\Users\\Mum\\Pictures"

    /** Pictures (tracked 1, folder 10) holding Holidays (11), each with a photo. */
    private fun library() = snapshotOf(
        1,
        listOf(trackedFolder(1, pictures, "Pictures")),
        listOf(folderNode(10, pictures), folderNode(11, "$pictures\\Holidays", parent = 10)),
        listOf(photoSummary(1, 10, "a.jpg"), photoSummary(2, 11, "b.jpg")),
    )

    private fun DesktopComposeUiTest.dialogOpen(): Boolean = onAllNodes(hasTestTag(DIALOG_TAG)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.press(key: Key) = onRoot().performKeyInput { pressKey(key) }

    private fun DesktopComposeUiTest.start(rig: Rig) {
        showApp(rig, startOnWelcome = false)
        awaitUntil("the top bar") { onAllNodes(hasTestTag(ADD_FOLDER_TAG)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the top bar's add a folder shows inside a group too, and opens the picker`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = MutableStateFlow(library()))
        start(rig)
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        awaitUntil("inside Pictures") { shows("Up to My photos") }
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitUntil("the picker") { rig.picker.opens == 1 }
    }

    @Test
    fun `cancelling the picker changes nothing`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(picker = FakePicker(null))
        start(rig)
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitUntil("the picker") { rig.picker.opens == 1 }
        waitForIdle()
        assertFalse(dialogOpen())
        assertEquals(emptyList(), rig.adding.added.toList())
    }

    @Test
    fun `the empty states' buttons open the picker`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig()
        start(rig)
        onAllNodes(hasText("Add a folder").and(hasClickAction()))[1].performClick()
        awaitUntil("the picker") { rig.picker.opens == 1 }
        rig.snapshot.value = snapshotOf(2, tracked = listOf(trackedFolder(1, "C:\\Empty", "Empty")))
        awaitUntil("nothing found") { shows("Add another folder") }
        onNode(hasText("Add another folder").and(hasClickAction())).performClick()
        awaitUntil("the picker again") { rig.picker.opens == 2 }
    }

    @Test
    fun `the naming dialog opens with the folder's own name and its place, and adding gives the typed name`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(picker = FakePicker(holidays))
        start(rig)
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitDialog()
        assertTrue(shows("Name this folder"))
        onNode(hasTestTag(NAME_BOX_TAG)).assertTextEquals("Holidays")
        assertTrue(shows("C:\\", substring = true), "the place shows")
        // The name is selected, so typing replaces it.
        onNode(hasTestTag(NAME_BOX_TAG)).performTextInput("Summer")
        waitForIdle()
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the dialog to close") { !dialogOpen() }
        awaitUntil("the add") { rig.adding.added.isNotEmpty() }
        assertEquals("Summer", rig.adding.added.single().second)
    }

    @Test
    fun `nothing behind an open dialog can be clicked`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = MutableStateFlow(library()), picker = FakePicker(holidays))
        start(rig)
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitDialog()
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        waitForIdle()
        assertFalse(shows("Up to My photos"), "the tile behind the dialog opened")
        assertTrue(dialogOpen())
    }

    @Test
    fun `Enter adds and Escape cancels`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(picker = FakePicker(holidays))
        start(rig)
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitDialog()
        press(Key.Escape)
        awaitUntil("the dialog to close") { !dialogOpen() }
        assertEquals(emptyList(), rig.adding.added.toList())
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitDialog()
        press(Key.Enter)
        awaitUntil("the add") { rig.adding.added.isNotEmpty() }
        assertEquals("Holidays", rig.adding.added.single().second)
    }

    @Test
    fun `a name already used shows its reason at once, and Add folder and Enter do nothing`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(picker = FakePicker(holidays), adding = FakeAdding(namesInUse = listOf("holidays")))
        start(rig)
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitDialog()
        assertTrue(shows("You already have a folder called holidays in Photopher. Please type a different name."))
        onNode(hasTestTag(DIALOG_MAIN_TAG)).assertIsNotEnabled()
        press(Key.Enter)
        waitForIdle()
        assertTrue(dialogOpen())
        assertEquals(emptyList(), rig.adding.added.toList())
    }

    @Test
    fun `a folder already tracked shows Already in Photopher with its name, and OK adds nothing`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(picker = FakePicker(holidays)).also {
            it.adding.checks[holidays] = AddCheck.AlreadyTracked(trackedFolder(3, holidays.toString(), "Holiday snaps"))
        }
        start(rig)
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitDialog()
        assertTrue(shows("This folder is already one of the folders Photopher looks in, as Holiday snaps. There is nothing more to do."))
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the dialog to close") { !dialogOpen() }
        assertEquals(emptyList(), rig.adding.added.toList())
    }

    @Test
    fun `the top of a drive opens no dialog`() = runDesktopComposeUiTest(1024, 640) {
        val top = Path.of("E:\\")
        val rig = Rig(picker = FakePicker(top)).also { it.adding.checks[top] = AddCheck.DriveTop }
        start(rig)
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitUntil("the picker") { rig.picker.opens == 1 }
        waitForIdle()
        assertFalse(dialogOpen())
        assertEquals(emptyList(), rig.adding.added.toList())
    }

    @Test
    fun `during a lock add a folder does nothing, and Escape and Enter do nothing`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = Rig(snapshot = MutableStateFlow(library()), picker = FakePicker(holidays))
        rig.clock = virtualClock()
        showApp(rig, startOnWelcome = false)
        awaitUntil("the top bar") { onAllNodes(hasTestTag(ADD_FOLDER_TAG)).fetchSemanticsNodes().isNotEmpty() }
        rig.lock.value = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.EPOCH.plusMillis(mainClock.currentTime))
        repeat(3) { mainClock.advanceTimeByFrame() }
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        press(Key.Escape)
        press(Key.Enter)
        repeat(3) { mainClock.advanceTimeByFrame() }
        assertEquals(0, rig.picker.opens)
    }

    @Test
    fun `the folder-added lock's panel names the folder`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = Rig(snapshot = MutableStateFlow(library()))
        rig.clock = virtualClock()
        rig.lock.value = LockState.Locked(LockKind.FOLDER_ADDED, 0, 0, Instant.EPOCH.minusMillis(5_000), "Holidays")
        showApp(rig, startOnWelcome = false)
        awaitUntil("the panel") { shows("Please wait: Photopher is looking for photos in Holidays.") }
        assertTrue(shows("You can look around once this is finished."))
    }

    @Test
    fun `after the look, the found message's Show them goes to the folder's group and OK removes the message`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = MutableStateFlow(library()))
        start(rig)
        raiseFolderAdded(rig, "Pictures", 2, folder = 1)
        assertTrue(shows("Finished looking in Pictures. 2 photos found."))
        onNode(hasText("Show them").and(hasClickAction())).performClick()
        awaitUntil("Pictures' group") { shows("Up to My photos") }
        assertTrue(shows("Finished looking in Pictures. 2 photos found."), "Show them leaves the message")
        onNode(hasText("OK").and(hasClickAction())).performClick()
        awaitUntil("the message to go") { !shows("Finished looking in", substring = true) }
    }

    @Test
    fun `nothing found and already inside have OK only`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = MutableStateFlow(library()))
        start(rig)
        raiseFolderAdded(rig, "Empty folder", 0)
        assertTrue(shows("Finished looking in Empty folder. No photos or images were found in it."))
        raiseFolderAdded(rig, "Holidays", 0, alreadyInsideOf = trackedFolder(1, "C:\\Pictures", "Pictures"))
        awaitUntil("the second message") { shows("Holidays has been added. Its photos were already in Photopher, inside Pictures.") }
        assertFalse(shows("Show them"))
        assertEquals(2, onAllNodes(hasText("OK").and(hasClickAction())).fetchSemanticsNodes().size)
    }

    @Test
    fun `a full disk while adding closes the dialog and adds nothing more`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(picker = FakePicker(holidays)).also { it.adding.addAnswer = SaveResult.DiskFull }
        start(rig)
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitDialog()
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the dialog to close") { !dialogOpen() }
        assertEquals(1, rig.adding.added.size)
    }

    // ---- Welcome ----

    @Test
    fun `on Welcome a chosen folder becomes a ticked row under its name, counted by the main button`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(listOf(suggestionOf("Pictures"), suggestionOf("Desktop"))), picker = FakePicker(holidays))
        showApp(rig, startOnWelcome = true)
        addWelcomeRow()
        assertTrue(shows("Holidays"))
        assertTrue(shows("Look for photos in 1 folder"))
        onNode(hasText("Look for photos in 1 folder").and(hasClickAction())).performClick()
        awaitUntil("the choice to be saved") { rig.welcome.completed.isNotEmpty() }
        assertEquals(listOf("Holidays"), rig.welcome.completed.single().map { it.name })
    }

    @Test
    fun `on Welcome the naming dialog says Add to the list and checks the name against every row`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(listOf(suggestionOf("Holidays"))), picker = FakePicker(Path.of("D:\\Holidays")))
        showApp(rig, startOnWelcome = true)
        awaitUntil("the choose button") { onAllNodes(hasTestTag(CHOOSE_FOLDER_TAG)).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasTestTag(CHOOSE_FOLDER_TAG)).performClick()
        awaitDialog()
        assertTrue(shows("Add to the list"))
        assertTrue(shows("You already have a folder called Holidays in Photopher. Please type a different name."))
    }

    @Test
    fun `on Welcome with nothing to suggest, a chosen folder shows as a ticked row with the main button`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(tracking = FakeTracking(emptyList()), picker = FakePicker(holidays))
        showApp(rig, startOnWelcome = true)
        addWelcomeRow()
        assertTrue(shows("Holidays"))
        assertTrue(shows("Look for photos in 1 folder"))
        assertTrue(shows("Choose a different folder…"))
    }
}
