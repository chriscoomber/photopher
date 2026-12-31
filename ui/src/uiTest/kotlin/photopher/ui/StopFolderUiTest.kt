package photopher.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.album.AlbumId
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.place.TrackedFolderId
import photopher.ui.albums.albumChoiceTag
import photopher.ui.dialogs.STOP_ALBUMS_TAG
import photopher.ui.dialogs.STOP_CHOICES_TAG
import photopher.ui.folders.changeNameTag
import photopher.ui.folders.folderRowTag
import photopher.ui.folders.stopUsingTag
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.FOLDERS_PAGE_TAG
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.NAME_BOX_TAG
import photopher.ui.kit.photoTileTag
import photopher.ui.shell.ADD_SELECTION_TAG
import photopher.ui.shell.LEFT_OUT_TAG
import photopher.ui.shell.MY_PHOTOS_TAG
import photopher.ui.shell.sideBarAlbumTag
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Stopping to use a folder from its row: what the dialog says, and what is there afterwards. */
@OptIn(ExperimentalTestApi::class)
class StopFolderUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.UK)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val pictures = "C:\\Pictures"

    /** *Pictures* (photos 1 to 3, and 4 in a folder *May* of it) holds *Holidays* (5 and 6), chosen too; *Backup* (7) is beside it. */
    private fun library(): LibrarySnapshot = snapshotOf(
        1,
        listOf(
            trackedFolder(1, pictures, "Pictures"), trackedFolder(2, "$pictures\\Holidays", "Holidays", reachedByOuter = true), trackedFolder(3, "D:\\Old", "Backup"),
        ),
        listOf(folderNode(10, pictures), folderNode(11, "$pictures\\Holidays", parent = 10), folderNode(12, "D:\\Old"), folderNode(13, "$pictures\\May", parent = 10)),
        (1L..3L).map { photoSummary(it, 10, "IMG_$it.JPG") } + photoSummary(4, 13, "m.jpg") +
            listOf(photoSummary(5, 11, "h.jpg"), photoSummary(6, 11, "i.jpg"), photoSummary(7, 12, "b.jpg")),
    )

    private fun rig(library: LibrarySnapshot = library()) = Rig(snapshot = MutableStateFlow(library))

    private fun stopUsing(id: Long) = stopUsingTag(TrackedFolderId(id))

    private fun row(id: Long) = folderRowTag(TrackedFolderId(id))

    private fun DesktopComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.pressButton(words: String) = onNode(hasText(words).and(hasClickAction())).performClick()

    /** The dialog's texts from top to bottom: its title, its body and its buttons. */
    private fun DesktopComposeUiTest.dialogWords(): List<String> =
        onAllNodes(hasAnyAncestor(hasTestTag(DIALOG_TAG)), useUnmergedTree = true).fetchSemanticsNodes()
            .mapNotNull { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text } }

    private fun DesktopComposeUiTest.stop(id: Long) {
        openStopUsing(id)
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the row to go") { !isThere(row(id)) && isThere(MESSAGE_BAR_TAG) }
        mainClock.advanceTimeBy(600)
        waitForIdle()
    }

    /** What the dialog about folder [id] of [library] says between its title and its buttons. */
    private fun bodyFor(id: Long, library: LibrarySnapshot, choices: Boolean = false): List<String> {
        var words = emptyList<String>()
        runDesktopComposeUiTest(1024, 900) {
            showApp(rig(library).also { it.stopping.choicesMade = choices }, startOnWelcome = false)
            openFolders()
            openStopUsing(id)
            words = dialogWords()
            assertEquals(choices && id != 2L, isThere(STOP_CHOICES_TAG))
        }
        val name = library.trackedFolders.first { it.id.value == id }.name
        assertEquals("Stop using $name?", words.first())
        assertEquals(listOf("Cancel", "Stop using this folder"), words.takeLast(2))
        return words.drop(1).dropLast(2)
    }

    private val body = "Its photos will no longer be shown in Photopher. Nothing on your computer will be moved, changed or deleted."
    private val holidaysStay = "Photos in Holidays will stay, because you've also added that folder separately."
    private val choicesGo = "Photopher will also forget which of its images you said are photos or not photos."

    // ---- What the dialog says ----

    @Test
    fun `it says only that nothing on the computer changes when nothing is lost`() {
        assertEquals(listOf(body), bodyFor(3, library()))
    }

    @Test
    fun `it says how many photos leave which albums, each photo counted once and the albums A to Z`() {
        val several = library().with(album(1, "zoo", 1, 2, 5), album(2, "Family", 2, 4), album(3, "Best", 5, 7))
        assertEquals(
            listOf(
                body,
                "3 of its photos are in your albums (Family, zoo). They will be taken out of those albums for good. If you add this folder again later, they won't go back in.",
                holidaysStay,
            ),
            bodyFor(1, several),
        )
        assertEquals(
            listOf(
                body,
                "1 of its photos is in your albums (Best). It will be taken out of those albums for good. If you add this folder again later, it won't go back in.",
                choicesGo,
            ),
            bodyFor(3, several, choices = true),
        )
    }

    @Test
    fun `it says that choices are forgotten, and which chosen folders inside stay`() {
        assertEquals(listOf(body, choicesGo, holidaysStay), bodyFor(1, library(), choices = true))
        val two = library().let { it.copy(trackedFolders = it.trackedFolders + trackedFolder(4, "$pictures\\May", "Scans", reachedByOuter = true)) }
        assertEquals(listOf(body, "Photos in Holidays and Scans will stay, because you've also added those folders separately."), bodyFor(1, two))
        val three = two.copy(trackedFolders = two.trackedFolders + trackedFolder(5, "$pictures\\New", "New", reachedByOuter = true))
        assertEquals("Photos in Holidays, New and Scans will stay, because you've also added those folders separately.", bodyFor(1, three).last())
    }

    @Test
    fun `for a folder shown inside another it says that nothing is lost`() {
        assertEquals(
            listOf(
                "Its photos will still be shown, because Holidays is inside Pictures, which Photopher also looks in.",
                "Nothing in My photos or your albums will change, and nothing on your computer will be changed.",
            ),
            bodyFor(2, library().with(album(1, "Best", 5)), choices = true),
        )
    }

    // ---- Changing nothing ----

    @Test
    fun `Cancel, Escape, the mouse's back button and Enter as it opens change nothing, and the focus goes back to the button`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openFolders()
        val before = rig.snapshot.value
        val ways = listOf<() -> Unit>(
            { pressButton("Cancel") }, { press(Key.Escape) }, { press(Key.Enter) }, { press(Key.Spacebar) },
            { onRoot().performMouseInput { click(Offset(600f, 400f), MouseButton(3)) } },
        )
        for (leave in ways) {
            openStopUsing(1)
            onNode(hasText("Cancel").and(hasClickAction())).assertIsFocused()
            leave()
            awaitUntil("the dialog to close") { !isThere(DIALOG_TAG) }
            waitForIdle()
            onNode(hasTestTag(stopUsing(1))).assertIsFocused()
            mainClock.advanceTimeBy(600)
        }
        assertEquals(emptyList(), rig.stopping.calls.toList())
        assertEquals(before, rig.snapshot.value)
        assertTrue(isThere(FOLDERS_PAGE_TAG) && !isThere(MESSAGE_BAR_TAG))
    }

    @Test
    fun `opened with the keyboard, one press of Enter only opens it`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openFolders()
        openStopUsing(1)
        press(Key.Escape)
        press(Key.Enter)
        awaitDialog()
        assertTrue(isThere(DIALOG_TAG))
        assertEquals(emptyList(), rig.stopping.calls.toList())
    }

    @Test
    fun `with a full disk everything stays, and it can be tried again`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig().also { it.stopping.full = true }
        showApp(rig, startOnWelcome = false)
        openFolders()
        openStopUsing(1)
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the attempt") { rig.stopping.calls.size == 1 }
        waitForIdle()
        assertTrue(isThere(row(1)) && !isThere(MESSAGE_BAR_TAG) && !isThere(DIALOG_TAG))
        rig.stopping.full = false
        mainClock.advanceTimeBy(600)
        stop(1)
    }

    @Test
    fun `its button does nothing during a lock`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openFolders()
        mainClock.autoAdvance = false
        rig.clock = virtualClock()
        rig.lock.value = lockedAt(mainClock.currentTime)
        awaitUntil("the lock") { onAllNodes(hasTestTag(stopUsing(1)).and(isNotEnabled())).fetchSemanticsNodes().isNotEmpty() }
        for (id in 1L..3L) onNode(hasTestTag(stopUsing(id))).assertIsNotEnabled()
    }

    @Test
    fun `while it is being worked out what is lost, a second press opens nothing more, and another dialog keeps it away`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig()
        val gate = CompletableDeferred<Unit>()
        rig.stopping.gate = gate
        showApp(rig, startOnWelcome = false)
        openFolders()
        repeat(2) { onNode(hasTestTag(stopUsing(1))).performClick(); mainClock.advanceTimeBy(600) }
        onNode(hasTestTag(changeNameTag(TrackedFolderId(1)))).performClick()
        awaitDialog()
        gate.complete(Unit)
        repeat(10) { mainClock.advanceTimeByFrame(); Thread.sleep(5) }
        assertTrue(isThere(NAME_BOX_TAG))
        press(Key.Escape)
        repeat(10) { mainClock.advanceTimeByFrame(); Thread.sleep(5) }
        assertFalse(isThere(DIALOG_TAG))
    }

    // ---- Afterwards ----

    @Test
    fun `the row, the tile, the album photos and the left-out images go, and a message says so`() = runDesktopComposeUiTest(1024, 900) {
        val rig = Rig(
            snapshot = MutableStateFlow(library().with(album(1, "Best", 1, 5), album(2, "May only", 4)).copy(leftOutCount = 2)),
            leftOut = listOf(leftOutFolder(10, "Pictures", pictures, 20L to "x.png"), leftOutFolder(12, "Backup", "D:\\Old", 21L to "y.png")),
        )
        showApp(rig, startOnWelcome = false)
        openFolders()
        stop(1)
        assertTrue(shows("You stopped using Pictures. Nothing on your computer was changed."))
        assertFalse(onAllNodes(hasText("Undo")).fetchSemanticsNodes().isNotEmpty())
        assertTrue(isThere(row(2)) && isThere(row(3)))
        assertFalse(shows("Inside Pictures", substring = true))
        assertTrue(shows("1 image left out"))
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        awaitUntil("the tiles") { shows("Holidays") && shows("Backup") }
        assertFalse(onAllNodes(hasText("Pictures").and(hasClickAction())).fetchSemanticsNodes().isNotEmpty())
        onNode(hasTestTag(sideBarAlbumTag(AlbumId(1)))).performClick()
        awaitUntil("the photo that stayed") { isThere(photoTileTag(PhotoId(5))) }
        assertFalse(isThere(photoTileTag(PhotoId(1))))
        onNode(hasTestTag(sideBarAlbumTag(AlbumId(2)))).performClick()
        awaitUntil("the empty album") { shows("This album is empty.", substring = true) }
        onNode(hasTestTag(LEFT_OUT_TAG)).performClick()
        awaitUntil("the image that stayed") { shows("y.png", substring = true) }
        assertFalse(shows("x.png", substring = true))
        pressButton("OK")
        awaitUntil("the message to go") { !isThere(MESSAGE_BAR_TAG) }
    }

    @Test
    fun `the keyboard works at once after the row has gone`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openFolders()
        // Slow enough that the focus is back on the row's button before the row goes.
        val gate = CompletableDeferred<Unit>()
        rig.stopping.stopGate = gate
        openStopUsing(1)
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        awaitUntil("the dialog to close") { !isThere(DIALOG_TAG) }
        waitForIdle()
        onNode(hasTestTag(stopUsing(1))).assertIsFocused()
        gate.complete(Unit)
        awaitUntil("the row to go") { !isThere(row(1)) }
        mainClock.advanceTimeBy(600)
        waitForIdle()
        assertEquals(1, onAllNodes(isFocused()).fetchSemanticsNodes().size, "the focus went with the row, so no key would arrive")
        press(Key.Tab)
        assertEquals(1, onAllNodes(isFocused().and(hasClickAction())).fetchSemanticsNodes().size)
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        awaitUntil("the tiles") { shows("Holidays") }
        pressButton("Holidays")
        awaitUntil("the group") { shows("Up to My photos") }
        press(Key.Escape)
        awaitUntil("the top") { !shows("Up to My photos") }
    }

    @Test
    fun `stopping the one shown inside another changes only the rows`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig(library().with(album(1, "Best", 5)))
        val before = rig.snapshot.value
        showApp(rig, startOnWelcome = false)
        openFolders()
        stop(2)
        assertTrue(shows("You stopped using Holidays. Nothing on your computer was changed."))
        val after = rig.snapshot.value
        assertEquals(listOf(before.photos, before.albums, before.folders), listOf(after.photos, after.albums, after.folders))
        assertEquals(setOf(PhotoId(5)), after.albums.getValue(AlbumId(1)).photos)
    }

    @Test
    fun `My photos comes back at the nearest group that is still there, without a message about it`() = runDesktopComposeUiTest(1024, 900) {
        showApp(rig(), startOnWelcome = false)
        awaitUntil("the tiles") { shows("Pictures") }
        pressButton("Pictures")
        awaitUntil("the group") { shows("Up to My photos") }
        pressButton("May")
        awaitUntil("the folder in it") { shows("Up to Pictures") }
        openFolders()
        stop(1)
        pressButton("OK")
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        awaitUntil("the top") { shows("Holidays") && shows("Backup") && !shows("Up to Pictures") }
        assertFalse(isThere(MESSAGE_BAR_TAG))
    }

    @Test
    fun `without any folder left, Folders and My photos say so, and Welcome stays away`() = runDesktopComposeUiTest(1024, 900) {
        showApp(rig(), startOnWelcome = false)
        openFolders()
        for (id in listOf(1L, 2L, 3L)) stop(id)
        assertTrue(shows("Photopher isn't looking in any folders yet."))
        press(Key.Tab)
        assertEquals(1, onAllNodes(isFocused().and(hasClickAction())).fetchSemanticsNodes().size)
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        awaitUntil("My photos without photos") { !isThere(FOLDERS_PAGE_TAG) }
        assertFalse(shows("Welcome to Photopher"))
    }

    // ---- Messages ----

    @Test
    fun `the message takes the place of one with Undo`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig(library().with(album(1, "Best", 1)))
        showApp(rig, startOnWelcome = false)
        awaitUntil("the tiles") { shows("Pictures") }
        pressButton("Pictures")
        selectPhotos(2, 3)
        onNode(hasTestTag(ADD_SELECTION_TAG)).performClick()
        awaitDialog()
        mainClock.advanceTimeBy(600)
        onNode(hasTestTag(albumChoiceTag(AlbumId(1)))).performClick()
        awaitUntil("the message") { shows("Undo") }
        openFolders()
        stop(1)
        assertFalse(shows("Undo"))
        assertTrue(shows("You stopped using Pictures. Nothing on your computer was changed."))
    }

    @Test
    fun `what was said of adding it, or of one inside it, goes, and what was said of another stays`() = runDesktopComposeUiTest(1024, 900) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openFolders()
        raiseFolderAdded(rig, "Pictures", photos = 4, folder = 1)
        raiseFolderAdded(rig, "Holidays", photos = 2, folder = 2, alreadyInsideOf = rig.snapshot.value.trackedFolders.first())
        raiseFolderAdded(rig, "Backup", photos = 1, folder = 3)
        awaitUntil("the messages") { shows("Finished looking in Backup. 1 photo found.") }
        stop(1)
        assertFalse(shows("Finished looking in Pictures", substring = true) || shows("Holidays has been added", substring = true))
        assertTrue(shows("Finished looking in Backup. 1 photo found."))
    }

    // ---- Double-clicks ----

    private fun DesktopComposeUiTest.doubleClickAt(x: Float, y: Float) {
        onRoot().performMouseInput { doubleClick(Offset(x, y)) }
        repeat(10) { mainClock.advanceTimeByFrame(); Thread.sleep(5) }
        waitForIdle()
    }

    @Test
    fun `a double-click on a row's button opens the dialog and presses nothing in it, wherever the row is`() {
        var overAButton = 0
        for (height in 560..900 step 40) runDesktopComposeUiTest(660, height) {
            val rig = rig()
            showApp(rig, startOnWelcome = false)
            openFolders()
            for (id in listOf(3L, 2L, 1L)) {
                val at = onNode(hasTestTag(stopUsing(id))).getUnclippedBoundsInRoot()
                if (at.bottom.value > height) continue
                val x = (at.left + at.right) / 2
                val y = (at.top + at.bottom) / 2
                doubleClickAt(x.value, y.value)
                awaitUntil("the dialog of $id at $height") { isThere(DIALOG_TAG) }
                repeat(5) { mainClock.advanceTimeByFrame(); Thread.sleep(2) }
                assertTrue(isThere(DIALOG_TAG), "the second click closed the dialog of $id at $height")
                val buttons = listOf(onNode(hasTestTag(DIALOG_MAIN_TAG)), onNode(hasText("Cancel").and(hasClickAction()))).map { it.getUnclippedBoundsInRoot() }
                if (buttons.any { x in it.left..it.right && y in it.top..it.bottom }) overAButton++
                assertEquals(emptyList(), rig.stopping.calls.toList())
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
            for (height in 560..900 step 20) runDesktopComposeUiTest(660, height) {
                val rig = rig()
                showApp(rig, startOnWelcome = false)
                openFolders()
                val behind = (1L..3L).flatMap { listOf(stopUsing(it), changeNameTag(TrackedFolderId(it))) }
                    .map { onNode(hasTestTag(it)).getUnclippedBoundsInRoot() }
                openStopUsing(3)
                val node = if (button == DIALOG_MAIN_TAG) onNode(hasTestTag(button)) else onNode(hasText(button).and(hasClickAction()))
                val at = node.getUnclippedBoundsInRoot()
                val x = (at.left + at.right).value / 2
                val y = (at.top + at.bottom).value / 2
                if (behind.any { x in it.left.value..it.right.value && y in it.top.value..it.bottom.value }) overARow++
                doubleClickAt(x, y)
                assertFalse(isThere(DIALOG_TAG), "the second click on $button opened a dialog at $height")
                assertEquals(if (button == DIALOG_MAIN_TAG) 1 else 0, rig.stopping.calls.size)
            }
            assertTrue(overARow > 0, "$button was never over a row's button, so nothing was tested")
        }
    }
}
