package photopher.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.appearance.Appearance
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.Fingerprint
import photopher.core.photo.PhotoId
import photopher.core.place.LocationKey
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredPreview
import photopher.core.ports.ThumbnailStore
import photopher.core.work.LockState
import photopher.ui.app.PhotopherApp
import java.time.LocalDateTime
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The mouse's back button (button 3). */
private val BackButton = MouseButton(3)

/** Going into folders and back out in My photos: tiles, the path row, Up, Escape, the back button, hover text, scrolling. */
@OptIn(ExperimentalTestApi::class)
class FolderBrowsingUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val picturesPlace = "C:\\Users\\Mum\\Pictures"

    /**
     * Pictures holds three photos and: Holidays (two photos, and 2018 with one), Christmas 2019 (one photo),
     * Scans (nothing of its own) › Family (one photo), and Only groups (nothing of its own, with A and B each holding
     * a photo).
     */
    private fun pictures(version: Long = 1, extraPhotos: List<photopher.core.library.PhotoSummary> = emptyList()): LibrarySnapshot {
        val folders = listOf(
            folderNode(10, picturesPlace),
            folderNode(11, "$picturesPlace\\Holidays", parent = 10),
            folderNode(12, "$picturesPlace\\Christmas 2019", parent = 10),
            folderNode(13, "$picturesPlace\\Scans", parent = 10),
            folderNode(14, "$picturesPlace\\Scans\\Family", parent = 13),
            folderNode(15, "$picturesPlace\\Holidays\\2018", parent = 11),
            folderNode(16, "$picturesPlace\\Only groups", parent = 10),
            folderNode(17, "$picturesPlace\\Only groups\\A", parent = 16),
            folderNode(18, "$picturesPlace\\Only groups\\B", parent = 16),
        )
        val day = LocalDateTime.of(2020, 1, 1, 12, 0)
        val photos = listOf(
            photoSummary(1, 10, "a.jpg", day), photoSummary(2, 10, "b.jpg", day.plusDays(1)), photoSummary(3, 10, "c.jpg"),
            photoSummary(10, 11, "h1.jpg"), photoSummary(11, 11, "h2.jpg"),
            photoSummary(20, 12, "x.jpg"), photoSummary(30, 14, "f.jpg"), photoSummary(40, 15, "o.jpg"),
            photoSummary(50, 17, "a.jpg"), photoSummary(51, 18, "b.jpg"),
        ) + extraPhotos
        return snapshotOf(version, listOf(trackedFolder(1, picturesPlace, "Pictures")), folders, photos)
    }

    /** Shows My photos over [snapshot], with [previews] in place of the rig's own store when given. */
    private fun DesktopComposeUiTest.start(snapshot: LibrarySnapshot, previews: ThumbnailStore? = null): Rig {
        val rig = Rig(snapshot = MutableStateFlow(snapshot))
        val parts = rig.parts(startOnWelcome = false).let { if (previews == null) it else it.copy(previews = previews) }
        setContent { PhotopherApp(parts, Appearance.DEFAULT) }
        return rig
    }

    /** The clickable node showing [text]; when several (the side bar's My photos and the path's), the one furthest right. */
    private fun DesktopComposeUiTest.clickable(text: String): SemanticsNodeInteraction {
        val matcher = hasText(text).and(hasClickAction())
        awaitUntil("'$text' to be clickable") { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        val nodes = onAllNodes(matcher)
        val index = nodes.fetchSemanticsNodes().withIndex().maxBy { it.value.positionInRoot.x }.index
        return nodes[index]
    }

    private fun DesktopComposeUiTest.open(text: String) {
        clickable(text).performClick()
        waitForIdle()
    }

    /** True when [text] is shown as plain text that can't be clicked (the current part of the path). */
    private fun DesktopComposeUiTest.showsPlain(text: String): Boolean =
        onAllNodes(hasText(text).and(hasClickAction().not())).fetchSemanticsNodes().isNotEmpty()

    // ---- Going in ----

    @Test
    fun `clicking a top-level tile shows its sub-folder tiles, then its own photos under a heading`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        open("Pictures")
        awaitUntil("inside Pictures") { shows("Up to My photos") }
        for (name in listOf("Christmas 2019", "Holidays", "Only groups", "Scans › Family")) assertTrue(shows(name), name)
        assertTrue(shows("Photos in this folder"))
        assertTrue(showsPlain("Pictures"), "the current part of the path is plain text")
        assertTrue(onAllNodes(hasText("My photos").and(hasClickAction())).fetchSemanticsNodes().size == 2, "My photos is a path button too")
        // The heading may be below the fold (the top bar takes room): bring it into view. The tiles, if still drawn
        // after that, are above it; if they are not drawn any more, they scrolled away above it.
        onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(hasText("Photos in this folder"))
        waitForIdle()
        val headingY = onAllNodes(hasText("Photos in this folder"), useUnmergedTree = true)[0].fetchSemanticsNode().positionInRoot.y
        val tileYs = onAllNodes(hasText("Holidays"), useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced }.map { it.positionInRoot.y }
        assertTrue(tileYs.all { it < headingY }, "the tiles come before the photos")
    }

    @Test
    fun `the top level has no Up button and a plain My photos`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        awaitUntil("the top level") { shows("Pictures") }
        assertFalse(shows("Up to", substring = true))
        assertEquals(1, onAllNodes(hasText("My photos").and(hasClickAction())).fetchSemanticsNodes().size, "only the side bar's My photos is a button")
        assertFalse(shows(picturesPlace), "no place line at the top level")
    }

    @Test
    fun `inside a folder its full place shows under the path`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        open("Pictures")
        awaitUntil("the place") { shows(picturesPlace) }
        open("Holidays")
        awaitUntil("the place of Holidays") { shows("$picturesPlace\\Holidays") }
    }

    @Test
    fun `a combined chain opens its last folder, shows as one path button, and Up goes above it`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        open("Pictures")
        open("Scans › Family")
        awaitUntil("inside Family") { shows("Up to Pictures") }
        assertTrue(showsPlain("Scans › Family"), "the chain is one part of the path")
        assertTrue(shows("$picturesPlace\\Scans\\Family"))
        open("Up to Pictures")
        awaitUntil("back in Pictures") { shows("Up to My photos") }
        assertTrue(showsPlain("Pictures"))
    }

    @Test
    fun `a group with only sub-groups shows no photos heading`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        open("Pictures")
        open("Only groups")
        awaitUntil("inside Only groups") { shows("Up to Pictures") && shows("A") && shows("B") }
        assertFalse(shows("Photos in this folder"))
    }

    // ---- Going out ----

    @Test
    fun `every path part goes straight to its level and My photos to the top`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        open("Pictures")
        open("Holidays")
        open("2018")
        awaitUntil("inside 2018") { shows("Up to Holidays") }
        open("Pictures")
        awaitUntil("back in Pictures") { shows("Up to My photos") && showsPlain("Pictures") }
        open("Holidays")
        awaitUntil("inside Holidays") { shows("Up to Pictures") }
        open("My photos")
        awaitUntil("the top level") { !shows("Up to", substring = true) }
        assertTrue(onAllNodes(hasText("Pictures").and(hasClickAction())).fetchSemanticsNodes().isNotEmpty(), "the Pictures tile")
    }

    @Test
    fun `Up goes up one level at a time`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        open("Pictures")
        open("Holidays")
        open("Up to Pictures")
        awaitUntil("Pictures") { shows("Up to My photos") }
        open("Up to My photos")
        awaitUntil("the top level") { !shows("Up to", substring = true) }
    }

    @Test
    fun `Escape goes up one level and does nothing at the top`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        open("Pictures")
        open("Holidays")
        awaitUntil("inside Holidays") { shows("Up to Pictures") }
        onRoot().performKeyInput { pressKey(Key.Escape) }
        awaitUntil("Pictures") { shows("Up to My photos") }
        onRoot().performKeyInput { pressKey(Key.Escape) }
        awaitUntil("the top level") { !shows("Up to", substring = true) }
        onRoot().performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertTrue(shows("Pictures"), "still at the top level")
    }

    @Test
    fun `the mouse's back button goes up one level`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        open("Pictures")
        open("Holidays")
        awaitUntil("inside Holidays") { shows("Up to Pictures") }
        onRoot().performMouseInput { click(position = center, button = BackButton) }
        awaitUntil("Pictures") { shows("Up to My photos") }
        onRoot().performMouseInput { click(position = center, button = BackButton) }
        awaitUntil("the top level") { !shows("Up to", substring = true) }
    }

    @Test
    fun `during a lock Escape and the back button do nothing`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(pictures())
        open("Pictures")
        open("Holidays")
        awaitUntil("inside Holidays") { shows("Up to Pictures") }
        mainClock.autoAdvance = false
        rig.lock.value = lockedAt(mainClock.currentTime)
        awaitUntil("the lock") { shows("Please wait") }
        onRoot().performKeyInput { pressKey(Key.Escape) }
        onRoot().performMouseInput { click(position = center, button = BackButton) }
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertTrue(shows("Up to Pictures"), "still inside Holidays")
        rig.lock.value = LockState.Idle
        awaitUntil("the lock to end") { !shows("Please wait") }
        onRoot().performKeyInput { pressKey(Key.Escape) }
        awaitUntil("Pictures") { shows("Up to My photos") }
    }

    // ---- Following the library ----

    @Test
    fun `when the shown folder goes, the nearest level that still exists shows`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(pictures())
        open("Pictures")
        open("Holidays")
        open("2018")
        awaitUntil("inside 2018") { shows("Up to Holidays") }
        val without2018 = pictures(2).let { s -> s.copy(folders = s.folders.filterKeys { it.value != 15L }, photos = s.photos.filterValues { it.folder.value != 15L }) }
        rig.snapshot.value = without2018
        awaitUntil("Holidays") { shows("Up to Pictures") }
    }

    @Test
    fun `when photos appear directly in a chain's first folder the chain splits`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(pictures())
        open("Pictures")
        awaitUntil("the chain") { shows("Scans › Family") }
        rig.snapshot.value = pictures(2, extraPhotos = listOf(photoSummary(60, 13, "scan.jpg")))
        awaitUntil("the split") { shows("Scans") && !shows("Scans › Family") }
    }

    // ---- Hover text ----

    @Test
    fun `hovering over a folder tile shows its full place after about half a second`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        awaitUntil("the tile") { shows("Pictures") }
        mainClock.autoAdvance = false
        val tile = clickable("Pictures")
        tile.performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(250)
        assertFalse(shows(picturesPlace), "the hover text came too soon")
        mainClock.advanceTimeBy(500)
        awaitUntil("the hover text") { shows(picturesPlace) }
    }

    @Test
    fun `a chain tile's hover text is the place of its last folder`() = runDesktopComposeUiTest(1024, 640) {
        start(pictures())
        open("Pictures")
        awaitUntil("the chain") { shows("Scans › Family") }
        mainClock.autoAdvance = false
        clickable("Scans › Family").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(750)
        awaitUntil("the hover text") { shows("$picturesPlace\\Scans\\Family") }
    }

    // ---- Scrolling ----

    @Test
    fun `going into a level and back up returns to the same scroll position`() = runDesktopComposeUiTest(1024, 640) {
        val names = (10..49).map { "Folder $it" }
        start(libraryOf(1, names, photosPerFolder = 1))
        awaitUntil("the tiles") { shows("Folder 10") }
        fun y(name: String) = onAllNodes(hasText(name), useUnmergedTree = true)[0].fetchSemanticsNode().positionInRoot.y
        val firstBefore = y(names.first())
        // Wheel steps until the tiles have moved by about two rows of tiles.
        for (step in 1..40) {
            if (firstBefore - y(names.first()) >= 300f) break
            // The pointer must be over the grid for the wheel to reach it.
            onAllNodes(hasScrollToIndexAction())[0].performMouseInput { moveTo(center); scroll(1f) }
            waitForIdle()
        }
        assertTrue(firstBefore - y(names.first()) >= 300f, "the wheel did not scroll the tiles")
        // A tile wholly inside the grid after scrolling (its name low enough that its collage is below the top bar and
        // the path row): clicking a tile that sticks out above the grid scrolls it into view, which moves the grid.
        val target = names.first { y(it) in 330f..560f }
        val before = y(target)
        open(target)
        awaitUntil("inside the folder") { shows("Up to My photos") }
        open("Up to My photos")
        awaitUntil("the top level") { !shows("Up to", substring = true) && shows(target) }
        waitForIdle()
        assertEquals(before, y(target), "the tiles are not where they were")
    }

    // ---- Previews ----

    @Test
    fun `previews appear as a folder of thousands of photos is scrolled, and loads of cells scrolled away stop`() = runDesktopComposeUiTest(1024, 640) {
        val count = 3000
        val store = WatchedStore()
        start(libraryOf(1, listOf("Big"), photosPerFolder = count), store)
        open("Big")
        awaitUntil("cells waiting for previews") { store.waiting() > 0 }
        val onFirstScreen = store.waiting()

        onAllNodes(hasScrollToIndexAction())[0].performScrollToIndex(count)
        waitForIdle()
        // The cells now in view asked for their previews; those scrolled away stopped waiting.
        awaitUntil("the last photo's cell to ask for its preview") { PhotoId(count.toLong()) in store.asked }
        assertTrue(store.waiting() <= onFirstScreen * 2, "cells scrolled away still wait: ${store.waiting()} waiting, $onFirstScreen at first")
        assertEquals(0, redPixels(), "nothing is stored yet, so every cell is the grey block")

        // The scan stores every preview and says so: the cells in view fill in.
        val ids = (1..count).map { PhotoId(it.toLong()) }
        ids.forEach { store.putRed(it) }
        runBlocking { store.announce(ids.toSet()) }
        awaitUntil("previews in view") { redPixels() > 10 * 120 * 120 }
    }

    /** A preview store that records which previews were asked for and counts the cells waiting for one to be stored. */
    private class WatchedStore : ThumbnailStore {
        private val previews = ConcurrentHashMap<PhotoId, StoredPreview>()
        private val storedFlow = MutableSharedFlow<Set<PhotoId>>(extraBufferCapacity = 64)
        val asked: MutableSet<PhotoId> = ConcurrentHashMap.newKeySet()
        override val stored: SharedFlow<Set<PhotoId>> = storedFlow

        /** How many loads are waiting for the store to announce their preview. */
        fun waiting(): Int = storedFlow.subscriptionCount.value

        private val red by lazy { redJpeg() }

        fun putRed(id: PhotoId) {
            previews[id] = StoredPreview(id, LocationKey("key-${id.value}"), Fingerprint(1, 1), red)
        }

        suspend fun announce(ids: Set<PhotoId>) = storedFlow.emit(ids)

        override suspend fun get(id: PhotoId): StoredPreview? = previews[id].also { asked += id }
        override suspend fun put(preview: StoredPreview): SaveResult<Unit> = error("the screens never write previews")
        override suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit> = error("the screens never write previews")
        override suspend fun remove(ids: Collection<PhotoId>): SaveResult<Unit> = error("unused")
        override suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint> = emptyMap()
    }
}
