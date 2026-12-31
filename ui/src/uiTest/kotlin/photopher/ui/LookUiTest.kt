package photopher.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.work.LockJob
import photopher.core.work.LockState
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.PHOTO_TILE_TAG_PREFIX
import photopher.ui.kit.reviewHeadingTag
import photopher.ui.kit.reviewRowTag
import photopher.ui.shell.ADD_FOLDER_TAG
import photopher.ui.shell.LOOK_TAG
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** **Look for new photos**: the button on every screen, its lock over them, and what is on screen and said afterwards. */
@OptIn(ExperimentalTestApi::class)
class LookUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val heading = "Please wait: Photopher is looking for new photos."
    private val noneFound = "Finished looking for new photos. No new photos were found."
    private val photoGone = ", has been removed, moved or replaced by another program, so Photopher no longer shows it."
    private val groupGone = "The group you were looking at is now empty, because its photos were removed or moved by another program."

    /** Pictures (sixty photos, 1 to 60), an album Best with the first three, and one image left out. */
    private fun library(version: Long = 1, ids: Iterable<Long> = 1L..60): LibrarySnapshot = snapshotOf(
        version, listOf(trackedFolder(1, "C:\\Pictures", "Pictures"), trackedFolder(2, "D:\\Phone", "Phone")), listOf(folderNode(10, "C:\\Pictures")),
        ids.map { photoSummary(it, 10, "IMG_%02d.JPG".format(it)) }, leftOut = 2,
    ).with(album(1, "Best", *ids.filter { it <= 3 }.toLongArray()))

    private fun rig(picker: FakePicker = FakePicker()) = Rig(
        snapshot = MutableStateFlow(library()), picker = picker,
        leftOut = listOf(leftOutFolder(10, "Pictures", "C:\\Pictures", 101L to "a.png", 102L to "b.png")),
    )

    private fun DesktopComposeUiTest.start(rig: Rig = rig()): Rig {
        rig.clock = virtualClock()
        showApp(rig, startOnWelcome = false)
        awaitUntil("My photos") { shows("Pictures") }
        waitForIdle()
        return rig
    }

    /** Presses the button. The clock is stopped first, as the lock never lets the app go idle. */
    private fun DesktopComposeUiTest.pressLook(rig: Rig) {
        val before = rig.looks.size
        mainClock.autoAdvance = false
        onNode(hasTestTag(LOOK_TAG)).performClick()
        awaitUntil("the lock") { rig.looks.size == before + 1 && shows("Please wait") }
    }

    /** The lock has ended: the clock runs again, and the message is there. */
    private fun DesktopComposeUiTest.settled() {
        awaitUntil("the lock to end") { !shows("Please wait", substring = true) && isThere(MESSAGE_BAR_TAG) }
        mainClock.autoAdvance = true
        waitForIdle()
    }

    private fun DesktopComposeUiTest.openPictures() {
        onNode(hasText("Pictures").and(hasClickAction())).performClick()
        awaitUntil("the folder") { shows("Up to My photos") }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.press(key: Key) = onRoot().performKeyInput { pressKey(key) }

    private fun DesktopComposeUiTest.tileTop(id: Long) = onNode(hasTestTag("$PHOTO_TILE_TAG_PREFIX$id")).getUnclippedBoundsInRoot().top

    // ---- The button and the lock ----

    @Test
    fun `from every screen it locks that screen under its panel, and she is there afterwards`() {
        val screens = listOf<Pair<String, DesktopComposeUiTest.() -> Unit>>(
            "Up to My photos" to { openPictures() },
            "Rename album" to { openAlbum(1) },
            "Back to Pictures" to { openPictures(); openPhotoTile(2) },
            "Images left out" to { openLeftOut() },
            "Photopher looks for photos in these folders" to { openFolders() },
            "About Photopher" to { openSettings() },
        )
        for ((words, goThere) in screens) runDesktopComposeUiTest(1024, 640) {
            val rig = start()
            goThere()
            pressLook(rig)
            assertEquals(listOf<LockJob>(LockJob.LookForNewPhotos), rig.looks.toList())
            onNode(hasTestTag(LOOK_TAG)).assertIsNotEnabled()
            mainClock.advanceTimeBy(1_100)
            awaitUntil("the panel over $words") { shows(heading) }
            assertTrue(shows("Checking your folders for photos that were added, changed or deleted. You can look around once this is finished."))
            rig.lock.value = (rig.lock.value as LockState.Locked).copy(done = 3214, aboutTotal = 8000)
            awaitUntil("the count over $words") { shows("3,214 of about 8,000") }
            assertTrue(shows(words, substring = true), "$words went under the lock")
            lookEnds(rig)
            settled()
            assertTrue(shows(words, substring = true), "she is no longer at $words")
            assertTrue(shows(noneFound))
            onNode(hasTestTag(LOOK_TAG)).assertIsEnabled()
        }
    }

    @Test
    fun `without folders it is greyed out and says what to do first`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig()
        showApp(rig, startOnWelcome = false)
        awaitUntil("the side bar") { shows("Add a folder first") }
        onNode(hasTestTag(LOOK_TAG)).assertIsNotEnabled().performMouseInput { click() }
        waitForIdle()
        assertEquals(0, rig.looks.size)
        rig.snapshot.value = library(version = 2)
        awaitUntil("a folder") { !shows("Add a folder first") }
        onNode(hasTestTag(LOOK_TAG)).assertIsEnabled()
    }

    @Test
    fun `while selecting it is greyed out, and works again afterwards`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPictures()
        selectPhotos(1)
        onNode(hasTestTag(LOOK_TAG)).assertIsNotEnabled().performMouseInput { click() }
        press(Key.Escape)
        waitForIdle()
        assertEquals(0, rig.looks.size)
        onNode(hasTestTag(LOOK_TAG)).assertIsEnabled()
    }

    @Test
    fun `a double-click starts one look`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        mainClock.autoAdvance = false
        onNode(hasTestTag(LOOK_TAG)).performMouseInput { doubleClick() }
        awaitUntil("the lock") { shows("Please wait") }
        assertEquals(1, rig.looks.size)
    }

    @Test
    fun `a press while the folder picker is open, or just closed, does nothing`() = runDesktopComposeUiTest(1024, 640) {
        val gate = CompletableDeferred<Unit>()
        val rig = start(rig(FakePicker(Path.of("D:\\New"), gate)))
        onNode(hasTestTag(ADD_FOLDER_TAG)).performClick()
        awaitUntil("the picker") { rig.picker.opens == 1 }
        onNode(hasTestTag(LOOK_TAG)).performClick()
        gate.complete(Unit)
        onNode(hasTestTag(LOOK_TAG)).performClick()
        awaitDialog()
        assertEquals(0, rig.looks.size)
        assertEquals(LockState.Idle, rig.lock.value)
    }

    // ---- The message ----

    @Test
    fun `the message says what was found, left out and not reached`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        rig.snapshot.value = library(version = 2).let { it.copy(trackedFolders = it.trackedFolders + trackedFolder(3, "E:\\Snaps", "Holiday snaps") + trackedFolder(4, "E:\\Zoo", "Zoo")) }
        waitForIdle()
        val left8 = " 8 images were left out because they don't look like photos."
        val left1 = " 1 image was left out because it doesn't look like a photo."
        val cases = listOf<Pair<() -> Unit, String>>(
            { lookEnds(rig) } to noneFound,
            { lookEnds(rig, newPhotos = 1) } to "Finished looking for new photos. 1 new photo found.",
            { lookEnds(rig, newPhotos = 1234, newLeftOut = 8) } to "Finished looking for new photos. 1,234 new photos found.$left8",
            { lookEnds(rig, newLeftOut = 1) } to noneFound + left1,
            { lookEnds(rig, notReached = setOf(3)) } to "$noneFound Holiday snaps can't be reached right now, so Photopher couldn't look in it.",
            { lookEnds(rig, notReached = setOf(2, 3)) } to "$noneFound Holiday snaps and Phone can't be reached right now, so Photopher couldn't look in them.",
            { lookEnds(rig, newPhotos = 23, newLeftOut = 8, notReached = setOf(4, 2, 3)) } to
                "Finished looking for new photos. 23 new photos found.$left8 Holiday snaps, Phone and Zoo can't be reached right now, so Photopher couldn't look in them.",
            { lookEnds(rig, notReached = setOf(1, 2, 3, 4)) } to
                "Photopher couldn't look for new photos, because none of your folders can be reached right now. If they're on a drive, plug it in.",
        )
        for ((end, words) in cases) {
            end()
            awaitUntil(words) { onAllNodes(hasText(words), useUnmergedTree = true).fetchSemanticsNodes().size == 1 }
            waitForIdle()
            assertEquals(1, onAllNodes(hasText("OK").and(hasClickAction())).fetchSemanticsNodes().size, "one message after: $words")
        }
    }

    @Test
    fun `pressing it again takes the last message away, and nothing new shows one again`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        repeat(2) {
            pressLook(rig)
            assertFalse(shows(noneFound), "the message of the look before is still there")
            lookEnds(rig)
            settled()
            assertEquals(1, onAllNodes(hasText(noneFound), useUnmergedTree = true).fetchSemanticsNodes().size)
            mainClock.advanceTimeBy(600)
        }
    }

    @Test
    fun `the button's name is in bold on the Folders screen and where nothing was found`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        fun boldIn(words: String): List<String> {
            val shown = onAllNodes(hasText(words), useUnmergedTree = true).fetchSemanticsNodes().single().config[SemanticsProperties.Text].single()
            return shown.spanStyles.filter { it.item.fontWeight == FontWeight.SemiBold }.map { shown.text.substring(it.start, it.end) }
        }
        openFolders()
        assertEquals(
            listOf("Look for new photos"),
            boldIn("Photopher checks these folders each time it starts. If you add, change or delete photos while Photopher is open, press Look for new photos."),
        )
        rig.snapshot.value = library(version = 2, ids = emptyList())
        onNode(hasTestTag(photopher.ui.shell.MY_PHOTOS_TAG)).performClick()
        awaitUntil("the empty state") { shows("We didn't find any photos in your folders.") }
        assertEquals(listOf("Look for new photos"), boldIn("If you add photos to your folders while Photopher is open, press Look for new photos."))
    }

    // ---- Where she is afterwards ----

    @Test
    fun `the open photo stays open, and one whose file changed shows the new picture without loading`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPictures()
        openPhotoTile(2)
        pressLook(rig)
        val gate = CompletableDeferred<Unit>()
        rig.pictures.gates[PhotoId(2)] = gate
        rig.pictures.damaged += PhotoId(2)
        lookEnds(rig, changed = setOf(2))
        settled()
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertFalse(shows("Loading", substring = true))
        assertFalse(shows("This photo can't be shown."))
        gate.complete(Unit)
        awaitUntil("the picture as it is now") { shows("This photo can't be shown.") }
        assertTrue(shows("photo 2 of 60", substring = true))
    }

    @Test
    fun `when the open photo has gone she is back where she opened it, scrolled as before, and told so`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPictures()
        onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(hasTestTag("${PHOTO_TILE_TAG_PREFIX}60"))
        waitForIdle()
        val top = tileTop(50)
        openPhotoTile(60)
        pressLook(rig)
        val before = rig.snapshot.value
        lookEnds(rig, library(version = 2, ids = 1L..59), wentAway = listOf(before.photos.getValue(PhotoId(60))))
        settled()
        awaitUntil("the folder") { shows("Up to My photos") }
        assertTrue(shows("The photo you were looking at, IMG_60.JPG$photoGone"))
        assertFalse(shows(groupGone))
        assertEquals(top, tileTop(50))
    }

    @Test
    fun `when it was opened from an album the message says it has left the album too`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openAlbum(1)
        openPhotoOfAlbum(2)
        pressLook(rig)
        lookEnds(rig, library(version = 2, ids = listOf(1L, 3L)), wentAway = listOf(rig.snapshot.value.photos.getValue(PhotoId(2))))
        settled()
        assertTrue(shows("Rename album"))
        assertTrue(shows("The photo you were looking at, IMG_02.JPG$photoGone It is no longer shown in your album Best either."))
    }

    @Test
    fun `Escape and the arrows work at once after the lock, wherever she pressed the button`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openPictures()
        openPhotoTile(2)
        fun look() { pressLook(rig); lookEnds(rig); settled(); mainClock.advanceTimeBy(600) }
        look()
        press(Key.DirectionRight)
        awaitUntil("the next photo") { shows("photo 3 of 60", substring = true) }
        look()
        press(Key.Escape)
        awaitUntil("the folder") { shows("Up to My photos") }
        waitForIdle()
        look()
        press(Key.Escape)
        awaitUntil("the top level") { !shows("Up to My photos") }
        waitForIdle()
        for (goThere in listOf<DesktopComposeUiTest.() -> Unit>({ openAlbum(1) }, { openLeftOut() }, { openFolders() }, { openSettings() })) {
            goThere()
            look()
            press(Key.Tab)
            waitForIdle()
            assertTrue(onAllNodes(androidx.compose.ui.test.isFocused()).fetchSemanticsNodes().isNotEmpty(), "no key arrives")
        }
    }

    // ---- Images left out ----

    @Test
    fun `among the images left out a marked row keeps its undo, a new one appears and a gone one goes`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start()
        openLeftOut()
        pressLeftOut(reviewRowTag(101), 1)
        awaitUntil("the mark") { shows("Marked as a photo. It is now in My photos.") }
        mainClock.advanceTimeBy(600)
        waitForIdle()
        pressLook(rig)
        val waited = rig.review.waits
        rig.review.waits = { it == PhotoId(103) || waited(it) }
        rig.review.folders = listOf(leftOutFolder(10, "Pictures", "C:\\Pictures", 101L to "a.png", 103L to "c.png"))
        lookEnds(rig, rig.snapshot.value.let { it.copy(version = it.version + 1) }, newLeftOut = 1)
        settled()
        awaitUntil("the new image") { isThere(reviewRowTag(103)) }
        assertFalse(isThere(reviewRowTag(102)))
        assertTrue(shows("Marked as a photo. It is now in My photos."))
        onNode(hasText("Undo").and(hasClickAction())).assertIsEnabled()
        assertTrue(isThere(reviewHeadingTag(10)))
    }
}
