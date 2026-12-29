package photopher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.album.AlbumId
import photopher.core.appearance.Appearance
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.photo.PhotoId
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.ui.app.PhotopherApp
import photopher.ui.kit.FULL_WINDOW_TAG
import photopher.ui.kit.PHOTO_TILE_TAG_PREFIX
import photopher.ui.kit.photoTileTag
import photopher.ui.shell.FOLDERS_TAG
import photopher.ui.shell.LEFT_OUT_TAG
import photopher.ui.shell.MY_PHOTOS_TAG
import photopher.ui.shell.SELECT_TAG
import photopher.ui.shell.SETTINGS_TAG
import photopher.ui.shell.STOP_SELECTING_TAG
import photopher.ui.shell.sideBarAlbumTag
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.Locale
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** All photos in one list, in the real window content: its headings and order, opening, coming back, selecting, new photos, and the scroll bar. */
@OptIn(ExperimentalTestApi::class)
class AllPhotosUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    // ---- Libraries: photo 1 is the first in the list, 2 the next, and so on ----

    private val place = "C:\\Users\\Mum\\Pictures"

    private fun libraryOf(photos: List<PhotoSummary>, version: Long = 1): LibrarySnapshot =
        snapshotOf(version, listOf(trackedFolder(1, place, "Pictures")), listOf(folderNode(10, place)), photos)

    /** [months] photos a month, going back from December 2025, then [undated] with no date. */
    private fun months(months: List<Int>, undated: Int = 0): LibrarySnapshot {
        var id = 0L
        val dated = months.flatMapIndexed { back, count ->
            val month = YearMonth.of(2025, 12).minusMonths(back.toLong())
            (1..count).map { photo(++id, month.atDay(28).atTime(23, 0).minusMinutes(it.toLong())) }
        }
        return libraryOf(dated + (1..undated).map { photo(++id, null) })
    }

    private fun photo(id: Long, taken: LocalDateTime?) = photoSummary(id, 10, "p%06d.jpg".format(id), taken)

    /** December 2025 with three photos, November with one, and December 2024 with two; then two with no date. */
    private fun small() = libraryOf(
        listOf(
            photo(1, LocalDateTime.of(2025, 12, 31, 9, 0)), photo(2, LocalDateTime.of(2025, 12, 2, 9, 0)), photo(3, LocalDateTime.of(2025, 12, 1, 9, 0)),
            photo(4, LocalDateTime.of(2025, 11, 5, 9, 0)),
            photo(5, LocalDateTime.of(2024, 12, 9, 9, 0)), photo(6, LocalDateTime.of(2024, 12, 8, 9, 0)),
            photo(7, null), photo(8, null),
        ),
    )

    // ---- Driving ----

    /** The size of the window content while a test resizes it; null: all of the test's own window. */
    private var windowSize by mutableStateOf<DpSize?>(null)

    private fun DesktopComposeUiTest.start(library: LibrarySnapshot, showBy: ShowBy = ShowBy.ALL_PHOTOS, scale: Float = 1f): Rig {
        val rig = Rig(snapshot = MutableStateFlow(library), showBy = showBy, explainFullWindow = false)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(scale)) {
                Box(windowSize?.let { Modifier.size(it) } ?: Modifier.fillMaxSize()) { PhotopherApp(rig.parts(startOnWelcome = false), Appearance.DEFAULT) }
            }
        }
        awaitUntil("My photos") { shows("Show by:") && onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
        later()
        return rig
    }

    private fun DesktopComposeUiTest.window() = onAllNodes(isRoot())[0]
    private fun DesktopComposeUiTest.grid() = onNode(hasScrollToIndexAction())
    private fun DesktopComposeUiTest.later() { mainClock.advanceTimeBy(600); waitForIdle() }
    private fun DesktopComposeUiTest.key(key: Key) { window().performKeyInput { pressKey(key) }; later() }
    private fun DesktopComposeUiTest.press(node: SemanticsMatcher) { onNode(node).performMouseInput { click() }; later() }
    private fun DesktopComposeUiTest.press(tag: String) = press(hasTestTag(tag))
    private fun DesktopComposeUiTest.choose(words: String) = press(hasText(words).and(isSelectable()))
    private fun DesktopComposeUiTest.isChosen(words: String) = onAllNodes(hasText(words).and(isSelected())).fetchSemanticsNodes().isNotEmpty()
    private fun tile(id: Long) = hasTestTag(photoTileTag(PhotoId(id)))
    private fun DesktopComposeUiTest.toTile(id: Long) = grid().performScrollToNode(tile(id)).let { waitForIdle(); onNode(tile(id)) }
    private fun DesktopComposeUiTest.toItem(item: Int) { grid().performScrollToIndex(item); waitForIdle() }

    /** Turns the wheel over the grid by [notches], so it stops between two rows as it does for a user. */
    private fun DesktopComposeUiTest.wheel(notches: Float) {
        grid().performMouseInput { moveTo(center); scroll(notches) }
        later()
    }

    private val photoTile = SemanticsMatcher("a photo tile") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(PHOTO_TILE_TAG_PREFIX) == true }

    /** The number of each photo in view, with its top measured from the grid's; in the order they are read. */
    private fun DesktopComposeUiTest.inView(): List<Pair<Long, Float>> {
        val room = grid().fetchSemanticsNode().boundsInRoot
        return onAllNodes(photoTile).fetchSemanticsNodes()
            .filter { it.positionInRoot.y + it.size.height > room.top && it.positionInRoot.y < room.bottom }
            .sortedWith(compareBy({ it.positionInRoot.y }, { it.positionInRoot.x }))
            .map { it.config[SemanticsProperties.TestTag].removePrefix(PHOTO_TILE_TAG_PREFIX).toLong() to it.positionInRoot.y - room.top }
    }

    /** The top of the first text starting with [words], measured from the window's. */
    private fun DesktopComposeUiTest.topOf(words: String): Float = onAllNodes(hasText(words), useUnmergedTree = true).fetchSemanticsNodes().first().positionInRoot.y

    private fun DesktopComposeUiTest.assertList() {
        assertTrue(isChosen("All photos"))
        assertFalse(shows("Up to", substring = true))
        assertEquals(1, onAllNodes(hasText("My photos").and(hasClickAction())).fetchSemanticsNodes().size, "only the side bar's is a button, the path's is plain")
    }

    // ---- The choice and the list ----

    @Test
    fun `All photos is the last choice, and pressing it inside a group shows the top of the list`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(small(), ShowBy.FOLDER)
        assertTrue(isChosen("Folder"))
        val choices = onAllNodes(isSelectable()).fetchSemanticsNodes().sortedBy { it.positionInRoot.x }.map { it.config[SemanticsProperties.Text].single().text }
        assertEquals(listOf("Folder", "Date taken", "Camera", "All photos"), choices)
        press(hasText("Pictures").and(hasClickAction()))
        assertTrue(shows("Up to My photos"))
        choose("All photos")
        assertList()
        assertTrue(shows("December 2025"))
        assertEquals(1L, inView().first().first)
        assertEquals(ShowBy.ALL_PHOTOS, rig.settingsFile.content.showBy)
        choose("Folder")
        assertTrue(shows("Pictures") && !shows("December 2025"))
    }

    @Test
    fun `it is there on the empty states, and there stays the empty state`() = runDesktopComposeUiTest(1024, 640) {
        val rig = Rig(snapshot = MutableStateFlow(snapshotOf(1)))
        showApp(rig, startOnWelcome = false)
        awaitUntil("the empty state") { shows("No photos yet.") }
        choose("All photos")
        assertTrue(shows("No photos yet.") && isChosen("All photos"))
    }

    @Test
    fun `every photo is there once, each month under one heading, and the undated ones last with the reason`() = runDesktopComposeUiTest(1024, 900) {
        start(small())
        assertEquals((1L..8L).toList(), inView().map { it.first })
        val tops = listOf("December 2025", "November 2025", "December 2024", "Date not known", "These photos don't have the date they were taken saved in them.").map { topOf(it) }
        assertEquals(tops.sorted(), tops)
        // Under its own heading and over the next, on a new row.
        val gridTop = grid().fetchSemanticsNode().positionInRoot.y
        val rows = inView().groupBy({ it.second + gridTop }, { it.first }).toList()
        assertEquals(listOf(listOf(1L, 2L, 3L), listOf(4L), listOf(5L, 6L), listOf(7L, 8L)), rows.map { it.second })
        rows.forEachIndexed { index, (top, _) -> assertTrue(tops[index] < top && (index == 3 || top < tops[index + 1]), "row $index") }
        assertFalse(shows("Photos taken in", substring = true) || shows("Photos in this folder"))
    }

    @Test
    fun `pressing it again, a heading, Escape and the back button do nothing`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(months(List(40) { 7 }, undated = 9))
        wheel(6f)
        val before = inView()
        choose("All photos")
        assertEquals(before, inView())
        key(Key.Escape)
        window().performMouseInput { click(position = center, button = MouseButton(3)) }
        later()
        val gridRoom = grid().fetchSemanticsNode().boundsInRoot
        val heading = onAllNodes(hasText("2025", substring = true), useUnmergedTree = true).fetchSemanticsNodes().first { it.boundsInRoot.center in gridRoom }
        window().performMouseInput { click(heading.boundsInRoot.center) }
        later()
        assertEquals(before, inView())
        assertList()
        assertEquals(ShowBy.ALL_PHOTOS, rig.settingsFile.content.showBy)
    }

    // ---- Opening photos and coming back ----

    /** The photo view stands at photo [id], number [id] of [all], with the ends greyed out. */
    private fun DesktopComposeUiTest.assertOpen(id: Long, all: Int) {
        awaitUntil("photo $id") { shows("IMG_$id.JPG") }
        assertTrue(shows("photo $id of $all"), "photo $id of $all")
        val previous = onNode(hasText("Previous").and(hasClickAction()))
        val next = onNode(hasText("Next").and(hasClickAction()))
        if (id == 1L) previous.assertIsNotEnabled() else previous.assertIsEnabled()
        if (id == all.toLong()) next.assertIsNotEnabled() else next.assertIsEnabled()
    }

    @Test
    fun `the photo view and full window mode step through the whole list, over the months and into the undated photos`() = runDesktopComposeUiTest(1024, 640) {
        start(small())
        openPhotoTile(1)
        assertTrue(shows("Back to My photos"))
        for (id in 1L..8L) { assertOpen(id, 8); key(Key.DirectionRight) }
        assertOpen(8, 8)
        showInFullWindow()
        key(Key.DirectionRight)
        assertTrue(shows("This is the last photo."), "the notice at the end")
        repeat(7) { key(Key.DirectionLeft) }
        assertFalse(shows("This is the first photo."))
        key(Key.DirectionLeft)
        assertTrue(shows("This is the first photo."), "the notice at the start")
        key(Key.Escape)
        assertFalse(isThere(FULL_WINDOW_TAG))
        assertOpen(1, 8)
    }

    @Test
    fun `deep in a list of 10,000, Back and every other place come back to the same scroll position`() = runDesktopComposeUiTest(1024, 640) {
        start(months(uneven(9_800), undated = 200).with(album(1, "Holiday", 1, 2)))
        toItem(7_000)
        wheel(3f)
        val before = inView()
        assertTrue(before.first().first > 6_000)
        val opened = before[before.size / 2].first
        press(tile(opened))
        awaitUntil("the photo view") { shows("photo ${"%,d".format(opened)} of 10,000") }
        press(hasText("Back to My photos").and(hasClickAction()))
        awaitUntil("the list") { shows("Show by:") }
        assertEquals(before, inView(), "after Back")
        for (tag in listOf(sideBarAlbumTag(AlbumId(1)), FOLDERS_TAG, SETTINGS_TAG, LEFT_OUT_TAG)) {
            press(tag)
            assertFalse(shows("Show by:"), tag)
            press(MY_PHOTOS_TAG)
            assertEquals(before, inView(), "after $tag")
        }
    }

    // ---- The next start, and photos arriving ----

    @Test
    fun `at the next start the list shows from its top, also under the startup check, and Show them goes to the folder`() = runDesktopComposeUiTest(1024, 640) {
        val library = months(List(30) { 9 })
        val rig = Rig(snapshot = MutableStateFlow(snapshotOf(0)), showBy = ShowBy.ALL_PHOTOS)
        mainClock.autoAdvance = false
        rig.lock.value = lockedAt(mainClock.currentTime, kind = LockKind.STARTUP_CHECK)
        showApp(rig, startOnWelcome = false)
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertFalse(isChosen("Folder"))
        rig.snapshot.value = library
        awaitUntil("the list") { shows("December 2025") }
        assertTrue(isChosen("All photos") && inView().first().first == 1L)
        rig.snapshot.value = library.copy(version = 2, photos = library.photos + (999L..1000L).associate { PhotoId(it) to photo(it, LocalDateTime.of(2026, 2, 1, 9, 0)) })
        awaitUntil("the photo found") { shows("February 2026") }
        assertEquals(listOf(999L, 1000L), inView().take(2).map { it.first })
        rig.lock.value = LockState.Idle
        mainClock.autoAdvance = true
        later()
        raiseFolderAdded(rig, "Pictures", 270, folder = 1)
        press(hasText("Show them").and(hasClickAction()))
        awaitUntil("the folder") { shows("Up to My photos") && shows("Photos in this folder") }
        assertTrue(isChosen("Folder"))
        assertEquals(ShowBy.FOLDER, rig.settingsFile.content.showBy)
    }

    @ParameterizedTest
    @ValueSource(ints = [1, 30, 2_500])
    fun `while a folder is added, she stays at the top there, and further down what she looks at stays put`(arriving: Int) = runDesktopComposeUiTest(1024, 640) {
        val library = months(List(60) { 20 }, undated = 30)
        val rig = start(library)
        // Newer than all, among the first months, and with no date: with new headings and more photos under old ones.
        val taken = List(arriving) { if (it % 3 == 0) LocalDateTime.of(2026, 1 + it % 7, 3, 9, 0) else LocalDateTime.of(2025, 10 + it % 3, 28, 23, 30).minusMinutes(it.toLong()) }
        val found = taken.mapIndexed { index, date -> photo(50_000L + index, date) } + photo(90_000, null)
        fun with(version: Long, photos: List<PhotoSummary>) = library.copy(version = version, photos = library.photos + photos.associateBy { it.id })
        mainClock.autoAdvance = false
        rig.lock.value = lockedAt(mainClock.currentTime, kind = LockKind.FOLDER_ADDED).copy(folderName = "Phone")
        awaitUntil("the lock") { shows("Please wait", substring = true) }
        rig.snapshot.value = with(2, found)
        awaitUntil("the new photos at the top") { shows("2026", substring = true) }
        assertTrue(inView().first().first >= 50_000)
        rig.lock.value = LockState.Idle
        awaitUntil("the lock to end") { !shows("Please wait", substring = true) }
        mainClock.autoAdvance = true
        rig.snapshot.value = with(3, emptyList())
        awaitUntil("the old list") { !shows("2026", substring = true) }
        later()
        toTile(500)
        wheel(1f)
        val before = inView()
        rig.snapshot.value = with(4, found)
        later()
        // Whole rows are the same in this month, so every photo in view is where it was.
        assertEquals(before, inView())
        toItem(0)
        assertTrue(inView().first().first >= 50_000, "they are above")
    }

    @Test
    fun `Not a photo on a month's only photo takes its heading away too`() = runDesktopComposeUiTest(1024, 900) {
        start(small())
        assertTrue(shows("November 2025"))
        openPhotoTile(4)
        press(hasText("Not a photo").and(hasClickAction()))
        awaitUntil("the next photo") { shows("IMG_5.JPG") && shows("photo 4 of 7") }
        press(hasText("Back to My photos").and(hasClickAction()))
        assertTrue(shows("December 2025") && shows("December 2024"))
        assertFalse(shows("November 2025"))
        assertEquals(listOf(1L, 2, 3, 5, 6, 7, 8), inView().map { it.first })
    }

    // ---- Selecting ----

    private fun DesktopComposeUiTest.isTicked(id: Long): Boolean? =
        toTile(id).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState)?.let { it == ToggleableState.On }

    @Test
    fun `photos ticked in the list are ticked in their folder, month and album, and the other way round`() = runDesktopComposeUiTest(1024, 640) {
        start(small().with(album(1, "Holiday", 1, 4, 5)))
        press(SELECT_TAG)
        for (id in listOf(1L, 5L, 7L)) { toTile(id); press(tile(id)) }
        assertTrue(shows("3 photos selected"))
        choose("Folder")
        press(hasText("Pictures").and(hasClickAction()))
        assertEquals(listOf(1L, 5L, 7L), (1L..8L).filter { isTicked(it) == true })
        toTile(8)
        press(tile(8))
        press(sideBarAlbumTag(AlbumId(1)))
        assertEquals(listOf(true, false, true), listOf(1L, 4L, 5L).map { isTicked(it) })
        toTile(4)
        press(tile(4))
        press(MY_PHOTOS_TAG)
        choose("Date taken")
        press(hasText("2025").and(hasClickAction()))
        press(hasText("December").and(hasClickAction()))
        assertEquals(listOf(1L), (1L..3L).filter { isTicked(it) == true })
        toTile(2)
        press(tile(2))
        choose("All photos")
        assertTrue(shows("6 photos selected"))
        assertEquals(listOf(1L, 2, 4, 5, 7, 8), (1L..8L).filter { isTicked(it) == true })
        assertFalse(shows(" of ", substring = true), "headings show no counts")
    }

    @Test
    fun `starting and stopping keep the scroll position, and quick ticks and double-clicks count as elsewhere`() = runDesktopComposeUiTest(1024, 640) {
        start(months(List(50) { 9 }, undated = 40))
        for (item in listOf(250, 539)) {
            toItem(item)
            wheel(if (item == 250) 1f else 50f)
            val before = inView().first()
            press(SELECT_TAG)
            assertEquals(before, inView().first(), "started")
            val (one, other) = inView().filter { it.second > 0 }.map { it.first }
            onNode(tile(one)).performMouseInput { doubleClick() }
            later()
            assertTrue(shows("1 photo selected"), "a double-click ticks once")
            onNode(tile(other)).performMouseInput { click() }
            mainClock.advanceTimeBy(80)
            onNode(tile(one)).performMouseInput { click() }
            later()
            assertTrue(shows("1 photo selected"), "one more, and the first unticked")
            assertEquals(ToggleableState.On, onNode(tile(other)).fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
            press(STOP_SELECTING_TAG)
            assertEquals(before, inView().first(), "stopped")
        }
    }

    // ---- The scroll bar ----

    /** Months as people have them: many with a few photos, some with hundreds; [total] in all. */
    private fun uneven(total: Int): List<Int> {
        val random = Random(7)
        val counts = mutableListOf<Int>()
        while (counts.sum() < total) {
            val count = when (random.nextInt(10)) { in 0..2 -> random.nextInt(1, 6); in 3..6 -> random.nextInt(10, 90); in 7..8 -> random.nextInt(100, 300); else -> random.nextInt(500, 1_100) }
            counts += count.coerceAtMost(total - counts.sum())
        }
        return counts
    }

    /** Libraries of 10,000 photos: ordinary uneven months, and the hardest for a scroll bar, 600 months of one photo each. */
    enum class Months { UNEVEN, SINGLE_PHOTOS }

    private fun tenThousand(kind: Months) = when (kind) {
        Months.UNEVEN -> months(uneven(9_800), undated = 200)
        Months.SINGLE_PHOTOS -> months(List(600) { 1 } + uneven(9_200), undated = 200)
    }

    @ParameterizedTest
    @CsvSource("UNEVEN,1280,800", "UNEVEN,1024,640", "SINGLE_PHOTOS,1280,800", "SINGLE_PHOTOS,1024,640")
    fun `dragging the scroll bar through 10,000 photos stays under the pointer and reaches both ends`(kind: Months, width: Int, height: Int) =
        runDesktopComposeUiTest(width, height) {
            start(tenThousand(kind))
            val drag = ScrollBarDrag(this)
            for (step in listOf(2f, 37f)) {
                drag.toEnd(down = true, step, slack = 1.5f)
                assertEquals(10_000L, inView().last().first, "the last photo, in steps of $step")
                drag.toEnd(down = false, step, slack = 1.5f)
                assertEquals(1L, inView().first().first, "the first photo, in steps of $step")
                assertTrue(shows("December 2025"))
            }
        }

    @Test
    fun `the scroll bar works the same while selecting and after the window is resized`() = runDesktopComposeUiTest(1280, 800) {
        start(tenThousand(Months.UNEVEN))
        val drag = ScrollBarDrag(this)
        press(SELECT_TAG)
        drag.toEnd(down = true, step = 11f, slack = 1.5f)
        assertEquals(10_000L, inView().last().first)
        drag.toEnd(down = false, step = 11f, slack = 1.5f)
        press(STOP_SELECTING_TAG)
        toItem(5_000)
        val first = inView().first().first
        windowSize = DpSize(1024.dp, 640.dp)
        later()
        assertTrue(inView().any { it.first == first }, "photo $first is still in view after resizing")
        drag.toEnd(down = true, step = 11f, slack = 1.5f)
        assertEquals(10_000L, inView().last().first)
        drag.toEnd(down = false, step = 11f, slack = 1.5f)
        assertEquals(1L, inView().first().first)
    }

    @ParameterizedTest
    @ValueSource(floats = [1.25f, 1.5f, 2f])
    fun `at other display scalings the bar stays under the pointer and reaches both ends`(scale: Float) = runDesktopComposeUiTest((1024 * scale).toInt(), (640 * scale).toInt()) {
        start(tenThousand(Months.UNEVEN), scale = scale)
        val drag = ScrollBarDrag(this)
        drag.toEnd(down = true, step = 13f, slack = 2f)
        assertEquals(10_000L, inView().last().first)
        drag.toEnd(down = false, step = 13f, slack = 2f)
        assertEquals(1L, inView().first().first)
    }

    @Test
    fun `scrolling and ticking draw no heading or photo in view again, and work nothing out again`() = runDesktopComposeUiTest(1024, 640) {
        start(tenThousand(Months.UNEVEN))
        toItem(3_000)
        press(SELECT_TAG)
        val ids = inView().map { it.first }
        // Under the pointer already, so the looks of hovering are not counted.
        onNode(tile(ids[8])).performMouseInput { moveTo(center) }
        later()
        val drawn = compositionsDuring {
            onNode(tile(ids[8])).performMouseInput { press(); release() }
            waitForIdle()
            grid().performMouseInput { scroll(0.2f) }
            waitForIdle()
        }
        assertEquals(1, drawn.count { it.contains(".PhotoTile ") }, "photo tiles drawn again")
        assertEquals(0, drawn.count { name -> listOf(".KitHeadedGrid ", ".MonthsGrid ", ".LevelGrid ", ".MyPhotosScreen ", ".SectionHeading ").any { it in name } }, "$drawn")
    }
}
