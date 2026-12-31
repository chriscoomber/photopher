package photopher.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.work.LockState
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.photoTileTag
import photopher.ui.kit.reviewHeadingTag
import photopher.ui.kit.reviewRowTag
import photopher.ui.shell.LEFT_OUT_TAG
import photopher.ui.shell.MY_PHOTOS_TAG
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Saying which images are photos: the buttons on Images left out and in the photo view, their words, and Undo. */
@OptIn(ExperimentalTestApi::class)
class MarkImagesUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val show = 0
    private val itsAPhoto = 1
    private val notAPhoto = 2
    private val pictures = "C:\\Pictures"
    private val downloads = "C:\\Downloads"
    private val downloadsHeading = reviewHeadingTag(20)

    /** Pictures with photos 1 to 3; Downloads with no photo, and two images left out; one more left out in Pictures. */
    private fun rig(photos: Int = 3) = Rig(
        snapshot = MutableStateFlow(
            snapshotOf(
                1, listOf(trackedFolder(1, pictures, "Pictures"), trackedFolder(2, downloads, "Downloads")),
                listOf(folderNode(10, pictures), folderNode(20, downloads)), (1L..photos).map { photoSummary(it, 10, "IMG_$it.JPG") }, leftOut = 3,
            ),
        ),
        leftOut = listOf(
            leftOutFolder(20, "Downloads", downloads, 101L to "icon.png", 102L to "logo.png"),
            leftOutFolder(10, "Pictures", pictures, 103L to "sticker.webp"),
        ),
    )

    private fun DesktopComposeUiTest.start(rig: Rig = rig()): Rig = rig.also { showApp(it, startOnWelcome = false) }

    private fun DesktopComposeUiTest.wordsIn(tag: String, words: String): Boolean =
        onAllNodes(hasText(words).and(hasAnyAncestor(hasTestTag(tag))), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.buttonsIn(tag: String): Int =
        onAllNodes(hasClickAction().and(hasAnyAncestor(hasTestTag(tag)))).fetchSemanticsNodes().size

    private fun DesktopComposeUiTest.press(words: String) {
        onNode(hasText(words).and(hasClickAction())).performClick()
        mainClock.advanceTimeBy(600)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.goToMyPhotos() {
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.openPhoto(id: Long) {
        awaitUntil("the tile") { shows("Pictures") }
        press("Pictures")
        onNode(hasTestTag(photoTileTag(PhotoId(id)))).performClick()
        awaitUntil("the photo") { shows("IMG_$id.JPG") }
    }

    private fun DesktopComposeUiTest.messageButton(words: String) =
        onNode(hasText(words).and(hasClickAction()).and(hasAnyAncestor(hasTestTag(MESSAGE_BAR_TAG))))

    private fun DesktopComposeUiTest.awaitMessage(file: String) = awaitUntil("the message about $file") { shows(takenOut(file)) }

    private fun takenOut(file: String) =
        "$file has been taken out of My photos. It is now in Images left out, and is still on your computer."

    // ---- Images left out ----

    @Test
    fun `it's a photo says so on the row, counts it at once and gives its folder a tile`() = runDesktopComposeUiTest(1024, 640) {
        start()
        awaitUntil("the tile") { shows("Pictures") }
        assertFalse(shows("Downloads"))
        openLeftOut()
        pressLeftOut(reviewRowTag(101), itsAPhoto)
        assertTrue(wordsIn(reviewRowTag(101), "Marked as a photo. It is now in My photos."))
        assertEquals(1, buttonsIn(reviewRowTag(101)), "Undo alone")
        assertTrue(shows("2 images, in 2 folders"))
        assertTrue(shows("2 images left out"))
        goToMyPhotos()
        assertTrue(shows("Downloads"))
        openLeftOut()
        assertFalse(shows("icon.png"))
    }

    @Test
    fun `not a photo asks nothing, says so on the row, and undo brings the buttons back`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openLeftOut()
        pressLeftOut(reviewRowTag(103), notAPhoto)
        assertTrue(wordsIn(reviewRowTag(103), "Marked as not a photo."))
        assertEquals(0, buttonsIn(reviewHeadingTag(10)), "nothing waits in this folder any more")
        assertTrue(shows("2 images, in 1 folder"))
        pressLeftOut(reviewRowTag(103), 0)
        assertEquals(3, buttonsIn(reviewRowTag(103)))
        assertTrue(shows("3 images, in 2 folders"))
        assertEquals(emptyMap<PhotoId, Verdict>(), rig.marks.choices.toMap())
    }

    @Test
    fun `none of these are photos marks the folder with one undo on its heading`() = runDesktopComposeUiTest(1024, 640) {
        start()
        openLeftOut()
        pressLeftOut(downloadsHeading, 0)
        assertTrue(wordsIn(downloadsHeading, "2 images marked as not photos."))
        for (row in listOf(101L, 102L)) {
            assertTrue(wordsIn(reviewRowTag(row), "Marked as not a photo."))
            assertEquals(0, buttonsIn(reviewRowTag(row)))
        }
        pressLeftOut(reviewHeadingTag(10), 0)
        assertTrue(wordsIn(reviewHeadingTag(10), "1 image marked as not a photo."))
        pressLeftOut(downloadsHeading, 0)
        assertTrue(wordsIn(downloadsHeading, "None of these are photos"))
        assertEquals(3, buttonsIn(reviewRowTag(101)))
        assertTrue(shows("2 images, in 1 folder"))
    }

    @Test
    fun `after the last mark nothing is left to check, and the rows are gone at the next visit`() = runDesktopComposeUiTest(1024, 640) {
        start()
        openLeftOut()
        pressLeftOut(downloadsHeading, 0)
        pressLeftOut(reviewRowTag(103), itsAPhoto)
        assertTrue(shows("No images left to check"))
        assertTrue(shows("No images left out"))
        assertEquals(1, buttonsIn(reviewRowTag(103)))
        goToMyPhotos()
        openLeftOut()
        assertTrue(shows("There are no images waiting to be checked.", substring = true))
        assertFalse(shows("sticker.webp"))
    }

    @Test
    fun `the keyboard goes on to undo after a mark, and back to the row's buttons after it`() = runDesktopComposeUiTest(1024, 640) {
        start()
        openLeftOut()
        // My photos, New album, Look for new photos, the entry, Folders, Settings, the folder's button, Show, It's a photo.
        repeat(9) { onRoot().performKeyInput { pressKey(Key.Tab) } }
        onRoot().performKeyInput { pressKey(Key.Enter) }
        awaitUntil("the mark") { wordsIn(reviewRowTag(101), "Marked as a photo. It is now in My photos.") }
        mainClock.advanceTimeBy(600); waitForIdle()
        leftOutButton(reviewRowTag(101), 0).assertIsFocused()
        onRoot().performKeyInput { pressKey(Key.Enter) }
        awaitUntil("the undo") { buttonsIn(reviewRowTag(101)) == 3 }
        waitForIdle()
        leftOutButton(reviewRowTag(101), show).assertIsFocused()
    }

    @Test
    fun `a double-click marks an image and doesn't undo it`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openLeftOut()
        leftOutButton(reviewRowTag(101), notAPhoto).performMouseInput { doubleClick() }
        awaitUntil("the mark") { wordsIn(reviewRowTag(101), "Marked as not a photo.") }
        mainClock.advanceTimeBy(600); waitForIdle()
        assertEquals(mapOf(PhotoId(101) to Verdict.NOT_PHOTO), rig.marks.choices.toMap())
    }

    @Test
    fun `with a full disk nothing changes on screen`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openLeftOut()
        rig.marks.full = true
        for ((tag, button) in listOf(reviewRowTag(101) to itsAPhoto, reviewRowTag(101) to notAPhoto, downloadsHeading to 0)) {
            leftOutButton(tag, button).performClick()
            mainClock.advanceTimeBy(600); waitForIdle()
        }
        assertEquals(3, buttonsIn(reviewRowTag(101)))
        assertTrue(shows("3 images, in 2 folders"))
    }

    // ---- The photo view ----

    @Test
    fun `not a photo in the photo view goes on to the next photo and says where the image went, until OK`() = runDesktopComposeUiTest(1024, 640) {
        start()
        openPhoto(2)
        press("Not a photo")
        awaitMessage("IMG_2.JPG")
        assertTrue(shows("IMG_3.JPG") && shows("photo 2 of 2"))
        assertTrue(shows("4 images left out"))
        press("Back to Pictures")
        assertTrue(shows(takenOut("IMG_2.JPG")), "the message stays in the group")
        openLeftOut()
        assertTrue(shows(takenOut("IMG_2.JPG")), "and on the other screen")
        assertTrue(shows("IMG_2.JPG"), "where the image is listed")
        press("OK")
        assertFalse(shows(takenOut("IMG_2.JPG")))
    }

    @Test
    fun `undo puts the photo back in its place and shows it again`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPhoto(2)
        press("Not a photo")
        awaitMessage("IMG_2.JPG")
        press("Undo")
        awaitUntil("the photo's return") { shows("photo 2 of 3") && shows("IMG_2.JPG") }
        assertFalse(shows(takenOut("IMG_2.JPG")))
        assertEquals(emptyMap<PhotoId, Verdict>(), rig.marks.choices.toMap())
    }

    @Test
    fun `a double-click in the photo view takes out one photo`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPhoto(1)
        onNode(hasText("Not a photo").and(hasClickAction())).performMouseInput { doubleClick() }
        awaitMessage("IMG_1.JPG")
        mainClock.advanceTimeBy(600); waitForIdle()
        assertEquals(setOf(PhotoId(1)), rig.marks.choices.keys.toSet())
        assertTrue(shows("photo 1 of 2"))
    }

    @Test
    fun `taking out the only photo goes back to My photos, which offers to check the images`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(photos = 1))
        openPhoto(1)
        press("Not a photo")
        awaitUntil("the empty state") { shows("We didn't find any photos in your folders.") }
        assertTrue(shows(takenOut("IMG_1.JPG")))
    }

    @Test
    fun `undo of the message on the left-out screen removes only that image's row, with its heading and picture`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(
            snapshot = MutableStateFlow(
                snapshotOf(
                    1, listOf(trackedFolder(1, pictures, "Pictures")), listOf(folderNode(10, pictures), folderNode(20, downloads)),
                    (1L..3).map { photoSummary(it, 10, "IMG_$it.JPG") }, leftOut = 2,
                ),
            ),
            leftOut = listOf(leftOutFolder(20, "Downloads", downloads, 101L to "icon.png", 102L to "logo.png")),
        )
        start(rig)
        openPhoto(2)
        press("Not a photo")
        awaitMessage("IMG_2.JPG")
        openLeftOut()
        pressLeftOut(reviewRowTag(101), itsAPhoto)
        assertTrue(shows(takenOut("IMG_2.JPG")), "another image's mark leaves the message")
        pressShow(2)
        messageButton("Undo").performClick()
        awaitUntil("the row to go") { !shows("IMG_2.JPG") && !shows("Pictures") }
        waitForIdle()
        assertTrue(shows("Press Show next to an image to see it here."))
        assertTrue(wordsIn(reviewRowTag(101), "Marked as a photo. It is now in My photos."))
        assertEquals(1, buttonsIn(reviewRowTag(101)))
    }

    @Test
    fun `the second click of a double-click on the message's undo marks no image under it`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPhoto(2)
        press("Not a photo")
        awaitMessage("IMG_2.JPG")
        openLeftOut()
        leftOutButton(reviewRowTag(101), notAPhoto).assertExists()
        mainClock.autoAdvance = false
        messageButton("Undo").performClick()
        awaitUntil("the message to go") { !shows(takenOut("IMG_2.JPG")) }
        val row = hasClickAction().and(hasAnyAncestor(hasTestTag(reviewRowTag(101))))
        onAllNodes(row)[notAPhoto].performClick()
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertEquals(emptyMap<PhotoId, Verdict>(), rig.marks.choices.toMap())
        mainClock.advanceTimeBy(600)
        onAllNodes(row)[notAPhoto].performClick()
        awaitUntil("the mark") { wordsIn(reviewRowTag(101), "Marked as not a photo.") }
    }

    @Test
    fun `marking the image on the left-out screen removes the message about it`() = runDesktopComposeUiTest(1024, 640) {
        start()
        openPhoto(2)
        press("Not a photo")
        awaitMessage("IMG_2.JPG")
        openLeftOut()
        pressLeftOut(reviewRowTag(2), notAPhoto)
        assertFalse(shows(takenOut("IMG_2.JPG")))
    }

    @Test
    fun `not a photo works for a damaged photo, and is greyed out during a lock`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = rig().also { it.pictures.damaged += PhotoId(2); it.clock = virtualClock() }
        start(rig)
        awaitUntil("the tile") { shows("Pictures") }
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        awaitUntil("the photo's tile") { onAllNodes(hasTestTag(photoTileTag(PhotoId(2)))).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasTestTag(photoTileTag(PhotoId(2)))).performClick()
        awaitUntil("the damaged photo") { shows("The file may be damaged.") }
        rig.lock.value = lockedAt(0)
        repeat(5) { mainClock.advanceTimeByFrame() }
        onNode(hasText("Not a photo").and(hasClickAction())).assertIsNotEnabled().performMouseInput { click(center) }
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertTrue(rig.marks.choices.isEmpty())
        rig.lock.value = LockState.Idle
        repeat(5) { mainClock.advanceTimeByFrame() }
        onNode(hasText("Not a photo").and(hasClickAction())).performClick()
        awaitMessage("IMG_2.JPG")
        onNode(hasTestTag(LEFT_OUT_TAG)).performClick()
        awaitUntil("the left-out images") { shows("Images left out") }
    }

    @Test
    fun `the message about a photo taken out stays through a lock, with undo and OK greyed out until it ends`() {
        for (button in listOf("Undo", "OK")) runDesktopComposeUiTest(1024, 640) {
            mainClock.autoAdvance = false
            val rig = rig().also { it.clock = virtualClock() }
            start(rig)
            awaitUntil("the tile") { shows("Pictures") }
            onNode(hasText("Pictures").and(hasClickAction())).performClick()
            awaitUntil("the photo's tile") { onAllNodes(hasTestTag(photoTileTag(PhotoId(2)))).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasTestTag(photoTileTag(PhotoId(2)))).performClick()
            awaitUntil("the photo") { shows("IMG_2.JPG") }
            onNode(hasText("Not a photo").and(hasClickAction())).performClick()
            awaitMessage("IMG_2.JPG")
            mainClock.advanceTimeBy(600)
            rig.lock.value = lockedAt(mainClock.currentTime)
            repeat(5) { mainClock.advanceTimeByFrame() }
            for (words in listOf("Undo", "OK")) messageButton(words).assertIsNotEnabled().performMouseInput { click(center) }
            mainClock.advanceTimeBy(600)
            assertTrue(shows(takenOut("IMG_2.JPG")))
            assertEquals(setOf(PhotoId(2)), rig.marks.choices.keys.toSet())
            rig.lock.value = LockState.Idle
            repeat(5) { mainClock.advanceTimeByFrame() }
            messageButton(button).performClick()
            awaitUntil("the message to go") { !shows(takenOut("IMG_2.JPG")) }
            assertEquals(if (button == "Undo") emptySet() else setOf(PhotoId(2)), rig.marks.choices.keys.toSet())
        }
    }
}
