package photopher.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextRange
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.album.AlbumId
import photopher.core.library.LibrarySnapshot
import photopher.core.place.TrackedFolderId
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.albums.albumChoiceTag
import photopher.ui.folders.FOLDERS_ADD_TAG
import photopher.ui.folders.changeNameTag
import photopher.ui.folders.folderRowTag
import photopher.ui.folders.stopUsingTag
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.FOLDERS_PAGE_TAG
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.NAME_BOX_TAG
import photopher.ui.shell.ADD_SELECTION_TAG
import photopher.ui.shell.FOLDERS_TAG
import photopher.ui.shell.MY_PHOTOS_TAG
import photopher.ui.shell.STOP_SELECTING_TAG
import java.nio.file.Path
import java.time.Instant
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Folders screen: its rows, adding a folder from it, and changing a folder's name with all that shows the name. */
@OptIn(ExperimentalTestApi::class)
class FoldersUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.UK)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val pictures = "C:\\Users\\Mum\\Pictures"

    /**
     * *Family pictures*: three photos of its own and, with *Trips* (one photo), four; *Trips* is chosen too. *Wedding* is inside a hidden folder of
     * it, with two photos. *Backup* holds nothing. The names are not in the order of their ids.
     */
    private fun library(): LibrarySnapshot = snapshotOf(
        1,
        listOf(
            trackedFolder(1, pictures, "Family pictures"),
            trackedFolder(2, "$pictures\\Holidays", "Trips", reachedByOuter = true),
            trackedFolder(3, "$pictures\\Private\\Wedding", "Wedding"),
            trackedFolder(4, "D:\\Old", "Backup"),
        ),
        listOf(
            folderNode(10, pictures), folderNode(11, "$pictures\\Holidays", parent = 10), folderNode(12, "$pictures\\Private\\Wedding"),
        ),
        (1L..3L).map { photoSummary(it, 10, "IMG_$it.JPG") } + photoSummary(4, 11, "h.jpg") + listOf(photoSummary(5, 12, "w.jpg"), photoSummary(6, 12, "x.jpg")),
    ).with(album(1, "Holiday", 1))

    private fun rig(library: LibrarySnapshot = library()) = Rig(snapshot = MutableStateFlow(library), picker = FakePicker(Path.of("C:\\Users\\Mum\\Desktop")))

    private fun row(id: Long) = folderRowTag(TrackedFolderId(id))

    private fun changeName(id: Long) = changeNameTag(TrackedFolderId(id))

    /** The words inside the row of folder [id], from top to bottom, also of a row scrolled out of view. */
    private fun DesktopComposeUiTest.words(id: Long): List<String> =
        onAllNodes(hasAnyAncestor(hasTestTag(row(id))).and(hasAnyAncestor(hasClickAction()).or(hasClickAction()).not()), useUnmergedTree = true)
            .fetchSemanticsNodes().sortedBy { it.positionInRoot.y }
            // The place has invisible break opportunities in it.
            .mapNotNull { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }?.replace("\u200B", "") }

    /** The ids of the folders whose rows are drawn, from top to bottom. */
    private fun DesktopComposeUiTest.rowOrder(ids: LongRange = 1L..5L): List<Long> =
        ids.filter { isThere(row(it)) }.sortedBy { onNode(hasTestTag(row(it))).getUnclippedBoundsInRoot().top.value }

    private fun DesktopComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.type(name: String) {
        onNode(hasTestTag(NAME_BOX_TAG)).performTextInput(name)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.changeTo(id: Long, name: String) {
        openChangeName(id, name)
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the dialog to close") { !isThere(DIALOG_TAG) }
        awaitUntil("the new name") { words(id).firstOrNull() == name }
        mainClock.advanceTimeBy(600)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.openTile(name: String) {
        val tile = hasText(name).and(hasClickAction())
        awaitUntil("the tile $name") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
        onNode(tile).performClick()
        waitForIdle()
    }

    /** Presses twice, quickly, in the middle of the control with [tag]. */
    private fun DesktopComposeUiTest.doubleClickOn(tag: String) {
        val at = onNode(hasTestTag(tag)).getUnclippedBoundsInRoot()
        onRoot().performMouseInput { doubleClick(Offset((at.left + at.right).value / 2, (at.top + at.bottom).value / 2)) }
        repeat(10) { mainClock.advanceTimeByFrame(); Thread.sleep(5) }
        waitForIdle()
    }

    // ---- The rows ----

    @Test
    fun `every chosen folder has a row, A to Z, with its place and count, and one inside another says so`() = runDesktopComposeUiTest(1024, 900) {
        showApp(rig(), startOnWelcome = false)
        awaitUntil("the tiles") { shows("4 photos") && shows("2 photos") }
        openFolders()
        assertEquals(listOf(4L, 1L, 2L, 3L), rowOrder())
        assertEquals(listOf("Backup", "D:\\Old", "0 photos"), words(4))
        assertEquals(listOf("Family pictures", pictures, "4 photos"), words(1))
        assertEquals(
            listOf("Trips", "$pictures\\Holidays", "1 photo", "Inside Family pictures, so its photos are already shown there."), words(2),
        )
        assertEquals(listOf("Wedding", "$pictures\\Private\\Wedding", "2 photos"), words(3))
        assertTrue(
            shows(
                "Photopher looks for photos in these folders, and in all the folders inside them, except hidden folders and the computer's own " +
                    "system folders. It never moves, changes or deletes anything in them.",
            ),
        )
        assertTrue(
            shows(
                "Photopher checks these folders each time it starts. If you add, change or delete photos while Photopher is open, " +
                    "press Look for new photos.",
            ),
        )
    }

    @Test
    fun `there is nothing to go up or back to, and My photos comes back where it was`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(), startOnWelcome = false)
        openTile("Family pictures")
        openFolders()
        press(Key.Escape)
        onRoot().performMouseInput { click(Offset(600f, 400f), MouseButton(3)) }
        waitForIdle()
        assertTrue(isThere(FOLDERS_PAGE_TAG))
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        awaitUntil("the group she was in") { shows("Photos in this folder") }
    }

    // ---- Adding a folder ----

    @Test
    fun `adding from here shows the new row during its look, with its count going up, and Show them goes to its photos`() {
        for (first in listOf(snapshotOf(1), library())) addAndShow(first)
    }

    private fun addAndShow(first: LibrarySnapshot) = runDesktopComposeUiTest(1024, 900) {
        val rig = rig(first)
        showApp(rig, startOnWelcome = false)
        openFolders()
        assertEquals(first.trackedFolders.isEmpty(), shows("Photopher isn't looking in any folders yet."))
        onNode(hasTestTag(FOLDERS_ADD_TAG)).performClick()
        awaitDialog()
        mainClock.advanceTimeBy(600)
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the add") { rig.adding.added.size == 1 }
        mainClock.autoAdvance = false
        rig.clock = virtualClock()
        rig.lock.value = LockState.Locked(LockKind.FOLDER_ADDED, 1, 9, Instant.ofEpochMilli(mainClock.currentTime - 5_000), "Desktop")
        fun during(photos: Int) = first.copy(
            version = 1L + photos,
            trackedFolders = first.trackedFolders + trackedFolder(5, "C:\\Users\\Mum\\Desktop", "Desktop"),
            folders = first.folders + (folderNode(20, "C:\\Users\\Mum\\Desktop").let { it.id to it }),
            photos = first.photos + (1L..photos).map { photoSummary(100 + it, 20, "d$it.jpg") }.associateBy { it.id },
        )
        for ((photos, words) in listOf(1 to "1 photo", 3 to "3 photos")) {
            rig.snapshot.value = during(photos)
            awaitUntil("the row with $words") { isThere(row(5)) && words(5).last() == words }
            assertTrue(shows("Please wait: Photopher is looking for photos in Desktop."))
            onNode(hasTestTag(changeName(5))).assertIsNotEnabled()
            onNode(hasTestTag(FOLDERS_ADD_TAG)).assertIsNotEnabled()
        }
        rig.lock.value = LockState.Idle
        mainClock.autoAdvance = true
        raiseFolderAdded(rig, "Desktop", photos = 3, folder = 5)
        assertTrue(isThere(FOLDERS_PAGE_TAG))
        onNode(hasText("Show them").and(hasClickAction())).performClick()
        awaitUntil("the folder's photos") { shows("Photos in this folder") && !isThere(FOLDERS_PAGE_TAG) }
    }

    @Test
    fun `nothing here can be used during a lock`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openFolders()
        val button = onNode(hasTestTag(changeName(1))).getUnclippedBoundsInRoot()
        mainClock.autoAdvance = false
        rig.clock = virtualClock()
        rig.lock.value = lockedAt(mainClock.currentTime)
        awaitUntil("the lock") { onAllNodes(hasTestTag(FOLDERS_ADD_TAG).and(isNotEnabled())).fetchSemanticsNodes().isNotEmpty() }
        for (id in 1L..4L) onNode(hasTestTag(changeName(id))).assertIsNotEnabled()
        onRoot().performMouseInput { click(Offset(button.left.value + 10, button.top.value + 10)) }
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertFalse(isThere(DIALOG_TAG))
        awaitUntil("the busy sign") { shows("Please wait") }
    }

    // ---- The dialog ----

    @Test
    fun `the dialog has the current name selected and the place under it, and saving changes the row`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openFolders()
        openChangeName(1)
        for (words in listOf("What would you like to call this folder in Photopher?", "This changes only the name Photopher shows. The folder on your computer keeps its own name.")) {
            assertTrue(shows(words), words)
        }
        val box = onNode(hasTestTag(NAME_BOX_TAG)).assertIsFocused().fetchSemanticsNode().config
        assertEquals("Family pictures", box.getOrNull(SemanticsProperties.EditableText)?.text)
        assertEquals(TextRange(0, 15), box.getOrNull(SemanticsProperties.TextSelectionRange))
        val places = onAllNodes(hasAnyAncestor(hasTestTag(DIALOG_TAG)), useUnmergedTree = true).fetchSemanticsNodes()
            .mapNotNull { node -> node.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text?.replace("\u200B", "") }
        assertTrue(pictures in places, "$places")
        type("Zoo")
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the row's new place") { rowOrder() == listOf(4L, 2L, 3L, 1L) }
        assertEquals("Zoo", words(1).first())
        assertEquals("Inside Zoo, so its photos are already shown there.", words(2).last())
        assertEquals(listOf(1L to "Zoo"), rig.naming.calls.toList())
        // It worked: that is seen here, so there is no message, and it holds nothing up.
        assertFalse(isThere(MESSAGE_BAR_TAG) || isThere(DIALOG_TAG))
        assertEquals(LockState.Idle, rig.lock.value)
        onNode(hasTestTag(changeName(1))).assertIsFocused()
    }

    @Test
    fun `an empty name, another folder's name and one of forty letters each give their reason`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openFolders()
        openChangeName(1)
        onNode(hasTestTag(NAME_BOX_TAG)).performTextClearance()
        waitForIdle()
        assertTrue(shows("Type a name for this folder to carry on."))
        onNode(hasTestTag(DIALOG_MAIN_TAG)).assertIsNotEnabled()
        type(" wedding ")
        assertTrue(shows("You already have a folder called Wedding in Photopher. Please type a different name."))
        onNode(hasTestTag(DIALOG_MAIN_TAG)).assertIsNotEnabled()
        press(Key.Enter)
        assertEquals(emptyList(), rig.naming.calls.toList())
        onNode(hasTestTag(NAME_BOX_TAG)).performTextClearance()
        type("a".repeat(45))
        assertTrue(shows("A name can't be longer than 40 letters."))
        onNode(hasTestTag(DIALOG_MAIN_TAG)).assertIsEnabled()
        press(Key.Enter)
        awaitUntil("the save") { rig.naming.calls.toList() == listOf(1L to "a".repeat(40)) }
        assertFalse(isThere(DIALOG_TAG))
    }

    @Test
    fun `the name unchanged, or changed only in capitals or end spaces, saves and closes`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openFolders()
        for ((typed, stored) in listOf(null to "Family pictures", "FAMILY pictures" to "FAMILY pictures", " family pictures " to "family pictures")) {
            openChangeName(1, typed)
            onNode(hasTestTag(DIALOG_MAIN_TAG)).assertIsEnabled().performClick()
            awaitUntil("the name $stored") { !isThere(DIALOG_TAG) && words(1).first() == stored }
            assertEquals(1L to stored, rig.naming.calls.last())
            mainClock.advanceTimeBy(600)
        }
        assertEquals(3, rig.naming.calls.size)
    }

    @Test
    fun `Cancel and Escape change nothing`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openFolders()
        for (cancel in listOf<() -> Unit>({ onNode(hasText("Cancel").and(hasClickAction())).performClick() }, { press(Key.Escape) })) {
            openChangeName(1, "Zoo")
            cancel()
            awaitUntil("the dialog to close") { !isThere(DIALOG_TAG) }
            onNode(hasTestTag(changeName(1))).assertIsFocused()
            mainClock.advanceTimeBy(600)
        }
        assertEquals(emptyList(), rig.naming.calls.toList())
        assertEquals("Family pictures", words(1).first())
    }

    @Test
    fun `with a full disk the name stays as it was`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig().also { it.naming.full = true }
        showApp(rig, startOnWelcome = false)
        openFolders()
        openChangeName(1, "Zoo")
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the attempt") { rig.naming.calls.size == 1 }
        waitForIdle()
        assertFalse(isThere(DIALOG_TAG))
        assertEquals("Family pictures", words(1).first())
        // And it can be tried again.
        rig.naming.full = false
        mainClock.advanceTimeBy(600)
        changeTo(1, "Zoo")
    }

    // ---- Double-clicks ----

    @Test
    fun `a double-click on a row's Change name opens the dialog and presses nothing in it, wherever the row is`() {
        // Many heights of the row's button against the dialog: some put a button of the dialog under the pointer.
        var overAButton = 0
        for (height in 560..900 step 40) runDesktopComposeUiTest(1024, height) {
            val rig = rig()
            showApp(rig, startOnWelcome = false)
            openFolders()
            for (id in listOf(4L, 1L)) {
                if (onNode(hasTestTag(changeName(id))).getUnclippedBoundsInRoot().bottom.value > height) continue
                val row = onNode(hasTestTag(changeName(id))).getUnclippedBoundsInRoot()
                val x = (row.left + row.right) / 2
                val y = (row.top + row.bottom) / 2
                doubleClickOn(changeName(id))
                assertTrue(isThere(DIALOG_TAG), "the second click closed the dialog of $id at $height")
                val buttons = listOf(onNode(hasTestTag(DIALOG_MAIN_TAG)), onNode(hasText("Cancel").and(hasClickAction()))).map { it.getUnclippedBoundsInRoot() }
                if (buttons.any { x in it.left..it.right && y in it.top..it.bottom }) overAButton++
                assertEquals(emptyList(), rig.naming.calls.toList())
                press(Key.Escape)
                mainClock.advanceTimeBy(600)
            }
        }
        assertTrue(overAButton > 0, "no second click was over a button of the dialog, so nothing was tested")
    }

    @Test
    fun `a double-click on a button of the dialog presses nothing behind it`() {
        for (button in listOf(DIALOG_MAIN_TAG, "Cancel")) {
            var overARow = 0
            for (height in 560..900 step 40) runDesktopComposeUiTest(1024, height) {
                val rig = rig()
                showApp(rig, startOnWelcome = false)
                openFolders()
                val behind = (1L..4L).flatMap { listOf(changeName(it), stopUsingTag(TrackedFolderId(it))) }.map { onNode(hasTestTag(it)).getUnclippedBoundsInRoot() }
                openChangeName(4)
                val node = if (button == DIALOG_MAIN_TAG) onNode(hasTestTag(button)) else onNode(hasText(button).and(hasClickAction()))
                val at = node.getUnclippedBoundsInRoot()
                val x = (at.left + at.right).value / 2
                val y = (at.top + at.bottom).value / 2
                if (behind.any { x in it.left.value..it.right.value && y in it.top.value..it.bottom.value }) overARow++
                onRoot().performMouseInput { doubleClick(Offset(x, y)) }
                repeat(10) { mainClock.advanceTimeByFrame(); Thread.sleep(2) }
                waitForIdle()
                assertFalse(isThere(DIALOG_TAG), "the second click on $button opened a dialog at $height")
                assertEquals(if (button == DIALOG_MAIN_TAG) 1 else 0, rig.naming.calls.size)
            }
            // Cancel is always left of the rows' buttons; for it this shows only that nothing opens again.
            if (button == DIALOG_MAIN_TAG) assertTrue(overARow > 0, "it was never over a row's button, so nothing was tested")
        }
    }

    // ---- What shows the name ----

    @Test
    fun `the tile, the path, Up and Back use the new name, and the photo's details the folder's own`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(), startOnWelcome = false)
        openFolders()
        changeTo(1, "Zoo")
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        fun left(name: String) = onNode(hasText(name).and(hasClickAction())).getUnclippedBoundsInRoot().left.value
        awaitUntil("the tiles") { onAllNodes(hasText("Zoo").and(hasClickAction())).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(left("Zoo") > left("Wedding"), "the tile is not in its new place")
        assertFalse(shows("Family pictures"))
        openTile("Zoo")
        awaitUntil("the group") { shows("Zoo") && shows("Photos in this folder") }
        openTile("Holidays")
        awaitUntil("the way up") { shows("Up to Zoo") }
        onNode(hasText("Up to Zoo").and(hasClickAction())).performClick()
        awaitUntil("the group again") { shows("Up to My photos") }
        openPhotoTile(1)
        assertTrue(shows("Back to Zoo"))
        assertTrue(shows("Pictures"), "the details don't have the folder's own name")
    }

    @Test
    fun `a combined chain's first part and its path use the new name`() = runDesktopComposeUiTest(1024, 640) {
        val phone = "D:\\Phone"
        showApp(
            rig(
                snapshotOf(
                    1, listOf(trackedFolder(1, phone, "Old phone")), listOf(folderNode(10, phone), folderNode(11, "$phone\\DCIM", parent = 10)),
                    listOf(photoSummary(1, 11, "a.jpg")),
                ),
            ),
            startOnWelcome = false,
        )
        openFolders()
        changeTo(1, "Mum's phone")
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        openTile("Mum's phone › DCIM")
        awaitUntil("the path") { shows("Mum's phone › DCIM") && shows("Photos in this folder") }
    }

    @Test
    fun `a new name for a folder inside another changes nothing in My photos`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(), startOnWelcome = false)
        openFolders()
        changeTo(2, "Summer")
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        openTile("Family pictures")
        awaitUntil("its folders") { shows("Holidays") }
        assertFalse(shows("Summer") || shows("Trips"))
    }

    // ---- Selecting ----

    @Test
    fun `it can't be opened while selecting`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(), startOnWelcome = false)
        openTile("Family pictures")
        selectPhotos(2)
        onNode(hasTestTag(FOLDERS_TAG)).assertIsNotEnabled()
        onNode(hasTestTag(STOP_SELECTING_TAG)).performClick()
        waitForIdle()
        onNode(hasTestTag(FOLDERS_TAG)).assertIsEnabled()
    }

    @Test
    fun `Undo pressed here takes the photos added out of the album again, and she stays in Folders`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openTile("Family pictures")
        selectPhotos(1, 2, 3)
        onNode(hasTestTag(ADD_SELECTION_TAG)).performClick()
        awaitDialog()
        mainClock.advanceTimeBy(600)
        onNode(hasTestTag(albumChoiceTag(AlbumId(1)))).performClick()
        awaitUntil("the message") { isThere(MESSAGE_BAR_TAG) }
        mainClock.advanceTimeBy(600)
        openFolders()
        onNode(hasText("Undo").and(hasClickAction())).performClick()
        awaitUntil("the message to go") { !isThere(MESSAGE_BAR_TAG) }
        assertEquals("undo [2, 3] in 1", rig.albums.calls.last())
        assertTrue(isThere(FOLDERS_PAGE_TAG))
    }
}
