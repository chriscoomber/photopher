package photopher.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.services.photo.CopyResult
import photopher.ui.kit.FULL_WINDOW_TAG
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.photoTileTag
import photopher.ui.photo.SHOW_IN_FULL_WINDOW_TAG
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Opening, stepping to and copying a photo whose file has gone: where she is afterwards, and what is said. */
@OptIn(ExperimentalTestApi::class)
class GoneFileUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val groupGone = "The group you were looking at is now empty, because its photos were removed or moved by another program."

    /** What is said of photo [id] when she couldn't [use] it. */
    private fun gone(use: String, id: Long) =
        "Photopher couldn't $use ${nameOf(id)}, because it has been removed or moved by another program since Photopher last looked. It is no longer shown."

    private fun nameOf(id: Long) = "IMG_%02d.JPG".format(id)

    /** Pictures with sixty photos of January 2024, 1 the newest; At sea in it with photo 100 of June 2020; and the album Best with 1 to 3. */
    private fun library(): LibrarySnapshot = snapshotOf(
        1, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")), listOf(folderNode(10, "C:\\Pictures"), folderNode(11, "C:\\Pictures\\At sea", parent = 10)),
        (1L..60).map { photoSummary(it, 10, nameOf(it), LocalDateTime.of(2024, 1, 31, 23, 0).minusMinutes(it)) } +
            photoSummary(100, 11, nameOf(100), LocalDateTime.of(2020, 6, 1, 9, 0)),
    ).with(album(1, "Best", 1, 2, 3))

    private fun DesktopComposeUiTest.start(showBy: ShowBy = ShowBy.FOLDER, vararg enter: String): Rig {
        val rig = Rig(snapshot = MutableStateFlow(library()), showBy = showBy)
        showApp(rig, startOnWelcome = false)
        for (name in enter) {
            val tile = hasText(name).and(hasClickAction())
            awaitUntil("the tile $name") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(tile)[0].performClick()
            waitForIdle()
            mainClock.advanceTimeBy(600)
        }
        return rig
    }

    /** The window itself: a tooltip is a second root for a moment. */
    private fun DesktopComposeUiTest.window() = onAllNodes(isRoot())[0]

    private fun DesktopComposeUiTest.press(key: Key) = window().performKeyInput { pressKey(key) }

    private fun DesktopComposeUiTest.scrollTo(id: Long) {
        onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(hasTestTag(photoTileTag(PhotoId(id))))
        waitForIdle()
    }

    private fun DesktopComposeUiTest.tileTop(id: Long) = onNode(hasTestTag(photoTileTag(PhotoId(id)))).getUnclippedBoundsInRoot().top

    private fun DesktopComposeUiTest.later() { mainClock.advanceTimeBy(600); waitForIdle() }

    // ---- Opening ----

    @Test
    fun `clicking its tile leaves her in the folder, month, album or list of all photos, scrolled as before, and says so`() {
        val places = listOf<Pair<ShowBy, Array<String>>>(
            ShowBy.FOLDER to arrayOf("Pictures"), ShowBy.DATE_TAKEN to arrayOf("2024", "January"), ShowBy.ALL_PHOTOS to emptyArray(),
        )
        for ((showBy, enter) in places) runDesktopComposeUiTest(1024, 640) {
            val rig = start(showBy, *enter)
            scrollTo(58)
            val top = tileTop(50)
            rig.deleteFiles(58, 57)
            clickGoneTile(58)
            waitForIdle()
            assertTrue(shows(gone("open", 58)), "$showBy")
            assertEquals(top, tileTop(50), "$showBy: the scroll position")
            assertFalse(shows(groupGone))
            assertEquals(listOf(PhotoId(58)), rig.gone.asked.toList(), "no other photo is asked about")
            assertTrue(rig.looks.isEmpty())
        }
    }

    @Test
    fun `from an album the message says it has left the album too`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openAlbum(1)
        rig.deleteFiles(2)
        clickGoneTile(2)
        assertTrue(shows("Rename album"))
        assertTrue(shows(gone("open", 2) + " It is no longer shown in your album Best either."))
    }

    @Test
    fun `the last photo of its folder leaves her at the nearest folder left, with both messages in order`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(ShowBy.FOLDER, "Pictures", "At sea")
        rig.deleteFiles(100)
        clickGoneTile(100)
        awaitUntil("the folder above") { shows("Up to My photos") }
        fun topOf(words: String) = onNode(hasText(words), useUnmergedTree = true).getUnclippedBoundsInRoot().top
        assertTrue(topOf(gone("open", 100)) < topOf(groupGone))
        later()
        repeat(2) { onAllNodes(hasText("OK").and(hasClickAction()))[0].performClick(); waitForIdle() }
        assertFalse(isThere(MESSAGE_BAR_TAG))
    }

    @Test
    fun `three opened one after another leave one message, about the last`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(ShowBy.FOLDER, "Pictures")
        rig.deleteFiles(1, 2, 3)
        for (id in 1L..3) { clickGoneTile(id); later() }
        assertTrue(shows(gone("open", 3)))
        assertFalse(shows(gone("open", 1)) || shows(gone("open", 2)))
        assertEquals(1, onAllNodes(hasText("OK").and(hasClickAction())).fetchSemanticsNodes().size)
    }

    @Test
    fun `a double-click on its tile opens nothing else, whether the second click comes before or after the view closes`() {
        for (afterwards in listOf(false, true)) runDesktopComposeUiTest(1024, 640) {
            val rig = start(ShowBy.FOLDER, "Pictures")
            rig.deleteFiles(1)
            val tile = onNode(hasTestTag(photoTileTag(PhotoId(1)))).fetchSemanticsNode().boundsInRoot.center
            if (afterwards) {
                clickGoneTile(1)
                // Photo 2 has moved into the gap.
                window().performMouseInput { click(tile) }
            } else {
                window().performMouseInput { doubleClick(tile) }
                awaitUntil("the message") { shows(gone("open", 1)) }
            }
            later()
            assertTrue(shows(gone("open", 1)))
            assertFalse(isThere(SHOW_IN_FULL_WINDOW_TAG), "afterwards $afterwards: another photo opened")
            window().performMouseInput { click(tile) }
            awaitUntil("a click of its own to open photo 2") { isThere(SHOW_IN_FULL_WINDOW_TAG) }
        }
    }

    @Test
    fun `Escape and the arrows work at once afterwards`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(ShowBy.FOLDER, "Pictures")
        rig.deleteFiles(1)
        clickGoneTile(1)
        press(Key.Escape)
        awaitUntil("the top level") { !shows("Up to My photos") }
        waitForIdle()
        later()
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        later()
        openPhotoTile(2)
        press(Key.DirectionRight)
        awaitUntil("the next photo") { shows("photo 2 of 59", substring = true) }
    }

    // ---- Stepping ----

    @Test
    fun `stepping to it with the button or the arrow goes back to the folder and says it couldn't be shown`() {
        for (byKey in listOf(false, true)) runDesktopComposeUiTest(1024, 640) {
            val rig = start(ShowBy.FOLDER, "Pictures")
            rig.deleteFiles(3)
            openPhotoTile(2)
            assertFalse(isThere(MESSAGE_BAR_TAG), "being beside it says nothing")
            assertTrue(rig.gone.asked.isEmpty())
            if (byKey) press(Key.DirectionRight) else onNode(hasText("Next").and(hasClickAction())).performClick()
            awaitUntil("the message") { shows(gone("show", 3)) }
            assertTrue(shows("Up to My photos"))
            assertFalse(isThere(photoTileTag(PhotoId(3))))
        }
    }

    @Test
    fun `stepping to it in full window mode leaves the mode and goes back to the folder`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(ShowBy.FOLDER, "Pictures")
        rig.deleteFiles(3)
        fillWindowWith(2)
        press(Key.DirectionRight)
        awaitUntil("the message") { shows(gone("show", 3)) }
        assertFalse(isThere(FULL_WINDOW_TAG) || isThere(SHOW_IN_FULL_WINDOW_TAG))
        assertTrue(shows("Up to My photos"))
        press(Key.Escape)
        awaitUntil("the top level") { !shows("Up to My photos") }
    }

    // ---- Copying ----

    @Test
    fun `copying it with the button or Ctrl+C goes back to the folder and says it couldn't be copied`() {
        for (byKey in listOf(false, true)) runDesktopComposeUiTest(1024, 640) {
            val rig = start(ShowBy.FOLDER, "Pictures")
            openPhotoTile(2)
            rig.sharing.answer = CopyResult.NotThere
            if (byKey) window().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } } else onNode(hasText("Copy picture").and(hasClickAction())).performClick()
            awaitUntil("the message") { shows(gone("copy", 2)) }
            assertTrue(shows("Up to My photos"))
            assertFalse(shows("Copied.", substring = true))
        }
    }

    @Test
    fun `when she has stepped on before the copy finds it gone she stays there`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(ShowBy.FOLDER, "Pictures")
        openPhotoTile(2)
        rig.sharing.answer = CopyResult.NotThere
        val gate = CompletableDeferred<Unit>().also { rig.sharing.gate = it }
        window().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        awaitUntil("the copy") { rig.sharing.copied.isNotEmpty() }
        press(Key.DirectionRight)
        awaitUntil("photo 3") { shows("photo 3 of 60", substring = true) }
        gate.complete(Unit)
        awaitUntil("the message") { shows(gone("copy", 2)) }
        awaitUntil("one photo fewer") { shows("photo 2 of 59", substring = true) }
    }

    // ---- Not gone ----

    @Test
    fun `when its chosen folder can't be reached it is shown as damaged and stays`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(ShowBy.FOLDER, "Pictures")
        rig.gone.folderUnreachable = true
        rig.deleteFiles(1)
        openPhotoTile(1)
        awaitUntil("the answer") { shows("This photo can't be shown.") }
        assertFalse(isThere(MESSAGE_BAR_TAG))
        assertTrue(PhotoId(1) in rig.snapshot.value.photos)
    }
}
