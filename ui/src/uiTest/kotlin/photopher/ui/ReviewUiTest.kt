package photopher.ui

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.height
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import photopher.core.appearance.Appearance
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.work.LockState
import photopher.services.review.LeftOutFolder
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.REVIEW_PICTURE_TAG
import photopher.ui.kit.WARNING_ICON_TAG
import photopher.ui.kit.reviewHeadingTag
import photopher.ui.kit.reviewRowTag
import photopher.ui.shell.LEFT_OUT_TAG
import photopher.ui.shell.MY_PHOTOS_TAG
import photopher.ui.theme.highContrastColors
import photopher.ui.theme.normalColors
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The mouse's back button (button 3). */
private val BackButton = MouseButton(3)

/** The window's narrowest width that shows the picture beside the list, in normal and in larger text. */
private const val WIDE = 1260
private const val WIDE_LARGER = 1458

/** Images left out: the side bar's way in, the list, showing an image in both layouts, and the ways there and back. */
@OptIn(ExperimentalTestApi::class)
class ReviewUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val pictures = "C:\\Users\\Mum\\Pictures"

    /** Pictures with [photos] photos of its own, and [leftOut] images left out. */
    private fun library(leftOut: Int, photos: Int = 1, version: Long = 1): LibrarySnapshot = snapshotOf(
        version, listOf(trackedFolder(1, pictures, "Pictures")), listOf(folderNode(10, pictures)),
        (1..photos).map { photoSummary(it.toLong(), 10, "p$it.jpg") }, leftOut,
    )

    private val twoFolders = listOf(
        leftOutFolder(20, "Downloads", "C:\\Users\\Mum\\Downloads", 101L to "icon.png", 102L to "logo.png"),
        leftOutFolder(21, "Pictures › WhatsApp › Sent", "$pictures\\WhatsApp\\Sent", 103L to "sticker.webp"),
    )

    private fun rig(leftOut: List<LeftOutFolder> = twoFolders, photos: Int = 1) =
        Rig(snapshot = MutableStateFlow(library(leftOut.sumOf { it.images.size }, photos)), leftOut = leftOut)

    private fun manyImages(count: Int) =
        listOf(leftOutFolder(20, "Downloads", "C:\\Downloads", *(1..count).map { it.toLong() to "icon-$it.png" }.toTypedArray()))

    private fun DesktopComposeUiTest.countOf(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun DesktopComposeUiTest.rowBounds(id: Long): DpRect = onNode(hasTestTag(reviewRowTag(id))).getUnclippedBoundsInRoot()

    private fun DesktopComposeUiTest.pictureBounds(): DpRect =
        onNode(hasTestTag(REVIEW_PICTURE_TAG), useUnmergedTree = true).getUnclippedBoundsInRoot()


    // ---- The way in ----

    @Test
    fun `the side bar says how many images were left out, with the triangle only when there are any`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(emptyList())
        showApp(rig, startOnWelcome = false)
        for ((count, words) in listOf(0 to "No images left out", 1 to "1 image left out", 1250 to "1,250 images left out")) {
            rig.snapshot.value = library(count, version = count + 2L)
            waitForIdle()
            assertTrue(shows(words), words)
            assertEquals(if (count == 0) 0 else 1, countOf(WARNING_ICON_TAG), words)
        }
    }

    @Test
    fun `during a lock the way in is greyed out and does nothing, and its count follows the images found`() = runDesktopComposeUiTest(1024, 640) {
        mainClock.autoAdvance = false
        val rig = rig(emptyList()).also { it.lock.value = lockedAt(0) }
        rig.clock = virtualClock()
        showApp(rig, startOnWelcome = false)
        for (count in 1..3) {
            rig.snapshot.value = library(count, version = count + 1L)
            awaitUntil("the count $count") { shows(if (count == 1) "1 image left out" else "$count images left out") }
        }
        onNode(hasTestTag(LEFT_OUT_TAG)).assertIsNotEnabled()
        onNode(hasTestTag(LEFT_OUT_TAG)).performMouseInput { click() }
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertFalse(shows("Images left out"))
        rig.lock.value = LockState.Idle
        repeat(5) { mainClock.advanceTimeByFrame() }
        onNode(hasTestTag(LEFT_OUT_TAG)).performClick()
        awaitUntil("the left-out images") { shows("Images left out") }
    }

    // ---- The list ----

    @Test
    fun `the screen explains itself and lists the images by folder in the order given, opening none`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openLeftOut()
        assertTrue(shows("Images left out"))
        assertTrue(
            shows(
                "Photopher left these images out of My photos because they don't look like photos, " +
                    "for example icons, pictures saved from websites, or screenshots. If one of them is a photo, press It's a photo and it " +
                    "will be shown with your photos. If not, press Not a photo and Photopher won't list it here again.",
            ),
        )
        assertTrue(shows("3 images, in 2 folders"))
        assertTrue(shows("Press Show next to an image to see it here."))
        val inOrder = listOf("Downloads", "icon.png", "logo.png", "Pictures › WhatsApp › Sent", "sticker.webp")
        val tops = inOrder.map { onNode(hasText(it), useUnmergedTree = true).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
        assertEquals(emptyList<PhotoId>(), rig.review.shown.toList())
        assertEquals(0, countOf(REVIEW_PICTURE_TAG))
    }

    @Test
    fun `one image in one folder is in the singular`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(listOf(leftOutFolder(20, "Downloads", "C:\\Downloads", 101L to "icon.png"))), startOnWelcome = false)
        openLeftOut()
        assertTrue(shows("1 image, in 1 folder"))
    }

    @Test
    fun `with nothing left out it says so`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(emptyList()), startOnWelcome = false)
        openLeftOut()
        assertTrue(
            shows(
                "There are no images waiting to be checked. When Photopher leaves out an image because it doesn't look like a photo, " +
                    "you'll find it here.",
            ),
        )
        assertFalse(shows("Photopher left these images out", substring = true))
    }

    @Test
    fun `a long list makes only the rows in view`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(manyImages(5000)), startOnWelcome = false)
        openLeftOut()
        assertTrue(shows("5,000 images, in 1 folder"))
        val made = onAllNodes(hasText("Show").and(hasClickAction())).fetchSemanticsNodes().size
        assertTrue(made in 1..30, "$made rows were made")
    }

    // ---- Showing an image ----

    @Test
    fun `show puts the image under its row in a narrow window, and another show moves it`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(manyImages(40))
        showApp(rig, startOnWelcome = false)
        openLeftOut()
        for (id in listOf(5L, 30L, 12L)) {
            pressShow(id)
            val row = rowBounds(id)
            val picture = pictureBounds()
            assertEquals(16f, row.top.value, 1f, "the row is brought to the top")
            assertTrue(row.bottom.value <= 640f - 15f, "the row and its picture fit in view: $row")
            assertTrue(picture.top > row.top && picture.bottom < row.bottom, "the picture is in the row's part of the list")
            assertTrue(picture.height.value > 300f, "the picture is as tall as fits: $picture")
            assertEquals(1, countOf(REVIEW_PICTURE_TAG))
        }
        assertEquals(listOf(5L, 30L, 12L), rig.review.shown.map { it.value })
        assertFalse(shows("Press Show next to an image to see it here."))
    }

    @Test
    fun `the image itself is drawn, and Loading is shown until then`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        val gate = CompletableDeferred<Unit>().also { rig.pictures.gates[PhotoId(101)] = it }
        showApp(rig, startOnWelcome = false)
        openLeftOut()
        pressShow(101)
        assertTrue(shows("Loading…"))
        gate.complete(Unit)
        awaitUntil("the picture") { !shows("Loading…") }
        waitForIdle()
        val pixels = onNode(hasTestTag(REVIEW_PICTURE_TAG), useUnmergedTree = true).captureToImage().toPixelMap()
        val grey = (101 * 40 % 200 + 30) / 255f
        assertEquals(grey, pixels[pixels.width / 2, pixels.height / 2].red, 0.02f)
    }

    @Test
    fun `a damaged image says it can't be shown and its row stays`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig().also { it.pictures.damaged += PhotoId(101) }
        showApp(rig, startOnWelcome = false)
        openLeftOut()
        pressShow(101)
        assertTrue(shows("This image can't be shown."))
        assertTrue(shows("The file may be damaged."))
        assertEquals(1, countOf(reviewRowTag(101)))
    }

    // ---- An image whose file has gone ----

    private fun gone(name: String) = "$name has been removed or moved by another program since Photopher last looked, so it is no longer listed."

    @Test
    fun `an image whose file has gone leaves the list, and in its place it says so until another is shown`() {
        for (width in listOf(1024, 1400)) runDesktopComposeUiTest(width, 640) {
            val rig = rig(manyImages(40))
            showApp(rig, startOnWelcome = false)
            openLeftOut()
            findGone(rig, 30)
            awaitUntil("the words") { shows(gone("icon-30.png")) }
            waitForIdle()
            assertEquals(0, countOf(reviewRowTag(30)))
            assertTrue(shows("39 images left out"), "the side bar's count")
            onNode(hasText(gone("icon-30.png")), useUnmergedTree = true).getUnclippedBoundsInRoot().let { assertTrue(it.top.value >= 0 && it.bottom.value <= 640, "$width: out of view: $it") }
            assertFalse(isThere(MESSAGE_BAR_TAG), "no message bar here")
            assertFalse(shows("Press Show next to an image to see it here."))
            mainClock.advanceTimeBy(600)
            pressShow(31)
            awaitUntil("the next image") { !shows(gone("icon-30.png")) && countOf(REVIEW_PICTURE_TAG) == 1 }
        }
    }

    @Test
    fun `beside a wide list a double-click on Show of a gone image leaves its words, although the next row is under the second click`() =
        runDesktopComposeUiTest(1400, 640) {
            val rig = rig()
            showApp(rig, startOnWelcome = false)
            openLeftOut()
            val show = leftOutButton(reviewRowTag(101), 0).fetchSemanticsNode().boundsInRoot.center
            rig.deleteFiles(101)
            leftOutButton(reviewRowTag(101), 0).performMouseInput { click() }
            awaitUntil("the words") { shows(gone("icon.png")) && countOf(reviewRowTag(101)) == 0 }
            onAllNodes(isRoot())[0].performMouseInput { click(show) }
            waitForIdle()
            assertTrue(shows(gone("icon.png")))
            mainClock.advanceTimeBy(600)
            onAllNodes(isRoot())[0].performMouseInput { click(show) }
            awaitUntil("a click of its own to show the next image") { !shows(gone("icon.png")) }
            assertTrue(102L in rig.review.shown.map { it.value }, "the second click was not on the next row's button")
        }

    @Test
    fun `the last image of a folder and of the list say so too, and leaving the screen forgets it`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openLeftOut()
        for ((id, name) in listOf(103L to "sticker.webp", 101L to "icon.png", 102L to "logo.png")) {
            findGone(rig, id)
            awaitUntil("the words about $name") { shows(gone(name)) }
            waitForIdle()
            mainClock.advanceTimeBy(600)
        }
        assertTrue(shows("No images left out"))
        assertEquals(0, countOf(reviewHeadingTag(20)) + countOf(reviewHeadingTag(21)))
        onRoot().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        assertTrue(onAllNodes(androidx.compose.ui.test.isFocused()).fetchSemanticsNodes().isNotEmpty(), "no key arrives")
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        waitForIdle()
        openLeftOut()
        assertFalse(shows(gone("logo.png")))
    }

    @Test
    fun `an image with no file in a folder that can't be reached can't be shown, and its row stays`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig().also { it.gone.folderUnreachable = true }
        rig.deleteFiles(101)
        showApp(rig, startOnWelcome = false)
        openLeftOut()
        pressShow(101)
        awaitUntil("the answer") { shows("This image can't be shown.") }
        assertEquals(1, countOf(reviewRowTag(101)))
    }

    @Test
    fun `the keyboard can press Show on one row after another`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        openLeftOut()
        // My photos, New album, Look for new photos, the entry, Folders, Settings, the folder's button, then the rows' buttons.
        repeat(8) { onRoot().performKeyInput { pressKey(Key.Tab) } }
        onRoot().performKeyInput { pressKey(Key.Enter) }
        awaitUntil("the first image") { rig.review.shown.size == 1 }
        waitForIdle()
        // Past the row's other two buttons.
        repeat(3) { onRoot().performKeyInput { pressKey(Key.Tab) } }
        onRoot().performKeyInput { pressKey(Key.Enter) }
        awaitUntil("the second image") { rig.review.shown.size == 2 }
        assertEquals(listOf(101L, 102L), rig.review.shown.map { it.value })
    }

    // ---- The wide layout ----

    @Test
    fun `at the narrowest wide window the picture is beside the list, and one step narrower it is not`() {
        for ((name, appearance) in appearanceCombinations) {
            val width = if (appearance.largerText) WIDE_LARGER else WIDE
            runDesktopComposeUiTest(width, 640) {
                showApp(rig(), startOnWelcome = false, appearance)
                openLeftOut()
                assertEquals(1, countOf(REVIEW_PICTURE_TAG), "$name: the empty picture area is there from the start")
                assertTrue(shows("Press Show next to an image to see it here."), name)
                assertTrue(pictureBounds().left > rowBounds(101).right, "$name: beside the list")
                pressShow(101)
                assertTrue(pictureBounds().right.value <= width - 24f, "$name: inside the window: ${pictureBounds()}")
                assertTrue(pictureBounds().bottom.value <= 640f - 16f, "$name: inside the window: ${pictureBounds()}")
                assertNoTextClipped()
            }
            runDesktopComposeUiTest(width - 1, 640) {
                showApp(rig(), startOnWelcome = false, appearance)
                openLeftOut()
                assertEquals(0, countOf(REVIEW_PICTURE_TAG), "$name: narrow")
            }
        }
    }

    @ParameterizedTest(name = "at {0} in {1}")
    @MethodSource("wideWindowsInEveryAppearance")
    fun `long names and headings fit in wide windows, with every button and status on its own row`(width: Int, name: String, appearance: Appearance) =
        runDesktopComposeUiTest(width, 640) {
            showApp(leftOutRig(), startOnWelcome = false, appearance)
            openLeftOut()
            // Larger text needs the wider window to have the picture beside the list.
            val wide = width >= if (appearance.largerText) WIDE_LARGER else WIDE
            fun check(moment: String, pictures: Int) {
                assertNoTextClipped()
                assertEquals(pictures, countOf(REVIEW_PICTURE_TAG), moment)
                for (tag in listOf(reviewHeadingTag(10), reviewRowTag(1), reviewRowTag(2))) {
                    onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(tag))
                    val part = onNode(hasTestTag(tag)).getUnclippedBoundsInRoot()
                    val buttons = onAllNodes(hasClickAction().and(hasAnyAncestor(hasTestTag(tag))))
                    for (i in buttons.fetchSemanticsNodes().indices) {
                        val button = buttons[i].getUnclippedBoundsInRoot()
                        assertTrue(
                            button.left >= part.left && button.right <= part.right && button.top >= part.top && button.bottom <= part.bottom,
                            "$moment: button $i at $button is not inside $tag at $part",
                        )
                    }
                    if (wide) assertTrue(part.right < pictureBounds().left, "$moment: $tag at $part runs under the picture ${pictureBounds()}")
                }
            }
            check("before", pictures = if (wide) 1 else 0)
            pressShow(1)
            check("shown", pictures = 1)
            pressLeftOut(reviewRowTag(1), 1)
            check("one marked as a photo", pictures = 1)
            pressLeftOut(reviewHeadingTag(10), 0)
            check("the rest marked with their folder", pictures = 1)
        }

    @Test
    fun `the row being shown has the chosen fill and a bar at its left, and the others don't`() {
        for ((name, appearance) in appearanceCombinations) runDesktopComposeUiTest(WIDE_LARGER, 640) {
            showApp(rig(), startOnWelcome = false, appearance)
            openLeftOut()
            pressShow(101)
            val colors = if (appearance.highContrast) highContrastColors() else normalColors()
            // Inside the card's 2 pixel edge: on the bar, and in the padding beside it, clear of the words.
            fun look(id: Long) = onNode(hasTestTag(reviewRowTag(id))).captureToImage().toPixelMap().let { it[4, it.height / 2] to it[11, it.height / 2] }
            assertEquals(colors.accent to colors.chosen, look(101), "$name: shown")
            assertEquals(colors.surface to colors.surface, look(102), "$name: not shown")
            pressShow(102)
            assertEquals(colors.surface to colors.surface, look(101), "$name: no longer shown")
            assertEquals(colors.accent to colors.chosen, look(102), "$name: shown instead")
        }
    }

    @Test
    fun `beside a long list the picture stays in view while the list scrolls, also with the wheel over it`() = runDesktopComposeUiTest(1400, 640) {
        showApp(rig(manyImages(60)), startOnWelcome = false)
        openLeftOut()
        pressShow(1)
        val before = pictureBounds()
        val headingTop = onNode(hasText("Downloads"), useUnmergedTree = true).getUnclippedBoundsInRoot().top
        assertEquals(headingTop.value + 16f, before.top.value, 1f, "the card is level with the first heading")
        onNode(hasTestTag(REVIEW_PICTURE_TAG), useUnmergedTree = true).performMouseInput { moveTo(center); scroll(500f) }
        waitForIdle()
        assertFalse(shows("Images left out"), "the wheel over the picture scrolls the list")
        val after = pictureBounds()
        assertEquals(32f, after.top.value, 1f, "the card is 16 from the top, its picture 16 inside it")
        assertEquals(before.height.value, after.height.value, 1f)
        onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        waitForIdle()
        assertEquals(before.top.value, pictureBounds().top.value, 1f)
    }

    @Test
    fun `a message bar never covers the picture`() {
        for (width in listOf(1024, 1400)) runDesktopComposeUiTest(width, 640) {
            val rig = rig()
            showApp(rig, startOnWelcome = false)
            openLeftOut()
            raiseFolderAdded(rig, "Holidays", photos = 3)
            pressShow(101)
            val bar = onNode(hasTestTag(MESSAGE_BAR_TAG)).getUnclippedBoundsInRoot()
            assertTrue(pictureBounds().bottom < bar.top, "at $width: ${pictureBounds()} and the bar $bar")
        }
    }

    // ---- There and back ----

    @Test
    fun `My photos comes back to the same group at the same scroll position`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(photos = 300), startOnWelcome = false)
        awaitUntil("the tile") { shows("Pictures") }
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        waitForIdle()
        onNode(hasScrollToIndexAction()).performScrollToIndex(150)
        waitForIdle()
        val before = onRoot().captureToImage().toPixelMap()
        openLeftOut()
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        waitForIdle()
        assertTrue(shows("Up to My photos"), "in the group again")
        val after = onRoot().captureToImage().toPixelMap()
        // Below the bars, where the grid is; the side bar's focus and hover looks may differ.
        for (y in 300 until 640 step 7) for (x in 300 until 1000 step 7) assertEquals(before[x, y], after[x, y], "at $x, $y")
    }

    @Test
    fun `from the photo view, My photos comes back to the photo's group`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(photos = 3)
        showApp(rig, startOnWelcome = false)
        awaitUntil("the tile") { shows("Pictures") }
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        waitForIdle()
        onNode(hasTestTag(photopher.ui.kit.photoTileTag(PhotoId(1)))).performClick()
        awaitUntil("the photo view") { shows("Back to Pictures") }
        onNode(hasTestTag(LEFT_OUT_TAG)).performClick()
        awaitUntil("the left-out images") { shows("Images left out") }
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        waitForIdle()
        assertFalse(shows("Back to Pictures"))
        assertTrue(shows("Photos in this folder"))
    }

    @Test
    fun `Escape and the mouse's back button do nothing there`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(), startOnWelcome = false)
        awaitUntil("the tile") { shows("Pictures") }
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        waitForIdle()
        openLeftOut()
        pressShow(101)
        onRoot().performKeyInput { pressKey(Key.Escape) }
        onRoot().performMouseInput { moveTo(center); press(BackButton); release(BackButton) }
        waitForIdle()
        assertEquals(1, countOf(REVIEW_PICTURE_TAG), "the image is still shown")
        onNode(hasTestTag(MY_PHOTOS_TAG)).performClick()
        waitForIdle()
        assertTrue(shows("Up to My photos"), "still in the group she left")
    }

    // ---- Check them ----

    @Test
    fun `an added folder with only left-out images offers to check them, and the message stays`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        showApp(rig, startOnWelcome = false)
        raiseFolderAdded(rig, "Downloads", photos = 0, leftOut = 4)
        val words = "Finished looking in Downloads. No photos were found, but 4 images were left out because they don't look like photos."
        assertTrue(shows(words))
        onNode(hasText("Check them").and(hasClickAction())).performClick()
        awaitUntil("the left-out images") { shows("Images left out") }
        assertTrue(shows(words), "the message stays")
        onNode(hasText("OK").and(hasClickAction())).performClick()
        waitForIdle()
        assertFalse(shows(words))
        assertTrue(shows("Images left out"))
        raiseFolderAdded(rig, "Downloads", photos = 0, leftOut = 1)
        assertTrue(shows("Finished looking in Downloads. No photos were found, but 1 image was left out because it doesn't look like a photo."))
    }

    @Test
    fun `with no photos but images left out, My photos says so in every Show by and offers to check them`() {
        for (showBy in ShowBy.entries) runDesktopComposeUiTest(1024, 640) {
            showApp(Rig(snapshot = MutableStateFlow(library(leftOut = 4, photos = 0)), showBy = showBy, leftOut = twoFolders), startOnWelcome = false)
            awaitUntil("the empty state by $showBy") { shows("We didn't find any photos in your folders.") }
            assertTrue(shows("4 images were left out because they don't look like photos. You can check them."), "$showBy")
            onNode(hasText("Check them").and(hasClickAction())).performClick()
            awaitUntil("the left-out images") { shows("Images left out") }
        }
    }

    @Test
    fun `one left-out image is in the singular in the empty state, and none leaves the line out`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = MutableStateFlow(library(leftOut = 1, photos = 0)))
        showApp(rig, startOnWelcome = false)
        awaitUntil("the line") { shows("1 image was left out because it doesn't look like a photo. You can check it.") }
        rig.snapshot.value = library(leftOut = 0, photos = 0, version = 2)
        awaitUntil("the line to go") { !shows("left out because", substring = true) }
        assertFalse(shows("Check them"))
    }

    companion object {
        @JvmStatic
        fun wideWindowsInEveryAppearance(): List<Arguments> =
            listOf(WIDE, WIDE_LARGER).flatMap { width -> appearanceCombinations.map { (name, appearance) -> Arguments.of(width, name, appearance) } }
    }
}
