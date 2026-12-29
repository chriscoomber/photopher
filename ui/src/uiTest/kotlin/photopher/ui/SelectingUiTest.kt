package photopher.ui

import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.appearance.Appearance
import photopher.core.grouping.GroupKey
import photopher.core.grouping.GroupTile
import photopher.core.photo.PhotoId
import photopher.ui.albums.DIALOG_NEW_ALBUM_TAG
import photopher.ui.albums.albumChoiceTag
import photopher.ui.browse.GroupCell
import photopher.ui.browse.SkiaPreviewDecoder
import photopher.ui.browse.ThumbCache
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.NAME_BOX_TAG
import photopher.ui.kit.PHOTO_TILE_TAG_PREFIX
import photopher.ui.kit.SELECTION_BAR_TAG
import photopher.ui.kit.TOP_BAR_TAG
import photopher.ui.kit.TileFlow
import photopher.ui.kit.photoTileTag
import photopher.ui.shell.ADD_FOLDER_TAG
import photopher.ui.shell.ADD_SELECTION_TAG
import photopher.ui.shell.LEFT_OUT_TAG
import photopher.ui.shell.MY_PHOTOS_TAG
import photopher.ui.shell.NEW_ALBUM_TAG
import photopher.ui.shell.SELECT_TAG
import photopher.ui.shell.STOP_SELECTING_TAG
import photopher.ui.shell.SameSpotGuard
import photopher.ui.shell.sideBarAlbumTag
import photopher.ui.theme.PhotopherTheme

