package photopher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.appearance.Appearance
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.services.photo.CopyResult
import photopher.core.scan.ScanResult
import photopher.core.work.LibraryChange
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import photopher.ui.app.PhotopherApp
import photopher.ui.kit.PHOTO_AREA_TAG
import photopher.ui.kit.photoTileTag
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The mouse's back button (button 3). */
private val BackButton = MouseButton(3)

/** Looking at a photo large: opening it from its folder, stepping, going back, the details and copying. */
@OptIn(ExperimentalTestApi::class)
class PhotoViewUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.UK)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val christmas = "C:\\Users\\Mum\\Pictures\\Christmas 2019"

    /**
     * "Pictures" holds a photo of its own (so it is not combined with its one sub-folder) and Christmas 2019 with
     * three photos (1 newest, 3 oldest, so they show 1, 2, 3).
     */
    private fun pictures(version: Long = 1, ids: List<Long> = listOf(1, 2, 3)): LibrarySnapshot = snapshotOf(
        version,
        listOf(trackedFolder(1, "C:\\Users\\Mum\\Pictures", "Pictures")),
        listOf(folderNode(10, "C:\\Users\\Mum\\Pictures"), folderNode(11, christmas, parent = 10)),
        listOf(photoSummary(100, 10, "own.jpg")) +
            ids.map { photoSummary(it, 11, "IMG_$it.JPG", LocalDateTime.of(2019, 12, 26 - it.toInt(), 10, 41)) },
    )

    private fun DesktopComposeUiTest.start(rig: Rig = Rig(snapshot = MutableStateFlow(pictures()))): Rig {
        showApp(rig, startOnWelcome = false)
        open("Pictures")
        open("Christmas 2019")
        return rig
    }

    /** The clickable node showing [text]; when several, the one furthest right. */
    private fun DesktopComposeUiTest.clickable(text: String): SemanticsNodeInteraction {
        val matcher = hasText(text).and(hasClickAction())
        awaitUntil("'$text' to be clickable") { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        val nodes = onAllNodes(matcher)
        return nodes[nodes.fetchSemanticsNodes().withIndex().maxBy { it.value.positionInRoot.x }.index]
    }

    private fun DesktopComposeUiTest.open(text: String) {
        clickable(text).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.openPhoto(id: Long) {
        val tile = hasTestTag(photoTileTag(PhotoId(id)))
        awaitUntil("the photo tile $id") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
        onNode(tile).performClick()
        awaitUntil("the photo view") { shows("Back to Christmas 2019") }
    }

    private fun DesktopComposeUiTest.isEnabledButton(text: String): Boolean =
        onAllNodes(hasText(text).and(hasClickAction()).and(isEnabled())).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.key(key: Key) = onRoot().performKeyInput { pressKey(key) }

    // ---- Opening and the parts of the view ----

    @Test
    fun `clicking a photo opens it with the way back, the path and its place in the folder`() = runDesktopComposeUiTest(1024, 640) {
        start()
        openPhoto(2)
        assertTrue(shows("photo 2 of 3"))
        assertTrue(shows("My photos"))
        assertTrue(shows("Christmas 2019"))
        assertTrue(isEnabledButton("Copy picture"))
    }

    @Test
    fun `the details show the date taken, the folder by its real names with its place, the camera and the file name`() =
        runDesktopComposeUiTest(1024, 640) {
            start()
            openPhoto(1)
            awaitUntil("the details") { shows("IMG_1.JPG") }
            assertTrue(shows("Wednesday 25 December 2019, 10:41"), "the date taken")
            assertTrue(shows("Pictures › Christmas 2019"), "the folder")
            assertTrue(shows("C:\\", substring = true), "the folder's place")
            assertTrue(shows("Canon EOS 450D"), "the camera")
        }

    @Test
    fun `the picture shows Loading until it is ready`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = MutableStateFlow(pictures()))
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        rig.pictures.gates[PhotoId(1)] = gate
        start(rig)
        openPhoto(1)
        awaitUntil("Loading") { shows("Loading…") }
        gate.complete(Unit)
        awaitUntil("the picture") { !shows("Loading…") }
    }

    @Test
    fun `a damaged photo says so in place of the picture and Copy picture is greyed out with the reason`() =
        runDesktopComposeUiTest(1024, 640) {
            val rig = Rig(snapshot = MutableStateFlow(pictures()))
            rig.pictures.damaged += PhotoId(1)
            start(rig)
            openPhoto(1)
            awaitUntil("the damaged message") { shows("This photo can't be shown.") }
            assertTrue(shows("The file may be damaged."))
            assertTrue(shows("Can't show this photo. The file may be damaged."), "the reason line")
            assertFalse(isEnabledButton("Copy picture"))
        }

    // ---- Stepping and going back ----

    @Test
    fun `Next and Previous step through the folder's photos, greyed out at the ends`() = runDesktopComposeUiTest(1024, 640) {
        start()
        openPhoto(1)
        assertFalse(isEnabledButton("Previous"))
        open("Next")
        awaitUntil("photo 2") { shows("photo 2 of 3") }
        open("Next")
        awaitUntil("photo 3") { shows("photo 3 of 3") }
        assertFalse(isEnabledButton("Next"))
        open("Previous")
        awaitUntil("photo 2 again") { shows("photo 2 of 3") }
    }

    @Test
    fun `the arrow keys step too`() = runDesktopComposeUiTest(1024, 640) {
        start()
        openPhoto(1)
        key(Key.DirectionRight)
        awaitUntil("photo 2") { shows("photo 2 of 3") }
        key(Key.DirectionLeft)
        awaitUntil("photo 1") { shows("photo 1 of 3") }
        key(Key.DirectionLeft)
        waitForIdle()
        assertTrue(shows("photo 1 of 3"), "nothing before the first photo")
    }

    @Test
    fun `Back, Escape and the mouse's back button return to the folder`() = runDesktopComposeUiTest(1024, 640) {
        start()
        openPhoto(1)
        open("Back to Christmas 2019")
        awaitUntil("the folder") { shows("Up to Pictures") }
        openPhoto(2)
        key(Key.Escape)
        awaitUntil("the folder after Escape") { shows("Up to Pictures") }
        openPhoto(3)
        onRoot().performMouseInput { click(position = center, button = BackButton) }
        awaitUntil("the folder after the back button") { shows("Up to Pictures") }
    }

    @Test
    fun `after a lock that took the open photo and its whole folder, two messages say so, each until its OK`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPhoto(2)
        val before = rig.snapshot.value
        val after = pictures(version = 2, ids = emptyList())
        val change = LibraryChange(before.version, after, before.photos.values.filter { it.id !in after.photos })
        // The outcome first, as it can come before the window has the library's last snapshot.
        rig.outcomes.tryEmit(LockOutcome.Finished(LockJob.StartupCheck, ScanResult.Finished(emptyList(), emptyList(), 0, 0), change))
        rig.snapshot.value = after
        val photo = "The photo you were looking at, IMG_2.JPG, has been removed, moved or replaced by another program, so Photopher no longer shows it."
        val group = "The group you were looking at is now empty, because its photos were removed or moved by another program."
        awaitUntil("both messages") { shows(photo) && shows(group) }
        awaitUntil("the nearest folder left") { !shows("Back to Christmas 2019") && shows("Up to My photos") }
        onAllNodes(hasText("OK").and(hasClickAction()))[0].performClick()
        awaitUntil("the first message to go") { !shows(photo) }
        assertTrue(shows(group))
    }

    @Test
    fun `when the open photo leaves the library the view goes back to its folder`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPhoto(2)
        rig.snapshot.value = pictures(version = 2, ids = listOf(1, 3))
        awaitUntil("the folder") { shows("Up to Pictures") }
    }

    // ---- Copying ----

    @Test
    fun `Copy picture copies the photo and says so until OK, also after going back`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPhoto(2)
        open("Copy picture")
        awaitUntil("the message") { shows("Copied. You can now paste it into an email or a document.") }
        assertEquals(listOf(PhotoId(2)), rig.sharing.copied.toList())
        key(Key.Escape)
        awaitUntil("the folder") { shows("Up to Pictures") }
        assertTrue(shows("Copied. You can now paste it into an email or a document."), "the message stays")
        open("OK")
        awaitUntil("the message to go") { !shows("Copied.", substring = true) }
    }

    @Test
    fun `Ctrl+C copies the photo`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPhoto(3)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        awaitUntil("the message") { shows("Copied. You can now paste it into an email or a document.") }
        assertEquals(listOf(PhotoId(3)), rig.sharing.copied.toList())
    }

    @Test
    fun `Ctrl+C on a damaged photo says it can't be copied and why`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = MutableStateFlow(pictures()))
        rig.pictures.damaged += PhotoId(1)
        start(rig)
        openPhoto(1)
        awaitUntil("the damaged message") { shows("This photo can't be shown.") }
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        awaitUntil("the message") { shows("This photo can't be copied right now. The file may be damaged.") }
        assertTrue(rig.sharing.copied.isEmpty())
    }

    @Test
    fun `a busy clipboard says the photo can't be copied right now`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = MutableStateFlow(pictures()), sharing = FakeSharing(CopyResult.ClipboardBusy))
        start(rig)
        openPhoto(1)
        open("Copy picture")
        awaitUntil("the message") { shows("This photo can't be copied right now.") }
    }

    @Test
    fun `during a lock the keys do nothing in the photo view`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPhoto(1)
        mainClock.autoAdvance = false
        rig.lock.value = lockedAt(mainClock.currentTime)
        awaitUntil("the lock") { shows("Please wait") }
        key(Key.DirectionRight)
        key(Key.Escape)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertTrue(shows("photo 1 of 3"), "still on the first photo")
        assertTrue(rig.sharing.copied.isEmpty())
    }

    private fun DesktopComposeUiTest.onNode(matcher: SemanticsMatcher) = onAllNodes(matcher)[0]

    // ---- The two layouts ----

    /** The top of the photo area in the window: it moves up as the narrow layout's area is scrolled down. */
    private fun DesktopComposeUiTest.photoAreaTop(): Float =
        onAllNodes(hasTestTag(PHOTO_AREA_TAG))[0].getUnclippedBoundsInRoot().top.value

    private fun DesktopComposeUiTest.photoAreaBounds() = onAllNodes(hasTestTag(PHOTO_AREA_TAG))[0].getUnclippedBoundsInRoot()

    private fun DesktopComposeUiTest.stepButtonBounds(text: String) =
        onAllNodes(hasText(text).and(hasClickAction()))[0].getUnclippedBoundsInRoot()

    @Test
    fun `in the narrow layout Next and Previous keep the scroll position`() = runDesktopComposeUiTest(1024, 640) {
        start()
        openPhoto(2)
        val top = photoAreaTop()
        // The details panel runs below the fold in the narrow layout, so the area can be scrolled down.
        onAllNodes(hasTestTag(PHOTO_AREA_TAG))[0].performMouseInput { moveTo(center); scroll(3f) }
        waitForIdle()
        val scrolled = photoAreaTop()
        assertTrue(scrolled < top, "the area did not scroll: photo area top $top before, $scrolled after")
        open("Next")
        awaitUntil("photo 3") { shows("photo 3 of 3") }
        assertEquals(scrolled, photoAreaTop(), "Next moved the scroll position")
        open("Previous")
        awaitUntil("photo 2 again") { shows("photo 2 of 3") }
        assertEquals(scrolled, photoAreaTop(), "Previous moved the scroll position")
    }

    @Test
    fun `widening the window past the switch point brings back the normal layout, and narrowing it the narrow one`() =
        runDesktopComposeUiTest(1300, 640) {
            val rig = Rig(snapshot = MutableStateFlow(pictures()))
            // The window's width as the content sees it: the content area is this less the 232 wide side bar.
            var width by mutableStateOf(1200.dp)
            // Made once: new parts would make new state holders, as a new window would.
            val parts = rig.parts(startOnWelcome = false)
            setContent { Box(Modifier.width(width)) { PhotopherApp(parts, Appearance.DEFAULT) } }
            open("Pictures")
            open("Christmas 2019")
            openPhoto(2)
            awaitUntil("the photo area") { onAllNodes(hasTestTag(PHOTO_AREA_TAG)).fetchSemanticsNodes().isNotEmpty() }
            fun previousBesideThePhoto(): Boolean {
                val area = photoAreaBounds()
                val previous = stepButtonBounds("Previous")
                return previous.right <= area.left && previous.top == area.top
            }
            assertFalse(previousBesideThePhoto(), "a 1200 wide window should show the narrow layout")
            width = 1280.dp
            awaitUntil("the normal layout") { previousBesideThePhoto() }
            assertTrue(stepButtonBounds("Next").left >= photoAreaBounds().right, "Next is not right of the photo")
            width = 1279.dp
            awaitUntil("the narrow layout again") { !previousBesideThePhoto() }
            assertTrue(stepButtonBounds("Previous").top >= photoAreaBounds().bottom, "Previous is not below the photo")
        }
}

