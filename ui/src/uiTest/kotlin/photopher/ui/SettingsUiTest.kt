package photopher.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.album.AlbumId
import photopher.ui.albums.albumChoiceTag
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.SETTINGS_PAGE_TAG
import photopher.ui.settings.EXPLAIN_AGAIN_TAG
import photopher.ui.shell.ADD_SELECTION_TAG
import photopher.ui.shell.MY_PHOTOS_TAG
import photopher.ui.shell.SETTINGS_TAG
import photopher.ui.shell.STOP_SELECTING_TAG
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Settings: the way there, the explanation of full window mode, and what stays the same around it. */
@OptIn(ExperimentalTestApi::class)
class SettingsUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.UK)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val shownEachTime = "Photopher shows a short explanation each time you use full window."
    private val notShown = "You chose not to see the explanation when you use full window."
    private val done = "Done. The explanation will be shown the next time you use full window."

    private fun rig(explain: Boolean = true) = Rig(
        snapshot = MutableStateFlow(
            snapshotOf(
                1, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")), listOf(folderNode(10, "C:\\Pictures")),
                (1L..5L).map { photoSummary(it, 10, "IMG_$it.JPG") },
            ).with(album(1, "Holiday", 1)),
        ),
        explainFullWindow = explain,
    )

    private fun DesktopComposeUiTest.openPictures() {
        val tile = hasText("Pictures").and(hasClickAction())
        awaitUntil("the tile") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
        onNode(tile).performClick()
        awaitUntil("the photos") { shows("Photos in this folder") }
    }

    @Test
    fun `it says what Photopher does with full window and with the internet, and My photos comes back where it was`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(), startOnWelcome = false)
        openPictures()
        openSettings()
        for (words in listOf("Full window", shownEachTime, "About Photopher", "Photopher works entirely on your computer. It never uses the internet.")) {
            assertTrue(shows(words), words)
        }
        assertFalse(isThere(EXPLAIN_AGAIN_TAG))
        // There is nothing to go up or back to.
        onRoot().performKeyInput { pressKey(Key.Escape) }
        onRoot().performMouseInput { click(Offset(600f, 400f), MouseButton(3)) }
        waitForIdle()
        assertTrue(isThere(SETTINGS_PAGE_TAG))
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        awaitUntil("the group she was in") { shows("Photos in this folder") }
    }

    @Test
    fun `the explanation turned off in full window mode is turned on again here, also after a restart`() {
        val rig = rig(explain = false)
        runDesktopComposeUiTest(1024, 640) {
            showApp(rig, startOnWelcome = false)
            openSettings()
            assertTrue(shows(notShown))
            explainAgain()
            assertTrue(shows(done) && !shows(notShown))
            assertFalse(isThere(MESSAGE_BAR_TAG) || isThere(DIALOG_TAG))
            onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
            openPictures()
            fillWindowWith(2, explained = true)
            assertTrue(isThere(DIALOG_TAG))
            onRoot().performKeyInput { pressKey(Key.Escape); pressKey(Key.Escape) }
            waitForIdle()
            openSettings()
            assertTrue(shows(shownEachTime))
        }
        runDesktopComposeUiTest(1024, 640) {
            showApp(rig, startOnWelcome = false)
            openPictures()
            fillWindowWith(2, explained = true)
            assertTrue(isThere(DIALOG_TAG))
        }
    }

    @Test
    fun `when it can't be saved the button stays`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(explain = false).also { it.settingsFile.full = true }
        showApp(rig, startOnWelcome = false)
        openSettings()
        onNode(hasTestTag(EXPLAIN_AGAIN_TAG)).performClick()
        repeat(10) { mainClock.advanceTimeByFrame(); Thread.sleep(5) }
        assertTrue(shows(notShown))
        rig.settingsFile.full = false
        explainAgain()
        assertTrue(shows(done))
    }

    @Test
    fun `it is greyed out while selecting, and its button during a lock`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(explain = false)
        showApp(rig, startOnWelcome = false)
        openPictures()
        selectPhotos(2)
        onNode(hasTestTag(SETTINGS_TAG)).assertIsNotEnabled()
        onNode(hasTestTag(STOP_SELECTING_TAG)).performClick()
        waitForIdle()
        onNode(hasTestTag(SETTINGS_TAG)).assertIsEnabled()
        openSettings()
        mainClock.autoAdvance = false
        rig.clock = virtualClock()
        rig.lock.value = lockedAt(mainClock.currentTime)
        awaitUntil("the lock") { onAllNodes(hasTestTag(EXPLAIN_AGAIN_TAG).and(isNotEnabled())).fetchSemanticsNodes().isNotEmpty() }
        awaitUntil("the busy sign") { shows("Please wait") }
    }

    @Test
    fun `Undo pressed here takes the photos added out of the album again, and she stays in Settings`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openPictures()
        selectPhotos(1, 2, 3)
        onNode(hasTestTag(ADD_SELECTION_TAG)).performClick()
        awaitDialog()
        mainClock.advanceTimeBy(600)
        onNode(hasTestTag(albumChoiceTag(AlbumId(1)))).performClick()
        awaitUntil("the message") { isThere(MESSAGE_BAR_TAG) }
        mainClock.advanceTimeBy(600)
        openSettings()
        onNode(hasText("Undo").and(hasClickAction())).performClick()
        awaitUntil("the message to go") { !isThere(MESSAGE_BAR_TAG) }
        assertEquals("undo [2, 3] in 1", rig.albums.calls.last())
        assertTrue(isThere(SETTINGS_PAGE_TAG))
    }
}