/** Selecting photos and adding them to an album, on the whole window. */
@OptIn(ExperimentalTestApi::class)
class SelectingUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val pictures = "C:\\Pictures"

    /** Pictures with photos 1 to 90, taken in 2019, and a sub-folder Trip with 201 to 212; two images left out; and [albums]. */
    private fun rig(vararg albums: Album) = Rig(
        snapshot = MutableStateFlow(
            snapshotOf(
                1, listOf(trackedFolder(1, pictures, "Pictures")), listOf(folderNode(10, pictures), folderNode(20, "$pictures\\Trip", parent = 10)),
                (1L..90L).map { photoSummary(it, 10, "IMG_${100 + it}.JPG", taken(it)) } + (201L..212L).map { photoSummary(it, 20, "T$it.JPG", taken(it)) },
                leftOut = 2,
            ).with(*albums),
        ),
    )

    private fun taken(id: Long) = LocalDateTime.of(2019, 9, 1, 8, 0).plusMinutes(id)

    private fun DesktopComposeUiTest.start(rig: Rig): Rig = rig.also {
        showApp(it, startOnWelcome = false)
        awaitUntil("the tiles") { shows("Pictures") }
    }

    /** The window itself, also while hover text is up, which has a root of its own. */
    private fun DesktopComposeUiTest.window() = onAllNodes(isRoot())[0]

    private fun DesktopComposeUiTest.count(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().size
    private fun DesktopComposeUiTest.there(tag: String) = count(hasTestTag(tag)) > 0
    private fun DesktopComposeUiTest.selecting() = there(SELECTION_BAR_TAG).also { assertEquals(!it, there(TOP_BAR_TAG)) }

    /** Long enough that the next press is one of its own. */
    private fun DesktopComposeUiTest.later() { mainClock.advanceTimeBy(600); waitForIdle() }

    private fun DesktopComposeUiTest.click(tag: String) { onNode(hasTestTag(tag)).performMouseInput { click() }; later() }
    private fun DesktopComposeUiTest.key(key: Key) { window().performKeyInput { pressKey(key) }; later() }

    private fun DesktopComposeUiTest.press(words: String, inside: String) {
        onNode(hasText(words).and(hasClickAction()).and(hasAnyAncestor(hasTestTag(inside)))).performMouseInput { click() }
        later()
    }

    private fun DesktopComposeUiTest.enter(group: String, part: String = "Photos in this folder") {
        onNode(hasText(group).and(hasClickAction())).performMouseInput { click() }
        awaitUntil("the photos of $group") { shows(part, substring = true) }
        later()
    }

    private fun tile(id: Long) = hasTestTag(photoTileTag(PhotoId(id)))

    private fun DesktopComposeUiTest.toTile(id: Long) = onNode(hasScrollToIndexAction()).performScrollToNode(tile(id)).let { onNode(tile(id)) }

    private fun DesktopComposeUiTest.clickPhotos(vararg ids: Long) = ids.forEach { toTile(it).performMouseInput { click() }; later() }

    /** Whether photo [id] is ticked; null when its tile has no tick box. */
    private fun DesktopComposeUiTest.ticked(id: Long): Boolean? =
        toTile(id).fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.ToggleableState) { null }?.let { it == ToggleableState.On }

    private fun DesktopComposeUiTest.assertSelected(words: String) = assertTrue(shows("$words selected"), "$words selected")

    private val anyPhotoTile =
        SemanticsMatcher("a photo tile") { it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith(PHOTO_TILE_TAG_PREFIX) == true }

    /** Every photo tile in view, with its top; the grid also holds some just out of view. */
    private fun DesktopComposeUiTest.tilesInView() = onAllNodes(anyPhotoTile).fetchSemanticsNodes().filter { it.boundsInRoot.height > 0f }.associate { it.config[SemanticsProperties.TestTag] to it.positionInRoot.y }

    // ---- Starting, ticking and moving about ----

    @Test
    fun `Select brings the selection bar, and clicks tick and untick instead of opening`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        enter("Pictures")
        assertEquals(null, ticked(1))
        click(SELECT_TAG)
        assertTrue(selecting())
        assertSelected("0 photos")
        assertTrue(shows("Click photos to select or unselect them. You can go into other groups and albums and keep selecting."))
        onNode(hasTestTag(ADD_SELECTION_TAG)).assertIsNotEnabled()
        clickPhotos(1)
        assertSelected("1 photo")
        clickPhotos(2, 3)
        assertSelected("3 photos")
        onNode(hasTestTag(ADD_SELECTION_TAG)).assertIsEnabled()
        clickPhotos(2)
        assertSelected("2 photos")
        assertEquals(listOf(true, false, true), listOf(1L, 2L, 3L).map { ticked(it) })
    }

    @Test
    fun `a long-click starts with that photo ticked, and letting go doesn't untick it`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        enter("Pictures")
        toTile(3).performMouseInput { longClick() }
        later()
        assertTrue(selecting())
        assertEquals(true, ticked(3))
        assertSelected("1 photo")
        // A slow click counts like any other while selecting.
        toTile(4).performMouseInput { longClick() }
        later()
        assertSelected("2 photos")
    }

    @Test
    fun `the selection is kept through folders, dates and albums, and a photo counts once`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(album(1, "Holiday", 1, 2, 3)))
        enter("Pictures")
        click(SELECT_TAG)
        clickPhotos(1, 5)
        toTop()
        enter("Trip")
        clickPhotos(201)
        assertSelected("3 photos")
        onNode(hasText("Date taken").and(hasClickAction())).performMouseInput { click() }
        awaitUntil("the years") { shows("2019") }
        later()
        enter("2019", "September")
        enter("September", "Photos taken in")
        assertEquals(listOf(true, true, true, false), listOf(1L, 5L, 201L, 2L).map { ticked(it) })
        click(sideBarAlbumTag(AlbumId(1)))
        awaitUntil("the album") { shows("Album: Holiday") }
        later()
        assertTrue(selecting())
        assertFalse(shows("Rename album") || shows("Delete album"))
        assertEquals(listOf(true, false), listOf(1L, 2L).map { ticked(it) })
        clickPhotos(2)
        assertSelected("4 photos")
        click(MY_PHOTOS_TAG)
        assertSelected("4 photos")
    }

    private fun DesktopComposeUiTest.toTop() { onNode(hasScrollToIndexAction()).performScrollToIndex(0); waitForIdle() }

    @Test
    fun `Show by moves under the path as a whole when it doesn't fit beside it, on one line`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        enter("Pictures")
        click(SELECT_TAG)
        val choices = listOf("Folder", "Date taken", "Camera").map { onNode(hasText(it).and(hasClickAction())).fetchSemanticsNode().boundsInRoot }
        assertEquals(1, choices.map { it.top to it.bottom }.distinct().size, "one row, none squeezed")
        assertTrue(choices.last().right > 1000f, "at the right end")
    }

    @Test
    fun `ticking one photo draws only its own tile again`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        enter("Pictures")
        click(SELECT_TAG)
        clickPhotos(1)
        // Under the pointer already, so the looks of hovering are not counted.
        onNode(tile(2)).performMouseInput { moveTo(center) }
        later()
        val drawn = drawnDuring { onNode(tile(2)).performMouseInput { press() }; waitForIdle(); onNode(tile(2)).performMouseInput { release() }; waitForIdle() }
        assertEquals(1, drawn.count { it.contains(".PhotoTile ") }, "tiles drawn again")
        assertEquals(0, drawn.count { it.contains(".LevelGrid ") || it.contains(".MyPhotosScreen ") || it.contains(".SideBar ") }, "frames drawn again")
    }

    /** The names of the composables that ran during [body]. */
    @OptIn(InternalComposeTracingApi::class)
    private fun drawnDuring(body: () -> Unit): List<String> {
        val names = java.util.Collections.synchronizedList(mutableListOf<String>())
        var on = true
        Composer.setTracer(object : CompositionTracer {
            override fun isTraceInProgress() = on
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) { names += info }
            override fun traceEventEnd() = Unit
        })
        try { body() } finally { on = false }
        return names.toList()
    }

    // ---- Double-clicks and quick clicks ----

    @Test
    fun `a double-click on a photo ticks it once, and quick clicks on different photos all count`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        enter("Pictures")
        click(SELECT_TAG)
        toTile(1).performMouseInput { doubleClick() }
        later()
        assertSelected("1 photo")
        for (id in listOf(2L, 3L, 4L)) onNode(tile(id)).performMouseInput { click() }
        waitForIdle()
        assertSelected("4 photos")
    }

    @Test
    fun `a double-click on a ticked photo leaves it unticked`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        enter("Pictures")
        click(SELECT_TAG)
        clickPhotos(1, 2)
        val at = onNode(tile(1)).fetchSemanticsNode().boundsInRoot.center
        pressAt(at)
        waitForIdle()
        pressAt(at)
        later()
        assertEquals(false, ticked(1))
        assertSelected("1 photo")
    }

    @Test
    fun `after a quick scroll, a click at the same spot on another photo counts too`() {
        for (wheel in listOf(true, false)) for (inAlbum in listOf(false, true)) runDesktopComposeUiTest(1024, 640) {
            start(rig(album(1, "All", *(1L..90L).toList().toLongArray())))
            if (inAlbum) click(sideBarAlbumTag(AlbumId(1))) else enter("Pictures")
            awaitUntil("the photos") { onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
            click(SELECT_TAG)
            toTile(45)
            later()
            val first = middleTile()
            val at = onNode(hasTestTag(first)).fetchSemanticsNode().boundsInRoot.center
            val clock = mainClock.currentTime
            pressAt(at)
            // By the wheel, or as the keyboard and the scroll bar do it: with no press or wheel event of its own at this spot.
            if (wheel) window().performMouseInput { moveTo(at); scroll(12f) } else onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            mainClock.advanceTimeBy(200)
            assertTrue(tilesInView().none { it.key == first } || onNode(hasTestTag(first)).fetchSemanticsNode().boundsInRoot.let { at !in it }, "the photos moved")
            val now = onAllNodes(anyPhotoTile).fetchSemanticsNodes().firstOrNull { at in it.boundsInRoot }
            pressAt(at)
            assertTrue(mainClock.currentTime - clock < 500, "quick enough to be a double-click")
            later()
            assertSelected(if (now != null) "2 photos" else "1 photo")
            assertTrue(now != null || !wheel, "a photo came under the pointer")
        }
    }

    @Test
    fun `quick clicks on the scroll bar at one spot all scroll while selecting`() {
        for (inAlbum in listOf(false, true)) runDesktopComposeUiTest(1024, 640) {
            start(rig(album(1, "All", *(1L..90L).toList().toLongArray())))
            if (inAlbum) click(sideBarAlbumTag(AlbumId(1))) else enter("Pictures")
            click(SELECT_TAG)
            // The photos go down from 90: the last one in view tells how far it has scrolled.
            val lastInView = (1..3).map {
                pressAt(Offset(1018f, 630f))
                mainClock.advanceTimeBy(100)
                tilesInView().keys.minOf { it.removePrefix(PHOTO_TILE_TAG_PREFIX).toInt() }
            }
            assertEquals(3, lastInView.distinct().size, "album $inAlbum: $lastInView")
        }
    }

    @Test
    fun `a double-click on a group while selecting opens it and ticks nothing in it`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        click(SELECT_TAG)
        // Over the group, and where a photo comes when it has opened.
        val at = onNode(hasText("Pictures").and(hasClickAction()).and(hasAnyAncestor(hasScrollToIndexAction()))).fetchSemanticsNode().boundsInRoot.center
        pressAt(at)
        awaitUntil("the photos") { shows("Photos in this folder") }
        waitForIdle()
        pressAt(at)
        later()
        assertSelected("0 photos")
        assertTrue(shows("Photos in this folder"))
    }

    private fun DesktopComposeUiTest.pressAt(at: Offset) = window().performMouseInput { click(at) }

    @Test
    fun `a double-click on Select or Stop selecting counts once`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        enter("Pictures")
        doubleClickOn(SELECT_TAG)
        assertTrue(selecting())
        assertSelected("0 photos")
        assertFalse(there(DIALOG_TAG))
        clickPhotos(1, 2)
        doubleClickOn(STOP_SELECTING_TAG)
        assertFalse(selecting())
        assertFalse(there(DIALOG_TAG))
        assertFalse(there(MESSAGE_BAR_TAG))
    }

    /** Two clicks at one spot, with the screen drawn in between as it is in the real window. */
    private fun DesktopComposeUiTest.doubleClickOn(tag: String) {
        val at = onNode(hasTestTag(tag)).fetchSemanticsNode().boundsInRoot.center
        pressAt(at)
        waitForIdle()
        pressAt(at)
        later()
    }

    @Test
    fun `right after Select the first photo clicked counts`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        enter("Pictures")
        // In the middle of the window, so the taller bar doesn't push it out of view.
        toTile(40)
        val photo = middleTile()
        onNode(hasTestTag(SELECT_TAG)).performMouseInput { click() }
        waitForIdle()
        onNode(hasTestTag(photo)).performMouseInput { click() }
        waitForIdle()
        assertSelected("1 photo")
    }

    // ---- What is there while selecting ----

    @Test
    fun `what has no selecting is greyed out with a line that says so, and Add a folder is gone until she stops`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        assertFalse(shows("Not available while selecting"))
        click(SELECT_TAG)
        for (tag in listOf(NEW_ALBUM_TAG, LEFT_OUT_TAG)) onNode(hasTestTag(tag)).assertIsNotEnabled()
        onNode(hasTestTag(MY_PHOTOS_TAG)).assertIsEnabled()
        assertFalse(shows("Add a folder"))
        assertTrue(shows("Not available while selecting") && shows("2 images left out"))
        click(STOP_SELECTING_TAG)
        for (tag in listOf(NEW_ALBUM_TAG, LEFT_OUT_TAG, ADD_FOLDER_TAG)) onNode(hasTestTag(tag)).assertIsEnabled()
        assertFalse(shows("Not available while selecting"))
    }

    @Test
    fun `where there are no photos, adding a folder is gone too, and Check them waits until she stops`() {
        val none = snapshotOf(1, leftOut = 0)
        val noneFound = snapshotOf(1, listOf(trackedFolder(1, pictures, "Pictures")), listOf(folderNode(10, pictures)), leftOut = 3)
        for ((library, words) in listOf(none to "Add a folder", noneFound to "Add another folder")) runDesktopComposeUiTest(1024, 640) {
            showApp(Rig(snapshot = MutableStateFlow(library)), startOnWelcome = false)
            awaitUntil("the empty state") { shows(words) }
            click(SELECT_TAG)
            assertFalse(shows("Add a folder") || shows("Add another folder"))
            if (library === noneFound) onNode(hasText("Check them").and(hasClickAction())).assertIsNotEnabled()
            click(STOP_SELECTING_TAG)
            assertTrue(shows(words))
        }
    }

    @Test
    fun `Check them in a message waits until she stops`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig())
        raiseFolderAdded(rig, "Scans", photos = 0, leftOut = 3)
        click(SELECT_TAG)
        onNode(hasText("Check them").and(hasClickAction())).assertIsNotEnabled()
        click(STOP_SELECTING_TAG)
        onNode(hasText("Check them").and(hasClickAction())).assertIsEnabled()
    }

    // ---- How many are selected in each group ----

    private fun group(name: String) = hasText(name).and(hasClickAction()).and(hasAnyAncestor(hasScrollToIndexAction()))

    /** Whether the tile of [name] says [words] under its name. */
    private fun DesktopComposeUiTest.assertGroupSays(name: String, words: String) {
        awaitUntil("$name: $words") { count(group(name).and(hasText(words))) == 1 }
    }

    @Test
    fun `a group says how many of its photos are selected, sub-groups included, however they are shown`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        enter("Pictures")
        click(SELECT_TAG)
        clickPhotos(1)
        toTop()
        assertGroupSays("Trip", "12 photos")
        enter("Trip")
        clickPhotos(201, 202)
        press("Up to Pictures")
        assertGroupSays("Trip", "2 of 12 selected")
        press("Up to My photos")
        assertGroupSays("Pictures", "3 of 102 selected")
        press("Date taken")
        assertGroupSays("2019", "3 of 102 selected")
        press("2019")
        assertGroupSays("September", "3 of 102 selected")
        click(STOP_SELECTING_TAG)
        assertGroupSays("September", "102 photos")
    }

    @Test
    fun `a tick on the same screen changes the groups that hold the photo and draws no other tile again`() = runDesktopComposeUiTest(1024, 640) {
        // Two years, and the photo ticked is loose beside them but in neither; then an album photo changes one year from elsewhere.
        val rig = start(rig(album(1, "Holiday", 1, 2)))
        rig.snapshot.update { library ->
            library.copy(version = 2, photos = library.photos.mapValues { (id, photo) -> if (id.value > 200) photo.copy(takenAt = taken(1).plusYears(1)) else photo })
        }
        press("Date taken")
        awaitUntil("the years") { shows("2020") }
        click(sideBarAlbumTag(AlbumId(1)))
        awaitUntil("the album") { shows("Album: Holiday") }
        select(1)
        click(MY_PHOTOS_TAG)
        assertGroupSays("2019", "1 of 90 selected")
        assertGroupSays("2020", "12 photos")
        val drawn = drawnDuring { click(STOP_SELECTING_TAG); assertGroupSays("2019", "90 photos") }
        assertEquals(1, drawn.count { it.contains(".GroupTileView ") }, "group tiles drawn again")
        assertEquals(0, drawn.count { it.contains(".LevelGrid ") }, "grids drawn again")
    }

    @Test
    fun `a group's tile keeps its height however many are selected, also with larger text`() {
        for (larger in listOf(false, true)) for (photos in listOf(1, 12, 120, 1_200, 12_000, 120_000)) runDesktopComposeUiTest(1024, 640) {
            val key = GroupKey.Year(2019)
            val selected = mutableStateOf(emptyMap<GroupKey, Int>())
            setContent {
                val cache = remember { ThumbCache(FakeStore(), SkiaPreviewDecoder(Dispatchers.Unconfined), Dispatchers.Unconfined) }
                PhotopherTheme(Appearance.DEFAULT.copy(largerText = larger)) {
                    TileFlow(listOf(GroupTile(key, "2019", photos, emptyList(), place = null))) { GroupCell(it, false, selected, SameSpotGuard(), cache) {} }
                }
            }
            fun height() = onNode(hasText("2019")).fetchSemanticsNode().size.height
            val before = height()
            for (count in listOf(1, photos / 2, photos).filter { it > 0 }) {
                selected.value = mapOf(key to count)
                waitForIdle()
                assertTrue(shows("%,d of %,d selected".format(count, photos)))
                assertEquals(before, height(), "larger $larger, $count of $photos")
            }
        }
    }

    private fun DesktopComposeUiTest.press(words: String) { onNode(hasText(words).and(hasClickAction())).performMouseInput { click() }; later() }

    // ---- Stopping ----

    @Test
    fun `Stop selecting and Escape end it at once with no message, where she is, and nothing stays ticked`() {
        for (escape in listOf(false, true)) runDesktopComposeUiTest(1024, 640) {
            start(rig())
            enter("Pictures")
            click(SELECT_TAG)
            clickPhotos(1, 2)
            if (escape) key(Key.Escape) else click(STOP_SELECTING_TAG)
            assertFalse(selecting())
            assertFalse(there(MESSAGE_BAR_TAG))
            assertEquals(null, ticked(1), "still in the same group")
            click(SELECT_TAG)
            assertSelected("0 photos")
        }
    }

    @Test
    fun `the mouse's back button goes up and keeps selecting, and does nothing in an album`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(album(1, "Holiday", 1)))
        fun back() { window().performMouseInput { click(position = center, button = MouseButton(BACK_BUTTON)) }; later() }
        enter("Pictures")
        enter("Trip")
        click(SELECT_TAG)
        clickPhotos(201)
        back()
        awaitUntil("the folder above") { shows("Trip") && shows("Photos in this folder") }
        assertSelected("1 photo")
        click(sideBarAlbumTag(AlbumId(1)))
        awaitUntil("the album") { shows("Album: Holiday") }
        back()
        assertTrue(shows("Album: Holiday"))
        assertSelected("1 photo")
    }

    @Test
    fun `starting and stopping never move the photos, in the middle or at the end`() {
        for (inAlbum in listOf(false, true)) for (toEnd in listOf(false, true)) runDesktopComposeUiTest(1024, 640) {
            start(rig(album(1, "All", *(1L..90L).toList().toLongArray())))
            if (inAlbum) click(sideBarAlbumTag(AlbumId(1))) else enter("Pictures")
            awaitUntil("the photos") { tilesInView().isNotEmpty() }
            later()
            toTile(if (toEnd) 1 else 45)
            if (toEnd) { window().performMouseInput { moveTo(center + Offset(100f, 100f)); scroll(500f) }; later() }
            val where = "album $inAlbum, end $toEnd"
            val before = firstInView()
            click(SELECT_TAG)
            assertEquals(before, firstInView(), "started, $where")
            onNode(hasTestTag(middleTile())).performMouseInput { click() }
            later()
            click(STOP_SELECTING_TAG)
            assertEquals(before, firstInView(), "stopped, $where")
        }
    }

    /** The tag of a photo near the middle of the grid, well in view. */
    private fun DesktopComposeUiTest.middleTile() = tilesInView().entries.sortedBy { it.value }.let { it[it.size / 2].key }

    /** The photo at the top left of the grid, and how far below the grid's top it begins (above it: less than 0). */
    private fun DesktopComposeUiTest.firstInView(): Pair<String, Int> {
        val top = onNode(hasScrollToIndexAction()).fetchSemanticsNode().positionInRoot.y
        val (tag, y) = tilesInView().entries.minWith(compareBy({ it.value }, { -it.key.removePrefix(PHOTO_TILE_TAG_PREFIX).toInt() })).toPair()
        return tag to (y - top).toInt()
    }

    // ---- Adding ----

    private fun DesktopComposeUiTest.select(vararg ids: Long) { click(SELECT_TAG); clickPhotos(*ids) }

    @Test
    fun `adding says how many were added and how many were there, and undo takes out only those`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday", 1, 2, 3), album(2, "Everything", *(1L..12L).toList().toLongArray())))
        enter("Pictures")
        select(*(1L..12L).toList().toLongArray())
        click(ADD_SELECTION_TAG)
        assertTrue(shows("Add 12 photos to which album?"))
        onNode(hasTestTag(albumChoiceTag(AlbumId(2)))).assertIsNotEnabled()
        assertEquals(1, onAllNodes(hasText("Already in this album"), useUnmergedTree = true).fetchSemanticsNodes().size)
        click(albumChoiceTag(AlbumId(1)))
        awaitUntil("the message") { shows("Added 9 photos to Holiday. 3 were already in it.") }
        assertFalse(selecting())
        press("Undo", MESSAGE_BAR_TAG)
        awaitUntil("the undo") { !there(MESSAGE_BAR_TAG) }
        assertFalse(selecting())
        assertEquals(1, count(hasText("Up to My photos").and(hasClickAction())), "still in the same group")
        assertEquals(setOf(1L, 2L, 3L), rig.snapshot.value.albums.getValue(AlbumId(1)).photos.map { it.value }.toSet())
    }

    @Test
    fun `each half of the message is singular or plural by itself`() {
        val cases = listOf(
            listOf(4L) to "Added to Holiday.",
            listOf(4L, 5L) to "Added 2 photos to Holiday.",
            listOf(1L, 4L) to "Added 1 photo to Holiday. 1 was already in it.",
            listOf(1L, 2L, 4L) to "Added 1 photo to Holiday. 2 were already in it.",
            listOf(1L, 4L, 5L) to "Added 2 photos to Holiday. 1 was already in it.",
        )
        for ((ids, words) in cases) runDesktopComposeUiTest(1024, 640) {
            start(rig(album(1, "Holiday", 1, 2, 3)))
            enter("Pictures")
            select(*ids.toLongArray())
            click(ADD_SELECTION_TAG)
            click(albumChoiceTag(AlbumId(1)))
            awaitUntil(words) { shows(words) }
        }
    }

    @Test
    fun `a new album gets the selection, she stays where she is, and cancel keeps selecting`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig())
        enter("Pictures")
        select(1, 2)
        click(ADD_SELECTION_TAG)
        press("Cancel", DIALOG_TAG)
        assertSelected("2 photos")
        click(ADD_SELECTION_TAG)
        key(Key.Escape)
        assertFalse(there(DIALOG_TAG))
        assertSelected("2 photos")
        click(ADD_SELECTION_TAG)
        click(DIALOG_NEW_ALBUM_TAG)
        onNode(hasTestTag(NAME_BOX_TAG)).performTextInput("Pets")
        click(DIALOG_MAIN_TAG)
        awaitUntil("the message") { shows("Added 2 photos to Pets.") }
        assertEquals(listOf("make Pets with [1, 2]"), rig.albums.calls)
        assertEquals(1, count(hasText("Up to My photos").and(hasClickAction())))
        assertFalse(selecting())
    }

    @Test
    fun `on a full disk nothing is added and she is still selecting`() = runDesktopComposeUiTest(1024, 640) {
        val rig = start(rig(album(1, "Holiday")))
        rig.albums.full = true
        enter("Pictures")
        select(1, 2)
        click(ADD_SELECTION_TAG)
        click(albumChoiceTag(AlbumId(1)))
        awaitUntil("the try") { rig.albums.calls.isNotEmpty() }
        later()
        assertSelected("2 photos")
        assertFalse(shows("Added", substring = true))
    }

    // ---- The path row ----

    @Test
    fun `the folder's full place is right under the path, over Show by when that has a row of its own`() = runDesktopComposeUiTest(1024, 640) {
        start(rig())
        enter("Pictures")
        click(SELECT_TAG)
        fun bounds(matcher: SemanticsMatcher) = onNode(matcher).fetchSemanticsNode().boundsInRoot
        val place = bounds(hasText(pictures))
        assertTrue(bounds(hasText("Up to My photos")).bottom <= place.top)
        assertTrue(place.bottom <= bounds(hasText("Camera").and(hasClickAction())).top)
    }

    @Test
    fun `each folder's path row starts at its top, with Up in view`() = runDesktopComposeUiTest(1024, 640) {
        val names = (1..5).map { "Folder $it of the many photos from all our summer holidays by the sea" }
        val paths = names.runningFold("C:") { path, name -> "$path\\$name" }.drop(1)
        val library = snapshotOf(
            1, listOf(trackedFolder(1, paths[0], "All")), paths.mapIndexed { i, path -> folderNode(i + 1L, path, parent = i.toLong().takeIf { it > 0 }) },
            paths.indices.map { photoSummary(it + 1L, it + 1L, "p.jpg") },
        )
        showApp(Rig(snapshot = MutableStateFlow(library)), startOnWelcome = false, Appearance.DEFAULT.copy(largerText = true))
        awaitUntil("the tiles") { shows("All") }
        val inGrid = hasAnyAncestor(hasScrollToIndexAction())
        fun open(name: String) {
            onNode(hasText(name).and(hasClickAction()).and(inGrid)).performMouseInput { click(Offset(20f, 20f)) } // Its middle can be below the window.
            later()
        }
        open("All")
        click(SELECT_TAG)
        names.drop(1).dropLast(1).forEach(::open)
        onNode(hasText("Camera").and(hasClickAction())).performScrollTo()
        onNode(hasText("Up to ${names[2]}")).assertIsNotDisplayed()
        open(names[4])
        onNode(hasText("Up to ${names[3]}")).assertIsDisplayed()
    }

    private companion object {
        /** The mouse's back button, as the window reports it. */
        const val BACK_BUTTON = 3
    }
}
