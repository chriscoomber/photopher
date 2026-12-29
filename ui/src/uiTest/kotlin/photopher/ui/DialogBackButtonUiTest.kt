package photopher.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.tracking.AddCheck
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.FOLDERS_PAGE_TAG
import photopher.ui.kit.NAME_BOX_TAG
import photopher.ui.photo.SHOW_IN_FULL_WINDOW_TAG
import photopher.ui.shell.ADD_SELECTION_TAG
import photopher.ui.shell.STOP_SELECTING_TAG
import photopher.ui.welcome.CHOOSE_FOLDER_TAG
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The mouse's back button in every dialog: it presses the safe button, as Escape does, and nothing behind the dialog. */
@OptIn(ExperimentalTestApi::class)
class DialogBackButtonUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.UK)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val holidays = Path.of("C:\\Users\\Mum\\Holidays")

    private fun rig() = Rig(
        snapshot = MutableStateFlow(
            snapshotOf(
                1, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")), listOf(folderNode(10, "C:\\Pictures")),
                (1L..3L).map { photoSummary(it, 10, "IMG_$it.JPG") },
            ).with(album(1, "Holiday", 1)),
        ),
        picker = FakePicker(holidays),
    )

    private fun DesktopComposeUiTest.openPictures() {
        val tile = hasText("Pictures").and(hasClickAction())
        awaitUntil("the tile") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
        onNode(tile).performClick()
        awaitUntil("the photos") { shows("Photos in this folder") }
    }

    /** Presses the mouse's back button at the middle of the control with [tag], or outside the dialog when it is null. */
    private fun DesktopComposeUiTest.back(tag: String?) {
        val at = tag?.let { onNode(hasTestTag(it)).getUnclippedBoundsInRoot() }
        val x = at?.let { (it.left + it.right).value / 2 } ?: 5f
        val y = at?.let { (it.top + it.bottom).value / 2 } ?: 630f
        onAllNodes(isRoot())[0].performMouseInput { click(Offset(x, y), MouseButton(3)) }
    }

    private class Case(val name: String, val onWelcome: Boolean = false, val stillThere: DesktopComposeUiTest.() -> Boolean, val open: DesktopComposeUiTest.() -> Unit)

    private val cases = listOf(
        Case("the list of albums", stillThere = { isThere(SHOW_IN_FULL_WINDOW_TAG) }) { openPictures(); openAddToAlbum(1) },
        Case("the new album", stillThere = { shows("Photos in this folder") }) { openPictures(); openNewAlbum("Pets") },
        Case("the album's new name", stillThere = { shows("Album: Holiday") }) { openAlbum(1); openRenameAlbum("Pets") },
        Case("deleting the album", stillThere = { shows("Album: Holiday") }) { openAlbum(1); openDeleteAlbum() },
        Case("the folder's name", stillThere = { shows("Photos in this folder") }) { openPictures(); openAddFolder() },
        Case("a folder's new name", stillThere = { isThere(FOLDERS_PAGE_TAG) && shows("Pictures") }) { openFolders(); openChangeName(1, "Zoo") },
        Case("the folder's name on Welcome", onWelcome = true, stillThere = { isThere(CHOOSE_FOLDER_TAG) && !shows("Holidays") }) {
            awaitUntil("the choose button") { isThere(CHOOSE_FOLDER_TAG) }
            onNode(hasTestTag(CHOOSE_FOLDER_TAG)).performClick()
            awaitDialog()
        },
    )

    @Test
    fun `it cancels every dialog, wherever the pointer is, and goes nowhere behind it`() {
        for (case in cases) for (pointer in listOf(null, DIALOG_TAG, NAME_BOX_TAG)) runDesktopComposeUiTest(1024, 640) {
            val rig = rig()
            showApp(rig, case.onWelcome)
            case.open(this)
            if (pointer == NAME_BOX_TAG && !isThere(NAME_BOX_TAG)) return@runDesktopComposeUiTest
            back(pointer)
            waitForIdle()
            assertFalse(isThere(DIALOG_TAG), "${case.name}, over $pointer")
            assertTrue(case.stillThere(this), "${case.name}, over $pointer")
            assertEquals(emptyList(), rig.albums.calls.toList())
            assertEquals(emptyList(), rig.adding.added.toList())
            assertEquals(emptyList(), rig.naming.calls.toList())
        }
    }

    @Test
    fun `it presses OK in Already in Photopher`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        rig.adding.checks[holidays] = AddCheck.AlreadyTracked(trackedFolder(3, holidays.toString(), "Holiday snaps"))
        showApp(rig, startOnWelcome = false)
        openAddFolder()
        back(DIALOG_TAG)
        waitForIdle()
        assertFalse(isThere(DIALOG_TAG))
    }

    @Test
    fun `during a lock it leaves the dialog open`() {
        for (case in cases) runDesktopComposeUiTest(1024, 640) {
            val rig = rig()
            showApp(rig, case.onWelcome)
            case.open(this)
            mainClock.autoAdvance = false
            rig.lock.value = lockedAt(0)
            awaitUntil("the lock") { onAllNodes(hasText("Cancel").and(isNotEnabled())).fetchSemanticsNodes().isNotEmpty() }
            back(DIALOG_TAG)
            repeat(5) { mainClock.advanceTimeByFrame() }
            assertTrue(isThere(DIALOG_TAG), case.name)
        }
    }

    @Test
    fun `while selecting it closes the list of albums and the selection stays`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(), startOnWelcome = false)
        openPictures()
        selectPhotos(1, 2)
        onNode(hasTestTag(ADD_SELECTION_TAG)).performClick()
        awaitDialog()
        back(DIALOG_TAG)
        waitForIdle()
        assertFalse(isThere(DIALOG_TAG))
        assertTrue(isThere(STOP_SELECTING_TAG) && shows("2 photos selected"))
        assertTrue(shows("Photos in this folder"))
    }
}
