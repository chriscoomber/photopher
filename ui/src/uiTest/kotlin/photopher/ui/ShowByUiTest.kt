package photopher.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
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
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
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

/** Show by in the real window content: the choices, what each level of the groups shows, and moving about by date and camera. */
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
        awaitUntil("My photos") { onAllNodes(isSelectable()).fetchSemanticsNodes().size == 4 && shows("Show by:") }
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
    fun `Escape and the back button go up by date as they do by folder`() = runDesktopComposeUiTest(1024, 640) {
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

    @ParameterizedTest
    @EnumSource(LockKind::class, names = ["STARTUP_CHECK", "FOLDER_ADDED"])
    fun `during a lock the choices are greyed out with the one in force still marked, and new photos fall into its groups`(kind: LockKind) = runDesktopComposeUiTest(1024, 640) {
        val rig = start(ShowBy.DATE_TAKEN)
        mainClock.autoAdvance = false
        rig.lock.value = lockedAt(mainClock.currentTime, kind = kind).copy(folderName = "Pictures".takeIf { kind == LockKind.FOLDER_ADDED })
        awaitUntil("the lock") { shows("Please wait", substring = true) }
        for (text in listOf("Folder", "Date taken", "Camera", "All photos")) onNode(hasText(text).and(isSelectable())).assertIsNotEnabled()
        onNode(hasText("Date taken").and(isSelectable())).assertIsSelected()
        onNode(hasText("Camera").and(isSelectable())).performClick()
        assertFalse(shows("2023") || shows("4 photos so far"))
        val found = listOf(LocalDateTime.of(2023, 1, 1, 9, 0), LocalDateTime.of(2019, 7, 1, 9, 0))
        rig.snapshot.value = library(2, extra = found.mapIndexed { i, taken -> photoSummary(7L + i, 10, "new$i.jpg", taken) })
        awaitUntil("a new year, and one more in 2019") { shows("2023") && shows("4 photos so far") }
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

    /**
     * Five sets of three photos, each with photos of other sets just before or after its own in the overall order:
     * December 2019 (1, 4, 2), Canon EOS 450D (1, 2, 3), Canon with no model (5, 6, 7), no camera (8, 9, 10) and no
     * date (11, 12, 13).
     */
    private fun fiveSets(): LibrarySnapshot {
        val phone = Camera("Apple", "iPhone 12")
        val canonOnly = Camera("Canon", null)
        fun on(year: Int, month: Int, day: Int) = LocalDateTime.of(year, month, day, 9, 0)
        val photos = listOf(
            photoSummary(1, 10, "p1.jpg", on(2019, 12, 25), canon), photoSummary(4, 11, "p4.jpg", on(2019, 12, 24), phone),
            photoSummary(2, 10, "p2.jpg", on(2019, 12, 23), canon), photoSummary(3, 11, "p3.jpg", on(2019, 11, 30), canon),
            photoSummary(5, 10, "p5.jpg", on(2020, 1, 1), canonOnly), photoSummary(6, 11, "p6.jpg", on(2018, 5, 2), canonOnly),
            photoSummary(7, 10, "p7.jpg", on(2018, 5, 1), canonOnly), photoSummary(8, 10, "p8.jpg", on(2020, 2, 1)),
            photoSummary(9, 11, "p9.jpg", on(2018, 6, 1)), photoSummary(10, 10, "p10.jpg", on(2018, 4, 1)),
            photoSummary(11, 10, "u1.jpg", camera = phone), photoSummary(12, 10, "u2.jpg", camera = phone),
            photoSummary(13, 10, "u3.jpg", camera = phone),
        )
        return library().copy(photos = photos.associateBy { it.id })
    }

    /** One set the photo view steps through: the tiles to click to reach its level, and its photos in order. */
    enum class PhotoSet(val showBy: ShowBy, val enter: List<String>, val photos: List<Long>) {
        MONTH(ShowBy.DATE_TAKEN, listOf("2019", "December"), listOf(1, 4, 2)),
        MODEL(ShowBy.CAMERA, listOf("Canon", "Canon EOS 450D"), listOf(1, 2, 3)),
        DATE_NOT_KNOWN(ShowBy.DATE_TAKEN, emptyList(), listOf(11, 12, 13)),
        CAMERA_NOT_KNOWN(ShowBy.CAMERA, emptyList(), listOf(8, 9, 10)),
        MODEL_NOT_KNOWN(ShowBy.CAMERA, listOf("Canon"), listOf(5, 6, 7)),
    }

    @ParameterizedTest
    @EnumSource(PhotoSet::class)
    fun `the arrow keys, Next and Previous stay within the set the photo was opened from`(set: PhotoSet) = runDesktopComposeUiTest(1024, 640) {
        start(set.showBy, fiveSets())
        set.enter.forEach { open(it) }
        val back = "Back to ${set.enter.lastOrNull() ?: "My photos"}"
        fun button(text: String) = onNode(hasText(text).and(hasClickAction()))
        fun press(key: Key) {
            onRoot().performKeyInput { pressKey(key) }
            waitForIdle()
        }
        // The photo by its file name in the details, its place in the set, and which ends are greyed out.
        fun assertOn(position: Int) {
            val id = set.photos[position - 1]
            awaitUntil("photo $id of $set") { shows("IMG_$id.JPG") }
            assertTrue(shows("photo $position of 3"), "the place of photo $id")
            assertTrue(shows(back), back)
            if (position == 1) button("Previous").assertIsNotEnabled() else button("Previous").assertIsEnabled()
            if (position == 3) button("Next").assertIsNotEnabled() else button("Next").assertIsEnabled()
        }

        openPhoto(set.photos.first())
        assertOn(1)
        press(Key.DirectionLeft)
        assertOn(1)
        press(Key.DirectionRight)
        assertOn(2)
        button("Next").performClick()
        assertOn(3)
        press(Key.DirectionRight)
        button("Next").performClick()
        waitForIdle()
        assertOn(3)
        button("Previous").performClick()
        assertOn(2)
        press(Key.DirectionLeft)
        assertOn(1)
    }

    // ---- Up, the path and the scroll position ----

    /** Twenty years with a photo each, then sixty photos with no date: more than a window of both. */
    private fun longLibrary(): LibrarySnapshot {
        val dated = (2001..2020).map { photoSummary(it.toLong(), 10, "y$it.jpg", LocalDateTime.of(it, 12, 25, 9, 0)) }
        val undated = (1..60).map { photoSummary(it.toLong(), 10, "u%02d.jpg".format(it)) }
        return library().copy(photos = (dated + undated).associateBy { it.id })
    }

    /** Turns the wheel over the grid until one of [nodes] (its number, how to find it) is wholly in the grid's middle; gives its number. */
    private fun DesktopComposeUiTest.wheelTo(nodes: List<Pair<Long, SemanticsMatcher>>): Pair<Long, SemanticsMatcher> {
        val grid = onAllNodes(hasScrollToIndexAction())[0]
        repeat(200) {
            val room = grid.fetchSemanticsNode().boundsInRoot
            for (node in nodes) {
                val found = onAllNodes(node.second).fetchSemanticsNodes().singleOrNull() ?: continue
                val y = found.positionInRoot.y
                // Whole, so that clicking it doesn't scroll it into view.
                if (y >= room.top && y + found.size.height <= room.bottom) return node
            }
            grid.performMouseInput { moveTo(center); scroll(1f) }
            waitForIdle()
        }
        error("the wheel never brought any of them into view")
    }

    private fun DesktopComposeUiTest.topOf(node: SemanticsMatcher): Float = onNode(node).fetchSemanticsNode().positionInRoot.y

    @Test
    fun `going back from a loose photo returns to the same scroll position`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.DATE_TAKEN, longLibrary())
        val (id, tile) = wheelTo((25L..60L).map { it to hasTestTag("$PHOTO_TILE_TAG_PREFIX$it") })
        val before = topOf(tile)
        onNode(tile).performClick()
        awaitUntil("the photo view") { shows("IMG_$id.JPG") }
        onRoot().performKeyInput { pressKey(Key.Escape) }
        awaitUntil("the level again") { !shows("Back to", substring = true) && shows("Show by:") }
        waitForIdle()
        assertEquals(before, topOf(tile), "the photos are not where they were")
    }

    @Test
    fun `going up from a year returns to the same scroll position`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.DATE_TAKEN, longLibrary())
        val (year, tile) = wheelTo((2001L..2008L).map { it to hasText("$it").and(hasClickAction()) })
        val before = topOf(tile)
        open("$year")
        onNode(hasText("Up to My photos").and(hasClickAction())).performClick()
        awaitUntil("the top level") { !shows("Up to", substring = true) }
        waitForIdle()
        assertEquals(before, topOf(tile), "the tiles are not where they were")
    }

    @Test
    fun `Up goes up one level and a path part straight to its level, by date and by camera`() = runDesktopComposeUiTest(1024, 640) {
        start(ShowBy.DATE_TAKEN)
        fun press(text: String) {
            // Of the two My photos buttons the path's is the one furthest right.
            val nodes = onAllNodes(hasText(text).and(hasClickAction()))
            nodes[nodes.fetchSemanticsNodes().withIndex().maxBy { it.value.positionInRoot.x }.index].performClick()
            waitForIdle()
        }
        for ((choice, group, inner) in listOf(Triple("Date taken", "2019", "December"), Triple("Camera", "Canon", "Canon EOS 450D"))) {
            if (choice == "Camera") choose(choice)
            open(group)
            open(inner)
            press("Up to $group")
            awaitUntil("$group by Up") { shows("Up to My photos") && shows(inner) }
            open(inner)
            press(group)
            awaitUntil("$group by the path") { shows("Up to My photos") && shows(inner) }
            open(inner)
            press("My photos")
            awaitUntil("the top level by the path") { !shows("Up to", substring = true) && shows(group) }
            onNode(hasText(choice).and(isSelectable())).assertIsSelected()
        }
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
