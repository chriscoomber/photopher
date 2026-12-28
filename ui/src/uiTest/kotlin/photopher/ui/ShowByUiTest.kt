package photopher.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.photo.Camera
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.kit.PHOTO_TILE_TAG_PREFIX
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Show by in the real window content: the three choices, what each level shows, and moving about by date and camera. */
@OptIn(ExperimentalTestApi::class)
class ShowByUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val place = "C:\\Users\\Mum\\Pictures"
    private val canon = Camera("Canon", "Canon EOS 450D")

    private fun library(version: Long = 1, extra: List<PhotoSummary> = emptyList()): LibrarySnapshot = snapshotOf(
        version,
        listOf(trackedFolder(1, place, "Pictures")),
        listOf(folderNode(10, place), folderNode(11, "$place\\Holidays", parent = 10)),
        listOf(
            photoSummary(1, 10, "a.jpg", LocalDateTime.of(2021, 5, 1, 9, 0), canon),
            photoSummary(2, 11, "b.jpg", LocalDateTime.of(2019, 12, 25, 9, 0), canon),
            photoSummary(3, 10, "c.jpg", LocalDateTime.of(2019, 12, 24, 9, 0), Camera("Apple", "iPhone 12")),
            photoSummary(4, 11, "d.jpg", LocalDateTime.of(2019, 9, 1, 9, 0), Camera("Canon", null)),
            photoSummary(5, 10, "e.jpg"),
            photoSummary(6, 11, "f.jpg"),
        ) + extra,
    )

    private fun DesktopComposeUiTest.start(showBy: ShowBy = ShowBy.FOLDER, snapshot: LibrarySnapshot = library()): Rig {
        val rig = Rig(snapshot = MutableStateFlow(snapshot), showBy = showBy)
        showApp(rig, startOnWelcome = false)
        awaitUntil("My photos") { onAllNodes(isSelectable()).fetchSemanticsNodes().size == 3 && shows("Show by:") }
        waitForIdle()
        return rig
    }

    private fun DesktopComposeUiTest.choose(text: String) {
        onNode(hasText(text).and(isSelectable())).performClick()
        awaitUntil("$text to be chosen") { onAllNodes(hasText(text).and(isSelected())).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }

    /** Opens the tile called [text] and waits until it is the level on screen (its name is the path's plain last part). */
    private fun DesktopComposeUiTest.open(text: String) {
        val tile = hasText(text).and(hasClickAction())
        awaitUntil("the tile $text") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(tile)[0].performClick()
        awaitUntil("inside $text") { onAllNodes(hasText(text).and(hasClickAction().not())).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.scrollTo(text: String) {
        onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(hasText(text))
        waitForIdle()
        assertTrue(shows(text), text)
    }

    private fun DesktopComposeUiTest.openPhoto(id: Long) {
        val tag = hasTestTag("$PHOTO_TILE_TAG_PREFIX$id")
        onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(tag)
        onNode(tag).performClick()
        awaitUntil("the photo view") { shows("Back to", substring = true) }
    }

    @Test
    fun `Folder is chosen the first time, and each choice shows its own groups`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        onNode(hasText("Folder").and(isSelectable())).assertIsSelected()
        assertTrue(shows("Pictures"))
        choose("Date taken")
        assertTrue(shows("2021") && shows("2019") && !shows("Pictures"))
        assertEquals(ShowBy.DATE_TAKEN, rig.settingsFile.content.showBy)
        choose("Camera")
        assertTrue(shows("Apple") && shows("Canon") && !shows("2021"))
        choose("Folder")
        assertTrue(shows("Pictures") && !shows("Canon"))
    }

    @Test
    fun `by date taken a year opens its months and a month its photos from every folder`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.DATE_TAKEN)
        open("2019")
        assertTrue(shows("December") && shows("September"))
        assertFalse(shows("Photos taken in", substring = true), "a year has no photos of its own")
        open("December")
        assertTrue(shows("Up to 2019"))
        scrollTo("Photos taken in December 2019")
        assertFalse(shows(place, substring = true), "a month is in no one folder, so no place is shown")
    }

    @Test
    fun `by camera a make opens its models, then the photos with no model and why`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.CAMERA)
        open("Canon")
        assertTrue(shows("Canon EOS 450D"))
        scrollTo("Model not known")
        assertTrue(shows("These photos were taken with a Canon, but the camera model isn't saved in them."))
        open("Canon EOS 450D")
        scrollTo("Photos taken with a Canon EOS 450D")
    }

    @Test
    fun `a camera whose name starts with a vowel is written with an`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.CAMERA)
        open("Apple")
        assertFalse(shows("Model not known"), "every Apple photo has its model")
        open("iPhone 12")
        scrollTo("Photos taken with an Apple iPhone 12")
    }

    @Test
    fun `photos with no date or no camera follow the tiles with the reason, and Back from one says My photos`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.DATE_TAKEN)
        scrollTo("Date not known")
        assertTrue(shows("These photos don't have the date they were taken saved in them."))
        openPhoto(5)
        assertTrue(shows("Back to My photos"))
        onRoot().performKeyInput { pressKey(Key.Escape) }
        awaitUntil("the level again") { !shows("Back to", substring = true) }
        choose("Camera")
        scrollTo("Camera not known")
        assertTrue(shows("These photos don't have the camera saved in them."))
    }

    @Test
    fun `with every date known there is no heading for photos without one`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.DATE_TAKEN, library().let { s -> s.copy(photos = s.photos.filterValues { it.takenAt != null }) })
        assertTrue(shows("2021"))
        assertFalse(shows("Date not known"))
    }

    @Test
    fun `Escape, the back button and the path go up by date as they do by folder`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.DATE_TAKEN)
        open("2019")
        open("December")
        onRoot().performKeyInput { pressKey(Key.Escape) }
        awaitUntil("2019") { shows("Up to My photos") }
        onRoot().performMouseInput { click(position = center, button = MouseButton(3)) }
        awaitUntil("the top level") { !shows("Up to", substring = true) }
        assertTrue(shows("2021"), "still by date taken")
    }

    @Test
    fun `changing from inside a group goes to the new top level`() = runDesktopComposeUiTest(1024, 640) {
        start()
        open("Pictures")
        open("Holidays")
        choose("Camera")
        assertTrue(shows("Canon") && !shows("Up to", substring = true))
    }

    @Test
    fun `when the choice can't be saved the screen stays as it was`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        rig.settingsFile.full = true
        onNode(hasText("Camera").and(isSelectable())).performClick()
        repeat(20) { mainClock.advanceTimeByFrame() }
        waitForIdle()
        onNode(hasText("Folder").and(isSelectable())).assertIsSelected()
        assertTrue(shows("Pictures") && !shows("Canon"))
        assertEquals(ShowBy.FOLDER, rig.settingsFile.content.showBy)
    }

    @Test
    fun `during a lock the choices are greyed out with the one in force still marked, and new photos fall into its groups`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(ShowBy.DATE_TAKEN)
        mainClock.autoAdvance = false
        rig.lock.value = lockedAt(mainClock.currentTime, kind = LockKind.STARTUP_CHECK)
        awaitUntil("the lock") { shows("Please wait", substring = true) }
        for (text in listOf("Folder", "Date taken", "Camera")) onNode(hasText(text).and(isSelectable())).assertIsNotEnabled()
        onNode(hasText("Date taken").and(isSelectable())).assertIsSelected()
        onNode(hasText("Camera").and(isSelectable())).performClick()
        rig.snapshot.value = library(2, extra = listOf(photoSummary(7, 10, "new.jpg", LocalDateTime.of(2023, 1, 1, 9, 0))))
        awaitUntil("the new year") { shows("2023") }
        rig.lock.value = LockState.Idle
        awaitUntil("the lock to end") { !shows("Please wait", substring = true) }
        onNode(hasText("Date taken").and(isSelectable())).assertIsSelected()
        assertEquals(ShowBy.DATE_TAKEN, rig.settingsFile.content.showBy)
    }

    @Test
    fun `Show them goes to the folder's group and leaves Folder chosen`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(ShowBy.CAMERA)
        raiseFolderAdded(rig, "Pictures", 6, folder = 1)
        onNode(hasText("Show them").and(hasClickAction())).performClick()
        awaitUntil("inside Pictures") { shows("Up to My photos") && shows("Holidays") }
        onNode(hasText("Folder").and(isSelectable())).assertIsSelected()
        assertEquals(ShowBy.FOLDER, rig.settingsFile.content.showBy)
        assertTrue(shows("Show them"), "the message stays until OK")
    }

    @Test
    fun `the arrow in the photo view stays among the photos of the month`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.DATE_TAKEN)
        open("2019")
        open("December")
        openPhoto(2)
        assertTrue(shows("Back to December"))
        assertTrue(shows("1 of 2", substring = true))
    }

    @Test
    fun `a photo from a model or a loose set of cameras steps only within that set and goes back to its level`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.CAMERA)
        openPhoto(5)
        assertTrue(shows("Back to My photos") && shows("1 of 2", substring = true), "the photos with no camera")
        onRoot().performKeyInput { pressKey(Key.Escape) }
        awaitUntil("the top level again") { !shows("Back to", substring = true) }
        open("Canon")
        openPhoto(4)
        assertTrue(shows("Back to Canon") && shows("1 of 1", substring = true), "the Canon photo with no model")
        onRoot().performKeyInput { pressKey(Key.Escape) }
        awaitUntil("Canon again") { shows("Up to My photos") }
        open("Canon EOS 450D")
        openPhoto(1)
        assertTrue(shows("Back to Canon EOS 450D") && shows("1 of 2", substring = true), "the model's photos")
    }

    @Test
    fun `Show by is on the empty states but not in the photo view`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(snapshot = snapshotOf(1))
        assertTrue(shows("No photos yet."))
        choose("Camera")
        assertTrue(shows("No photos yet."))
        rig.snapshot.value = library(2)
        awaitUntil("the photos") { shows("Canon") }
        openPhoto(5)
        assertFalse(shows("Show by:"))
    }

    @Test
    fun `a date tile has no hover text, because it is no folder`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.DATE_TAKEN)
        val before = onAllNodes(hasText("2019", substring = true), useUnmergedTree = true).fetchSemanticsNodes().size
        mainClock.autoAdvance = false
        onAllNodes(hasText("2019").and(hasClickAction()))[0].performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1_000)
        assertFalse(shows(place, substring = true))
        assertEquals(before, onAllNodes(hasText("2019", substring = true), useUnmergedTree = true).fetchSemanticsNodes().size)
    }
}
