package photopher.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.album.Album
import photopher.core.tracking.AddCheck
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.NAME_BOX_TAG
import photopher.ui.photo.ADD_TO_ALBUM_TAG
import photopher.ui.shell.ADD_FOLDER_TAG
import photopher.ui.shell.DELETE_ALBUM_TAG
import photopher.ui.shell.NEW_ALBUM_TAG
import photopher.ui.shell.RENAME_ALBUM_TAG
import photopher.ui.welcome.CHOOSE_FOLDER_TAG
import java.nio.file.Path
import java.time.Instant
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The keyboard in every dialog: the focus goes round the dialog's own controls and never reaches the window behind it. */
@OptIn(ExperimentalTestApi::class)
class DialogFocusUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val holidays: Path = Path.of("C:\\Users\\Mum\\Holidays")

    private fun rig(vararg albums: Album) = Rig(
        snapshot = MutableStateFlow(
            snapshotOf(
                1, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")), listOf(folderNode(10, "C:\\Pictures")),
                (1L..3L).map { photoSummary(it, 10, "IMG_$it.JPG") },
            ).with(*albums),
        ),
        picker = FakePicker(holidays),
    )

    private fun DesktopComposeUiTest.dialogOpen() = onAllNodes(hasTestTag(DIALOG_TAG)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.press(key: Key, shift: Boolean = false) {
        onRoot().performKeyInput { if (shift) withKeyDown(Key.ShiftLeft) { pressKey(key) } else pressKey(key) }
        waitForIdle()
    }

    /** What has the focus, by its words or its tag, with "outside: " before it when it is not in the dialog. */
    private fun DesktopComposeUiTest.focusedControl(): String {
        val node = onAllNodes(isFocused()).fetchSemanticsNodes().singleOrNull() ?: return "nothing"
        val words = node.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text
        val tag = node.config.getOrNull(SemanticsProperties.TestTag)
        val name = if (tag == NAME_BOX_TAG) tag else words ?: tag ?: "a control with no words"
        return if (generateSequence(node, SemanticsNode::parent).any { it.config.getOrNull(SemanticsProperties.TestTag) == DIALOG_TAG }) name else "outside: $name"
    }

    /** From the first of [stops], which has the focus, Tab goes through them all and round again, and Shift+Tab the other way. */
    private fun DesktopComposeUiTest.assertGoesRound(vararg stops: String) {
        assertEquals(stops[0], focusedControl(), "where the focus is when the dialog opens")
        val twice = stops.toList() + stops + stops[0]
        for (shift in listOf(false, true)) {
            val met = listOf(focusedControl()) + List(twice.size - 1) { press(Key.Tab, shift); focusedControl() }
            assertEquals(if (shift) twice.reversed() else twice, met, if (shift) "Shift+Tab" else "Tab")
        }
        // The name box keeps the sideways arrows for its cursor; wherever they go, it is inside.
        for (key in listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionUp, Key.DirectionLeft)) repeat(stops.size + 1) {
            press(key)
            assertTrue(focusedControl() in stops, "$key went to ${focusedControl()}")
        }
    }

    private fun DesktopComposeUiTest.openPhotoAndList(rig: Rig) {
        showApp(rig, startOnWelcome = false)
        awaitUntil("the tile") { shows("Pictures") }
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        awaitUntil("the photos") { shows("Photos in this folder") }
        openAddToAlbum(1)
    }

    private fun DesktopComposeUiTest.openFolderDialog(rig: Rig) {
        showApp(rig, startOnWelcome = false)
        openAddFolder()
    }

    @Test
    fun `the focus goes round a long list of albums and Cancel`() = runDesktopComposeUiTest(1024, 640) {
        openPhotoAndList(rig(*(10L..39L).map { album(it, "Album $it") }.toTypedArray()))
        assertGoesRound("New album…", *(10L..39L).map { "Album $it" }.toTypedArray(), "Cancel")
    }

    @Test
    fun `the focus passes over an album that already holds the photo`() = runDesktopComposeUiTest(1024, 640) {
        openPhotoAndList(rig(album(1, "Garden"), album(2, "Holiday", 1), album(3, "Pets")))
        assertGoesRound("New album…", "Garden", "Pets", "Cancel")
    }

    @Test
    fun `with no albums the focus goes between New album and Cancel`() = runDesktopComposeUiTest(1024, 640) {
        openPhotoAndList(rig())
        assertGoesRound("New album…", "Cancel")
    }

    @Test
    fun `the focus goes round the new-album dialog, with and without its greyed-out button`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(), startOnWelcome = false)
        openNewAlbum()
        assertGoesRound(NAME_BOX_TAG, "Cancel")
        press(Key.Escape)
        openNewAlbum("Pets")
        assertGoesRound(NAME_BOX_TAG, "Cancel", "Make album")
    }

    @Test
    fun `the focus goes round the rename and delete dialogs, starting in the box and on Cancel`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(album(1, "Holiday", 1)), startOnWelcome = false)
        openAlbum(1)
        openRenameAlbum()
        assertGoesRound(NAME_BOX_TAG, "Cancel", "Rename")
        press(Key.Escape)
        onNode(hasTestTag(RENAME_ALBUM_TAG)).assertIsFocused()
        mainClock.advanceTimeBy(600)
        openDeleteAlbum()
        assertGoesRound("Cancel", "Delete album")
        press(Key.Escape)
        onNode(hasTestTag(DELETE_ALBUM_TAG)).assertIsFocused()
    }

    @Test
    fun `Enter as the delete dialog opens cancels, also held down, and deletes only on Delete album`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(album(1, "Holiday", 1))
        showApp(rig, startOnWelcome = false)
        openAlbum(1)
        openDeleteAlbum()
        holdEnter()
        assertFalse(dialogOpen())
        mainClock.advanceTimeBy(600)
        // The focus is back on the button that opens it: held down, Enter opens it and goes no further.
        holdEnter()
        assertTrue(dialogOpen())
        assertEquals("Cancel", focusedControl())
        assertEquals(emptyList(), rig.albums.calls.toList())
        mainClock.advanceTimeBy(600)
        press(Key.Tab)
        press(Key.Enter)
        awaitUntil("the deletion") { rig.albums.calls.toList() == listOf("delete 1") }
        assertFalse(dialogOpen())
    }

    @Test
    fun `the focus goes round the folder naming dialog, over My photos and over Welcome`() {
        runDesktopComposeUiTest(1024, 640) {
            openFolderDialog(rig())
            assertGoesRound(NAME_BOX_TAG, "Cancel", "Add folder")
        }
        runDesktopComposeUiTest(1024, 640) {
            showApp(rig(), startOnWelcome = true)
            awaitUntil("the choose button") { onAllNodes(hasTestTag(CHOOSE_FOLDER_TAG)).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasTestTag(CHOOSE_FOLDER_TAG)).performClick()
            awaitDialog()
            assertGoesRound(NAME_BOX_TAG, "Cancel", "Add to the list")
        }
    }

    @Test
    fun `the focus goes round the change-name dialog, starting in the box`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(), startOnWelcome = false)
        openFolders()
        openChangeName(1)
        assertGoesRound(NAME_BOX_TAG, "Cancel", "Change name")
    }

    @Test
    fun `the focus is on OK in Already in Photopher and stays there`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        rig.adding.checks[holidays] = AddCheck.AlreadyTracked(trackedFolder(3, holidays.toString(), "Holiday snaps"))
        openFolderDialog(rig)
        assertGoesRound("OK")
    }

    @Test
    fun `however far she tabs in the list of albums, Enter and Space do nothing behind it`() {
        for (key in listOf(Key.Enter, Key.Spacebar)) for (tabs in 0..9) for (shift in listOf(false, true)) runDesktopComposeUiTest(1024, 640) {
            val rig = rig()
            openPhotoAndList(rig)
            repeat(tabs) { press(Key.Tab, shift) }
            press(key)
            mainClock.advanceTimeBy(600)
            waitForIdle()
            val how = "$key after $tabs tabs${if (shift) " back" else ""}"
            assertEquals(emptyMap(), rig.marks.choices.toMap(), how)
            assertTrue(shows("IMG_1.JPG") && shows("photo 1 of 3"), "$how: another photo or place shows")
            assertEquals(emptyList(), rig.albums.calls.toList(), how)
            // On New album… it leads to the naming dialog; on Cancel it closes.
            assertEquals(tabs % 2 == 0, dialogOpen(), how)
        }
    }

    @Test
    fun `after a dialog closes the focus is on the button that opened it, and keys reach the window`() = runDesktopComposeUiTest(1024, 640) {
        openPhotoAndList(rig())
        press(Key.Escape)
        assertFalse(dialogOpen())
        onNode(hasTestTag(ADD_TO_ALBUM_TAG)).assertIsFocused()
        press(Key.DirectionRight)
        awaitUntil("the next photo") { shows("IMG_2.JPG") }
        press(Key.Escape)
        awaitUntil("the group") { shows("Photos in this folder") }
        openNewAlbum()
        press(Key.Tab)
        press(Key.Spacebar)
        assertFalse(dialogOpen())
        onNode(hasTestTag(NEW_ALBUM_TAG)).assertIsFocused()
        // Long enough that the next press is no second click of the one that closed the dialog.
        mainClock.advanceTimeBy(600)
        openAddFolder()
        press(Key.Escape)
        onNode(hasTestTag(ADD_FOLDER_TAG)).assertIsFocused()
    }

    @Test
    fun `after a lock greyed out the open dialog, Tab and the other keys go into the dialog, not behind it`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        openPhotoAndList(rig)
        mainClock.autoAdvance = false
        fun frames() = repeat(5) { mainClock.advanceTimeByFrame() }
        fun tap(key: Key) { onRoot().performKeyInput { pressKey(key) }; frames() }
        rig.lock.value = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.EPOCH)
        awaitUntil("the lock") { onAllNodes(hasTestTag(ADD_TO_ALBUM_TAG).and(isNotEnabled())).fetchSemanticsNodes().isNotEmpty() }
        for (key in listOf(Key.Tab, Key.Spacebar, Key.Enter)) tap(key)
        rig.lock.value = LockState.Idle
        awaitUntil("the lock to end") { onAllNodes(hasTestTag(ADD_TO_ALBUM_TAG).and(isNotEnabled())).fetchSemanticsNodes().isEmpty() }
        mainClock.autoAdvance = true
        assertTrue(dialogOpen())
        if (focusedControl() !in listOf("New album…", "Cancel")) press(Key.Tab)
        assertTrue(focusedControl() in listOf("New album…", "Cancel"), focusedControl())
        assertEquals(emptyMap(), rig.marks.choices.toMap())
        assertTrue(shows("photo 1 of 3"))
    }

    /** Opens each dialog that has a name box in a window of its own, with a name that can be used in it, then runs [body]. */
    private fun inEachNamingDialog(body: DesktopComposeUiTest.(rig: Rig, dialog: String, nothingDone: () -> Boolean) -> Unit) {
        runDesktopComposeUiTest(1024, 640) {
            val rig = rig()
            showApp(rig, startOnWelcome = false)
            openNewAlbum("Pets")
            body(rig, "new album") { rig.albums.calls.isEmpty() }
        }
        runDesktopComposeUiTest(1024, 640) {
            val rig = rig(album(1, "Holiday"))
            showApp(rig, startOnWelcome = false)
            openAlbum(1)
            openRenameAlbum("Pets")
            body(rig, "rename album") { rig.albums.calls.isEmpty() }
        }
        runDesktopComposeUiTest(1024, 640) {
            val rig = rig()
            openFolderDialog(rig)
            body(rig, "folder over My photos") { rig.adding.added.isEmpty() }
        }
        runDesktopComposeUiTest(1024, 640) {
            val rig = rig()
            showApp(rig, startOnWelcome = true)
            awaitUntil("the choose button") { onAllNodes(hasTestTag(CHOOSE_FOLDER_TAG)).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasTestTag(CHOOSE_FOLDER_TAG)).performClick()
            awaitDialog()
            body(rig, "folder over Welcome") { !shows("Holidays") }
        }
    }

    @Test
    fun `Enter on Cancel cancels in every naming dialog`(): Unit = inEachNamingDialog { _, dialog, nothingDone ->
        press(Key.Tab)
        assertEquals("Cancel", focusedControl())
        press(Key.Enter)
        assertFalse(dialogOpen(), dialog)
        assertTrue(nothingDone(), dialog)
    }

    @Test
    fun `Enter on the main button and Enter in the name box do what the dialog is for`() {
        for (tabs in listOf(0, 2)) inEachNamingDialog { _, dialog, nothingDone ->
            repeat(tabs) { press(Key.Tab) }
            press(Key.Enter)
            awaitUntil("$dialog after $tabs tabs") { !dialogOpen() && !nothingDone() }
        }
    }

    @Test
    fun `Enter in the name box does nothing while the main button is greyed out, and still cancels on Cancel`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openNewAlbum()
        press(Key.Enter)
        assertEquals(NAME_BOX_TAG, focusedControl())
        press(Key.Tab)
        press(Key.Enter)
        assertFalse(dialogOpen())
        assertEquals(emptyList(), rig.albums.calls.toList())
    }

    /** Holds Enter for three seconds, long enough to repeat many times, then lets it go. */
    private fun DesktopComposeUiTest.holdEnter() {
        onRoot().performKeyInput { keyDown(Key.Enter); advanceEventTime(3_000) }
        waitForIdle()
        onRoot().performKeyInput { keyUp(Key.Enter) }
        waitForIdle()
    }

    @Test
    fun `holding Enter closes a naming dialog once, from the box, Cancel or the main button, and presses nothing after it`() {
        for (tabs in 0..2) inEachNamingDialog { rig, dialog, _ ->
            repeat(tabs) { press(Key.Tab) }
            holdEnter()
            awaitUntil("$dialog after $tabs tabs") { !dialogOpen() }
            mainClock.advanceTimeBy(600)
            waitForIdle()
            assertFalse(dialogOpen(), "$dialog after $tabs tabs opened again")
            assertTrue(rig.albums.calls.size <= 1 && rig.adding.added.size <= 1, dialog)
        }
    }

    @Test
    fun `holding Enter on OK in Already in Photopher doesn't press the button that opened it`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        rig.adding.checks[holidays] = AddCheck.AlreadyTracked(trackedFolder(3, holidays.toString(), "Holiday snaps"))
        openFolderDialog(rig)
        holdEnter()
        assertFalse(dialogOpen())
        onNode(hasTestTag(ADD_FOLDER_TAG)).assertIsFocused()
    }
}
