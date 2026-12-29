package photopher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import photopher.core.appearance.Appearance
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.services.photo.CopyResult
import photopher.services.photo.PhotoSharing
import photopher.ui.app.PhotopherApp
import photopher.ui.fullwindow.DONT_EXPLAIN_AGAIN_TAG
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.END_NOTICE_TAG
import photopher.ui.kit.EdgeSide
import photopher.ui.kit.FULL_WINDOW_TAG
import photopher.ui.kit.LEAVE_FULL_WINDOW_TAG
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.edgeControlTag
import photopher.ui.kit.photoTileTag
import photopher.ui.photo.SHOW_IN_FULL_WINDOW_TAG
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Looking at photos in full window mode: what is on screen, the explanation, stepping, the notice at an end, and leaving. */
@OptIn(ExperimentalTestApi::class)
class FullWindowUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.UK)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    private val backButton = MouseButton(3)

    /** Pictures with photos 1 to [count], in that order, taken in December 2019 except the last three, which have no date; and an album of 2, 4 and 5. */
    private fun library(count: Long = 9): LibrarySnapshot = snapshotOf(
        1, listOf(trackedFolder(1, "C:\\Pictures", "Pictures")), listOf(folderNode(10, "C:\\Pictures")),
        (1..count).map { photoSummary(it, 10, "IMG_$it.JPG", if (it > count - 3 && count > 3) null else LocalDateTime.of(2019, 12, 28, 10, 41).minusDays(it)) },
    ).with(album(1, "Holiday", 2, 4, 5))

    private fun rig(count: Long = 9, explain: Boolean = false, showBy: ShowBy = ShowBy.FOLDER) =
        Rig(snapshot = MutableStateFlow(library(count)), showBy = showBy, explainFullWindow = explain)

    private fun DesktopComposeUiTest.enter(vararg tiles: String) {
        for (name in tiles) {
            val tile = hasText(name).and(hasClickAction())
            awaitUntil("the tile $name") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(tile)[0].performClick()
            waitForIdle()
        }
    }

    /** Opens photo [id] of the folder Pictures in full window mode, with the explanation still open when it shows. */
    private fun DesktopComposeUiTest.start(rig: Rig, id: Long) {
        showApp(rig, startOnWelcome = false)
        enter("Pictures")
        fillWindowWith(id, explained = true)
    }

    private fun DesktopComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.clickOn(tag: String) {
        onNode(hasTestTag(tag)).performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.moveTo(x: Float, y: Float = 320f) {
        onRoot().performMouseInput { moveTo(Offset(x, y)) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.leave() {
        clickOn(LEAVE_FULL_WINDOW_TAG)
        awaitUntil("the photo view") { isThere(SHOW_IN_FULL_WINDOW_TAG) }
    }

    /** Leaves, and asserts that the photo view is at [position], as "photo 3 of 9". */
    private fun DesktopComposeUiTest.assertLeavesAt(position: String) {
        if (isThere(FULL_WINDOW_TAG)) leave()
        awaitUntil(position) { shows(position) }
    }

    /** The grey the fake pictures give photo [id], as a level from 0 to 255. */
    private fun greyOf(id: Long) = (id * 40 % 200 + 30).toInt()

    /** The part of the window that is as grey as photo [id]: where its picture is, as the corner controls cover none of its middle lines. */
    private fun DesktopComposeUiTest.pictureOf(id: Long): Rect? {
        val map = onRoot().captureToImage().toPixelMap()
        fun isPhoto(x: Int, y: Int) = map[x, y].let { (it.red * 255).toInt() in greyOf(id) - 1..greyOf(id) + 1 && it.red == it.blue }
        // Lines that no control is on.
        val row = map.height - 5
        val column = map.width / 2
        val xs = (0 until map.width).filter { isPhoto(it, map.height / 2) || isPhoto(it, row) }
        val ys = (0 until map.height).filter { isPhoto(column, it) }
        return if (xs.isEmpty() || ys.isEmpty()) null else Rect(xs.first().toFloat(), ys.first().toFloat(), xs.last() + 1f, ys.last() + 1f)
    }

    private fun DesktopComposeUiTest.awaitPicture(id: Long): Rect {
        awaitUntil("the picture of photo $id") { pictureOf(id) != null }
        return pictureOf(id)!!
    }

    private fun DesktopComposeUiTest.texts(): Set<String> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }.toSet()

    // ---- What is on screen ----

    @Test
    fun `the whole photo fills the window from edge to edge, in the middle, with only the way out over it`() {
        for ((width, height) in listOf(600 to 400, 300 to 600, 1200 to 100)) runDesktopComposeUiTest(1024, 640) {
            val rig = rig().also { it.pictures.width = width; it.pictures.height = height }
            start(rig, 1)
            val at = awaitPicture(1)
            val scale = minOf(1024f / width, 640f / height)
            assertEquals((1024f - width * scale) / 2, at.left, 1f, "$width x $height")
            assertEquals((640f - height * scale) / 2, at.top, 1f, "$width x $height")
            assertEquals(width * scale, at.width, 2f)
            assertEquals(height * scale, at.height, 2f)
            assertEquals(setOf("Leave full window"), texts())
        }
    }

    @Test
    fun `the photo is fitted again when the window is resized`() = runDesktopComposeUiTest(1024, 640) {
        var window by mutableStateOf(DpSize(1024.dp, 640.dp))
        val parts = rig().parts(startOnWelcome = false)
        setContent { Box(Modifier.size(window)) { PhotopherApp(parts, Appearance.DEFAULT) } }
        enter("Pictures")
        fillWindowWith(1)
        awaitPicture(1)
        window = DpSize(1024.dp, 400.dp)
        waitForIdle()
        val photo = onNode(hasTestTag(photopher.ui.kit.PHOTO_AREA_TAG)).getUnclippedBoundsInRoot()
        assertEquals(400f, (photo.bottom - photo.top).value)
        assertEquals(600f, pictureOf(1)!!.width, 2f)
    }

    @Test
    fun `a damaged photo and one still loading show their boxes, and stepping and leaving work`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        rig.pictures.damaged += PhotoId(2)
        val loading = CompletableDeferred<Unit>().also { rig.pictures.gates[PhotoId(3)] = it }
        start(rig, 2)
        awaitUntil("the damaged box") { shows("This photo can't be shown.") && shows("The file may be damaged.") }
        press(Key.DirectionRight)
        awaitUntil("the loading box") { shows("Loading…") }
        assertFalse(shows("This photo can't be shown."))
        pointAtEdge(EdgeSide.LEFT)
        clickOn(edgeControlTag(EdgeSide.LEFT))
        awaitUntil("the damaged box") { shows("This photo can't be shown.") }
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        awaitPicture(4)
        press(Key.DirectionLeft)
        awaitUntil("the loading box") { shows("Loading…") }
        loading.complete(Unit)
        awaitPicture(3)
        assertLeavesAt("photo 3 of 9")
    }

    @Test
    fun `a photo that is there in a moment shows no loading box on the way`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        val loading = CompletableDeferred<Unit>().also { rig.pictures.gates[PhotoId(2)] = it }
        start(rig, 1)
        mainClock.autoAdvance = false
        onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        repeat(5) { mainClock.advanceTimeByFrame(); assertFalse(shows("Loading…")) }
        loading.complete(Unit)
        awaitUntil("the picture") { pictureOf(2) != null }
    }

    // ---- The explanation ----

    @Test
    fun `the explanation shows on every entry with the focus on OK, and OK, Escape, the back button, Enter and Space close it only`() =
        runDesktopComposeUiTest(1024, 640) {
            val rig = rig(explain = true)
            showApp(rig, startOnWelcome = false)
            enter("Pictures")
            openPhotoTile(2)
            val ways = listOf<Pair<String, DesktopComposeUiTest.() -> Unit>>(
                "OK" to { clickOn(DIALOG_MAIN_TAG) },
                "Escape" to { press(Key.Escape) },
                "the back button" to { onRoot().performMouseInput { click(Offset(500f, 300f), backButton) }; waitForIdle() },
                "Enter" to { press(Key.Enter) },
                "Space" to { press(Key.Spacebar) },
            )
            for ((way, close) in ways) {
                showInFullWindow(explained = true)
                assertTrue(isThere(DIALOG_TAG), "before $way")
                onNode(hasTestTag(DIALOG_MAIN_TAG).and(isFocused())).assertExists()
                close()
                assertFalse(isThere(DIALOG_TAG), way)
                assertTrue(isThere(FULL_WINDOW_TAG), way)
                assertLeavesAt("photo 2 of 9")
            }
            assertTrue(rig.settingsFile.content.explainFullWindow)
        }

    @Test
    fun `Tab goes between its two buttons, and Enter on Don't show this again turns it off, also after a restart`() {
        val rig = rig(explain = true)
        runDesktopComposeUiTest(1024, 640) {
            start(rig, 2)
            for (tag in listOf(DONT_EXPLAIN_AGAIN_TAG, DIALOG_MAIN_TAG, DONT_EXPLAIN_AGAIN_TAG)) {
                press(Key.Tab)
                onNode(hasTestTag(tag).and(isFocused())).assertExists()
            }
            press(Key.Enter)
            assertFalse(isThere(DIALOG_TAG))
            awaitUntil("the save") { !rig.settingsFile.content.explainFullWindow }
            leave()
            showInFullWindow(explained = true)
            assertFalse(isThere(DIALOG_TAG))
        }
        runDesktopComposeUiTest(1024, 640) {
            start(rig, 2)
            assertFalse(isThere(DIALOG_TAG))
        }
    }

    @Test
    fun `the arrows and the edge controls close the explanation and step at once, and it stays away in this visit`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(explain = true), 5)
        press(Key.DirectionRight)
        assertFalse(isThere(DIALOG_TAG))
        awaitPicture(6)
        press(Key.DirectionRight)
        awaitPicture(7)
        assertFalse(isThere(DIALOG_TAG))
        assertLeavesAt("photo 7 of 9")
        showInFullWindow(explained = true)
        press(Key.DirectionLeft)
        awaitPicture(6)
        assertLeavesAt("photo 6 of 9")
        showInFullWindow(explained = true)
        pointAtEdge(EdgeSide.LEFT)
        assertTrue(isThere(DIALOG_TAG), "pointing at an edge closes nothing")
        clickOn(edgeControlTag(EdgeSide.LEFT))
        assertFalse(isThere(DIALOG_TAG))
        assertLeavesAt("photo 5 of 9")
    }

    @Test
    fun `quick steps right after the explanation closes all count`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(explain = true), 1)
        clickOn(DIALOG_MAIN_TAG)
        onRoot().performKeyInput { repeat(3) { pressKey(Key.DirectionRight) } }
        awaitPicture(4)
        pointAtEdge(EdgeSide.RIGHT)
        onNode(hasTestTag(edgeControlTag(EdgeSide.RIGHT))).performMouseInput { repeat(3) { click() } }
        awaitPicture(7)
        assertLeavesAt("photo 7 of 9")
    }

    @Test
    fun `clicks beside the explanation and other keys leave it as it is, and it still has the keyboard`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(explain = true), 1)
        onRoot().performMouseInput { click(Offset(500f, 620f)); click(Offset(500f, 200f)) }
        for (key in listOf(Key.A, Key.DirectionUp, Key.DirectionDown, Key.F5, Key.MoveHome)) press(key)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        // Greyed out at the first photo.
        pointAtEdge(EdgeSide.LEFT)
        onRoot().performMouseInput { click(Offset(60f, 320f)) }
        waitForIdle()
        assertTrue(isThere(DIALOG_TAG))
        onNode(hasTestTag(DIALOG_MAIN_TAG).and(isFocused())).assertExists()
        press(Key.Enter)
        assertFalse(isThere(DIALOG_TAG))
    }

    @Test
    fun `Leave full window works at once with the explanation open`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(explain = true)
        start(rig, 3)
        assertTrue(isThere(DIALOG_TAG))
        assertLeavesAt("photo 3 of 9")
        assertFalse(isThere(DIALOG_TAG))
        assertTrue(rig.settingsFile.content.explainFullWindow)
        // The keyboard is the photo view's again.
        press(Key.DirectionRight)
        awaitUntil("the next photo") { shows("photo 4 of 9") }
    }

    @Test
    fun `on a full disk Don't show this again closes it, and it shows again next time`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(explain = true).also { it.settingsFile.full = true }
        start(rig, 3)
        clickOn(DONT_EXPLAIN_AGAIN_TAG)
        assertFalse(isThere(DIALOG_TAG))
        leave()
        showInFullWindow(explained = true)
        assertTrue(isThere(DIALOG_TAG))
    }

    @Test
    fun `a double-click on the button that enters or leaves counts once`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(explain = true)
        showApp(rig, startOnWelcome = false)
        enter("Pictures")
        openPhotoTile(2)
        val button = onNode(hasTestTag(SHOW_IN_FULL_WINDOW_TAG)).getUnclippedBoundsInRoot()
        onRoot().performMouseInput { doubleClick(Offset(button.left.value + 20f, button.top.value + 20f)) }
        waitForIdle()
        assertTrue(isThere(FULL_WINDOW_TAG))
        assertTrue(isThere(DIALOG_TAG), "the second click closed the explanation")
        mainClock.advanceTimeBy(600)
        onRoot().performMouseInput { doubleClick(Offset(950f, 35f)) }
        waitForIdle()
        assertTrue(shows("photo 2 of 9"))
    }

    @Test
    fun `holding Enter on Show in full window doesn't close the explanation it brings`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(explain = true), startOnWelcome = false)
        enter("Pictures")
        openPhotoTile(2)
        repeat(40) { if (onAllNodes(hasTestTag(SHOW_IN_FULL_WINDOW_TAG).and(isFocused())).fetchSemanticsNodes().isEmpty()) press(Key.Tab) }
        onRoot().performKeyInput { keyDown(Key.Enter); advanceEventTime(2_000) }
        waitForIdle()
        onRoot().performKeyInput { keyUp(Key.Enter) }
        waitForIdle()
        assertTrue(isThere(FULL_WINDOW_TAG) && isThere(DIALOG_TAG))
    }

    // ---- Stepping ----

    @Test
    fun `the arrows step through the photos the photo was opened from, in their order`() {
        // Each: how to get there, the photo opened, and the photos from there on.
        class Opened(val name: String, val showBy: ShowBy, val open: DesktopComposeUiTest.() -> Unit, val photos: List<Long>)
        val sets = listOf(
            Opened("a folder", ShowBy.FOLDER, { enter("Pictures") }, (1L..9L).toList()),
            Opened("a month", ShowBy.DATE_TAKEN, { enter("2019", "December") }, (1L..6L).toList()),
            Opened("photos with no date", ShowBy.DATE_TAKEN, { awaitUntil("the photos") { isThere(photoTileTag(PhotoId(7))) } }, listOf(7, 8, 9)),
            Opened("an album", ShowBy.FOLDER, { openAlbum(1) }, listOf(2, 4, 5)),
        )
        for (set in sets) runDesktopComposeUiTest(1024, 640) {
            showApp(rig(showBy = set.showBy), startOnWelcome = false)
            set.open(this)
            fillWindowWith(set.photos.first())
            for (id in set.photos.drop(1)) {
                press(Key.DirectionRight)
                awaitUntil("photo $id of ${set.name}") { pictureOf(id) != null }
            }
            press(Key.DirectionRight)
            assertTrue(shows("This is the last photo."), set.name)
            for (id in set.photos.reversed().drop(1)) {
                press(Key.DirectionLeft)
                awaitUntil("photo $id of ${set.name}") { pictureOf(id) != null }
            }
            press(Key.DirectionLeft)
            assertTrue(shows("This is the first photo."), set.name)
            assertLeavesAt("photo 1 of ${set.photos.size}")
        }
    }

    @Test
    fun `other keys do nothing, Tab included`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        start(rig, 3)
        pointAtEdge(EdgeSide.RIGHT)
        for (key in listOf(Key.Tab, Key.Enter, Key.Spacebar, Key.DirectionUp, Key.DirectionDown, Key.Tab, Key.Enter)) press(key)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        waitForIdle()
        assertTrue(isThere(FULL_WINDOW_TAG))
        assertEquals(emptyList(), rig.sharing.copied.toList())
        press(Key.DirectionRight)
        assertLeavesAt("photo 4 of 9")
        assertFalse(isThere(MESSAGE_BAR_TAG))
    }

    // ---- Previous and Next at the edges ----

    @Test
    fun `only the control on the side the pointer is near slides in, and goes 300 ms after it leaves`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(), 5)
        moveTo(500f)
        mainClock.autoAdvance = false
        for ((side, x) in listOf(EdgeSide.LEFT to 100f, EdgeSide.RIGHT to 930f)) {
            val other = EdgeSide.entries.single { it != side }
            onRoot().performMouseInput { moveTo(Offset(x, 600f)) }
            repeat(3) { mainClock.advanceTimeByFrame() }
            val control = hasTestTag(edgeControlTag(side))
            val moving = onNode(control).getUnclippedBoundsInRoot()
            mainClock.advanceTimeBy(250)
            val there = onNode(control).getUnclippedBoundsInRoot()
            assertTrue(if (side == EdgeSide.LEFT) moving.left < there.left else moving.left > there.left, "$side slides: $moving to $there")
            assertEquals(16f, if (side == EdgeSide.LEFT) there.left.value else 1024f - there.right.value)
            assertEquals(88f to 160f, (there.right - there.left).value to (there.bottom - there.top).value)
            assertEquals(320f, (there.top + there.bottom).value / 2)
            assertFalse(isThere(edgeControlTag(other)))
            onRoot().performMouseInput { moveTo(Offset(500f, 600f)) }
            mainClock.advanceTimeBy(280)
            assertEquals(there, onNode(control).getUnclippedBoundsInRoot(), "it waits first")
            mainClock.advanceTimeBy(250)
            assertFalse(isThere(edgeControlTag(side)))
        }
        // Up beside the way out there is no strip, and out of the window none either.
        onRoot().performMouseInput { moveTo(Offset(1000f, 60f)) }
        mainClock.advanceTimeBy(250)
        assertFalse(isThere(edgeControlTag(EdgeSide.RIGHT)))
        onRoot().performMouseInput { moveTo(Offset(1000f, 300f)) }
        mainClock.advanceTimeBy(250)
        assertTrue(isThere(edgeControlTag(EdgeSide.RIGHT)))
        onRoot().performMouseInput { exit(Offset(1100f, 300f)) }
        mainClock.advanceTimeBy(550)
        assertFalse(isThere(edgeControlTag(EdgeSide.RIGHT)))
    }

    @Test
    fun `Previous and Next are greyed out at the ends, where a click on them does nothing`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(3), 2)
        for ((side, position) in listOf(EdgeSide.LEFT to "photo 1 of 3", EdgeSide.RIGHT to "photo 3 of 3")) {
            pointAtEdge(side)
            // More clicks than there are photos on that side.
            repeat(3) { clickOn(edgeControlTag(side)); mainClock.advanceTimeBy(100) }
            onNode(hasTestTag(edgeControlTag(side))).assertIsNotEnabled()
            assertFalse(isThere(END_NOTICE_TAG))
            assertLeavesAt(position)
            showInFullWindow()
        }
    }

    // ---- The notice at an end ----

    @Test
    fun `an arrow past an end says so for as long as she likes, and pressing it again keeps it`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(3), 1)
        press(Key.DirectionLeft)
        assertTrue(shows("This is the first photo."))
        mainClock.advanceTimeBy(60_000)
        press(Key.DirectionLeft)
        assertTrue(shows("This is the first photo."))
        press(Key.DirectionRight)
        assertFalse(isThere(END_NOTICE_TAG))
        awaitPicture(2)
        onRoot().performKeyInput { keyDown(Key.DirectionRight); advanceEventTime(2_000) }
        waitForIdle()
        assertTrue(shows("This is the last photo."))
        onRoot().performKeyInput { keyUp(Key.DirectionRight) }
        waitForIdle()
        assertTrue(shows("This is the last photo."))
        assertLeavesAt("photo 3 of 3")
    }

    @Test
    fun `with one photo either arrow says it is the only one`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(1), 1)
        for (key in listOf(Key.DirectionLeft, Key.DirectionRight)) {
            press(key)
            assertTrue(shows("This is the only photo here."))
        }
        for (side in EdgeSide.entries) {
            pointAtEdge(side)
            onNode(hasTestTag(edgeControlTag(side))).assertIsNotEnabled()
        }
    }

    @Test
    fun `any other key or click takes the notice away and still does its own job`() = runDesktopComposeUiTest(1024, 640) {
        start(rig(3), 1)
        fun raise() {
            press(Key.DirectionLeft)
            assertTrue(isThere(END_NOTICE_TAG))
        }
        val notice = hasClickAction().and(hasText("OK"))
        val only = listOf<DesktopComposeUiTest.() -> Unit>(
            { onNode(notice).performClick() },
            { onRoot().performMouseInput { click(Offset(500f, 200f)) } },
            { onRoot().performMouseInput { click(Offset(500f, 200f), MouseButton.Secondary) } },
            { press(Key.Spacebar) },
            { press(Key.Tab) },
            // Greyed out here, but a click all the same.
            { pointAtEdge(EdgeSide.LEFT); assertTrue(isThere(END_NOTICE_TAG)); onRoot().performMouseInput { click(Offset(60f, 320f)) } },
        )
        for (dismiss in only) {
            raise()
            dismiss()
            waitForIdle()
            assertFalse(isThere(END_NOTICE_TAG))
            assertTrue(isThere(FULL_WINDOW_TAG))
        }
        raise()
        pointAtEdge(EdgeSide.RIGHT)
        clickOn(edgeControlTag(EdgeSide.RIGHT))
        assertFalse(isThere(END_NOTICE_TAG))
        awaitPicture(2)
        press(Key.DirectionLeft)
        for (way in listOf<DesktopComposeUiTest.() -> Unit>({ clickOn(LEAVE_FULL_WINDOW_TAG) }, { press(Key.Escape) })) {
            raise()
            way()
            assertLeavesAt("photo 1 of 3")
            showInFullWindow()
            assertFalse(isThere(END_NOTICE_TAG))
        }
    }

    // ---- Leaving ----

    @Test
    fun `every way out shows the photo reached, and Back still returns to the same scroll position`() {
        val ways = listOf<DesktopComposeUiTest.() -> Unit>(
            { clickOn(LEAVE_FULL_WINDOW_TAG) },
            { press(Key.Escape) },
            { onRoot().performMouseInput { click(Offset(500f, 300f), backButton) }; waitForIdle() },
        )
        for (leave in ways) runDesktopComposeUiTest(1024, 640) {
            showApp(rig(200), startOnWelcome = false)
            enter("Pictures")
            onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(photoTileTag(PhotoId(120))))
            waitForIdle()
            val tile = hasTestTag(photoTileTag(PhotoId(120)))
            val before = onNode(tile).getUnclippedBoundsInRoot()
            fillWindowWith(120)
            press(Key.DirectionRight)
            awaitPicture(121)
            leave()
            awaitUntil("the photo reached") { shows("photo 121 of 200") }
            press(Key.Escape)
            awaitUntil("the folder") { isThere(photoTileTag(PhotoId(120))) }
            waitForIdle()
            assertEquals(before, onNode(tile).getUnclippedBoundsInRoot())
        }
    }

    @Test
    fun `the side bar's albums stay scrolled to where they were`() = runDesktopComposeUiTest(1024, 640) {
        showApp(Rig(snapshot = MutableStateFlow(library().with(*longAlbums(30, holding = 1))), explainFullWindow = false), startOnWelcome = false)
        openAlbum(1)
        val last = hasTestTag(photopher.ui.shell.sideBarAlbumTag(photopher.core.album.AlbumId(30)))
        openPhotoTile(1)
        onNode(hasTestTag(photopher.ui.shell.sideBarAlbumTag(photopher.core.album.AlbumId(1)))).performMouseInput { scroll(30f) }
        waitForIdle()
        val before = onNode(last).getUnclippedBoundsInRoot()
        showInFullWindow()
        leave()
        waitForIdle()
        assertEquals(before, onNode(last).getUnclippedBoundsInRoot())
    }

    @Test
    fun `when the photo shown is no longer in the library, she is back at its group`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig(explain = true)
        start(rig, 3)
        rig.snapshot.update { it.copy(version = 2, photos = it.photos - PhotoId(3)) }
        awaitUntil("the folder") { isThere(photoTileTag(PhotoId(1))) }
        assertFalse(isThere(FULL_WINDOW_TAG) || isThere(DIALOG_TAG))
        press(Key.Escape)
        awaitUntil("the top level") { onAllNodes(hasText("Pictures").and(hasClickAction())).fetchSemanticsNodes().isNotEmpty() }
    }

    // ---- Messages ----

    @Test
    fun `a message showing when she enters waits, and shows again when she leaves`() = runDesktopComposeUiTest(1024, 640) {
        showApp(rig(), startOnWelcome = false)
        enter("Pictures")
        openPhotoTile(3)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        awaitUntil("the message") { shows("Copied. You can now paste it into an email or a document.") }
        showInFullWindow()
        assertEquals(setOf("Leave full window"), texts())
        press(Key.DirectionRight)
        assertLeavesAt("photo 4 of 9")
        assertTrue(shows("Copied. You can now paste it into an email or a document."))
    }

    @Test
    fun `messages raised meanwhile wait until she leaves`() = runDesktopComposeUiTest(1024, 640) {
        val rig = rig()
        val copying = CompletableDeferred<Unit>()
        val parts = rig.parts(startOnWelcome = false).copy(sharing = object : PhotoSharing {
            override suspend fun copy(id: PhotoId): CopyResult = CopyResult.Copied.also { copying.await() }
        })
        setContent { PhotopherApp(parts, Appearance.DEFAULT) }
        enter("Pictures")
        openPhotoTile(3)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        showInFullWindow()
        copying.complete(Unit)
        rig.outcomes.tryEmit(folderAdded("Holidays", 12))
        repeat(20) { mainClock.advanceTimeByFrame(); Thread.sleep(5) }
        assertEquals(setOf("Leave full window"), texts())
        leave()
        awaitUntil("both messages") { shows("Copied.", substring = true) && shows("12 photos found.", substring = true) }
    }

    // ---- The words on Previous ----

    @Test
    fun `Previous is on one line at the edge and beside the photo`() {
        for ((_, appearance) in appearanceCombinations) runDesktopComposeUiTest(1500, 800) {
            showApp(rig(), startOnWelcome = false, appearance)
            enter("Pictures")
            openPhotoTile(1)
            fun lineHeight() = onNode(hasText("Previous"), useUnmergedTree = true).getUnclippedBoundsInRoot().let { (it.bottom - it.top).value }
            assertTrue(lineHeight() <= 30f, "beside the photo: ${lineHeight()}")
            showInFullWindow()
            pointAtEdge(EdgeSide.LEFT)
            assertTrue(lineHeight() <= 30f, "at the edge: ${lineHeight()}")
        }
    }
}
