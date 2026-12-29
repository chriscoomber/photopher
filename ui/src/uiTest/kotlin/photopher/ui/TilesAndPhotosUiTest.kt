package photopher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.appearance.Appearance
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.ui.app.PhotopherApp
import photopher.ui.kit.PHOTO_TILE_TAG_PREFIX
import photopher.ui.kit.photoTileTag
import photopher.ui.shell.SELECT_TAG
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The groups that hold both group tiles and thousands of photos of their own, in the real window content: their scroll bar. */
@OptIn(ExperimentalTestApi::class)
class TilesAndPhotosUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    // ---- Every kind of group that can hold both: photos 1 to PHOTOS are its own, in the order shown ----

    enum class Both(val showBy: ShowBy, val open: String?) {
        FOLDER(ShowBy.FOLDER, "Pictures"),
        NO_DATE(ShowBy.DATE_TAKEN, null),
        NO_CAMERA(ShowBy.CAMERA, null),
        NO_MODEL(ShowBy.CAMERA, "Canon"),
    }

    private val place = "C:\\Users\\Mum\\Pictures"

    /** Seven tiles, so that the last row of tiles is part-filled; some names wrap, so that rows differ in height. */
    private val names = listOf(
        "Birthday", "Christmas at Grandma's house with everybody there", "Dogs", "Easter", "Garden",
        "Holidays in Cornwall, Devon and the Isle of Wight with the caravan", "Wedding",
    )

    private fun libraryOf(kind: Both): LibrarySnapshot {
        val own = when (kind) {
            Both.NO_MODEL -> Camera("Canon", null)
            else -> Camera.NOT_RECORDED
        }
        val photos = (1L..PHOTOS).map { photo(it, 10, camera = own) }
        val inTiles = names.mapIndexed { index, name ->
            val id = PHOTOS + 1L + index
            when (kind) {
                Both.FOLDER -> photo(id, 20L + index)
                Both.NO_DATE -> photo(id, 10, taken = LocalDateTime.of(2010 + index, 5, 1, 9, 0))
                Both.NO_CAMERA -> photo(id, 10, camera = Camera(name, "One"))
                Both.NO_MODEL -> photo(id, 10, camera = Camera("Canon", name))
            }
        }
        val folders = listOf(folderNode(10, place)) + if (kind == Both.FOLDER) names.mapIndexed { index, name -> folderNode(20L + index, "$place\\$name", parent = 10) } else emptyList()
        return snapshotOf(1, listOf(trackedFolder(1, place, "Pictures")), folders, photos + inTiles)
    }

    private fun photo(id: Long, folder: Long, taken: LocalDateTime? = null, camera: Camera = Camera.NOT_RECORDED): PhotoSummary =
        photoSummary(id, folder, "p%06d.jpg".format(id), taken, camera)

    // ---- Driving ----

    /** The size of the window content while a test resizes it; null: all of the test's own window. */
    private var windowSize by mutableStateOf<DpSize?>(null)

    /** Shows the group of [kind] from its top. */
    private fun DesktopComposeUiTest.start(kind: Both, appearance: Appearance = Appearance.DEFAULT, scale: Float = 1f) {
        val rig = Rig(snapshot = MutableStateFlow(libraryOf(kind)), showBy = kind.showBy, explainFullWindow = false)
        // Made once, not again with each resize, which would start the app afresh.
        val parts = rig.parts(startOnWelcome = false)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(scale)) {
                Box(windowSize?.let { Modifier.size(it) } ?: Modifier.fillMaxSize()) { PhotopherApp(parts, appearance) }
            }
        }
        awaitUntil("My photos") { shows("Show by:") && onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
        later()
        kind.open?.let { press(hasText(it).and(hasClickAction())) }
    }

    private fun DesktopComposeUiTest.grid() = onNode(hasScrollToIndexAction())
    private fun DesktopComposeUiTest.later() { mainClock.advanceTimeBy(600); waitForIdle() }
    private fun DesktopComposeUiTest.press(node: SemanticsMatcher) { onNode(node).performMouseInput { click() }; later() }

    private val photoTile = SemanticsMatcher("a photo tile") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(PHOTO_TILE_TAG_PREFIX) == true }

    /** The number of each photo in view, in the order they are read. */
    private fun DesktopComposeUiTest.inView(): List<Long> {
        val room = grid().fetchSemanticsNode().boundsInRoot
        return onAllNodes(photoTile).fetchSemanticsNodes()
            .filter { it.positionInRoot.y + it.size.height > room.top && it.positionInRoot.y < room.bottom }
            .sortedWith(compareBy({ it.positionInRoot.y }, { it.positionInRoot.x }))
            .map { it.config[SemanticsProperties.TestTag].removePrefix(PHOTO_TILE_TAG_PREFIX).toLong() }
    }

    /** Drags the bar from the top to the bottom and back up: under the pointer all the way, to both ends. */
    private fun DesktopComposeUiTest.assertDragsBothWays(step: Float, slack: Float) {
        val drag = ScrollBarDrag(this)
        drag.toEnd(down = true, step, slack)
        assertEquals(PHOTOS, inView().last(), "the last photo")
        drag.toEnd(down = false, step, slack)
        assertAtTop()
    }

    private fun DesktopComposeUiTest.assertAtTop() =
        assertEquals(0f, grid().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value(), "scrolled to the very top")

    // ---- The scroll bar ----

    @ParameterizedTest
    @EnumSource
    fun `dragging the scroll bar over tiles and thousands of photos stays under the pointer and reaches both ends`(kind: Both) =
        runDesktopComposeUiTest(1024, 640) {
            start(kind)
            assertDragsBothWays(step = 3f, slack = 1.5f)
            assertDragsBothWays(step = 37f, slack = 1.5f)
        }

    @Test
    fun `the bar stays under the pointer in every appearance`() {
        for ((_, appearance) in appearanceCombinations) runDesktopComposeUiTest(1280, 800) {
            start(Both.FOLDER, appearance)
            assertDragsBothWays(step = 11f, slack = 1.5f)
        }
    }

    @ParameterizedTest
    @ValueSource(floats = [1.1f, 1.25f, 1.5f, 2f])
    fun `the bar stays under the pointer at other display scalings`(scale: Float) = runDesktopComposeUiTest((1024 * scale).toInt(), (640 * scale).toInt()) {
        start(Both.FOLDER, scale = scale)
        assertDragsBothWays(step = 13f, slack = 2f)
    }

    @Test
    fun `coming back deep into the photos, before the tiles are ever drawn, the bar is right all the way up`() = runDesktopComposeUiTest(1024, 640) {
        start(Both.FOLDER)
        grid().performScrollToIndex(2_000)
        later()
        val before = inView()
        press(hasTestTag(photoTileTag(PhotoId(before[before.size / 2]))))
        awaitUntil("the photo view") { shows("Back to Pictures") }
        press(hasText("Back to Pictures").and(hasClickAction()))
        awaitUntil("the folder") { shows("Show by:") }
        assertEquals(before, inView())
        ScrollBarDrag(this).toEnd(down = false, step = 7f, slack = 1.5f)
        assertAtTop()
    }

    @Test
    fun `the bar is right while selecting, and after the window is resized so the tiles wrap differently`() = runDesktopComposeUiTest(1280, 800) {
        start(Both.FOLDER)
        press(hasTestTag(SELECT_TAG))
        assertDragsBothWays(step = 11f, slack = 1.5f)
        grid().performScrollToIndex(1_500)
        later()
        val first = inView().first()
        windowSize = DpSize(1024.dp, 640.dp)
        later()
        assertTrue(first in inView(), "photo $first is still in view after resizing")
        val drag = ScrollBarDrag(this)
        drag.toEnd(down = false, step = 11f, slack = 1.5f)
        assertAtTop()
        assertDragsBothWays(step = 11f, slack = 1.5f)
    }

    private companion object {
        const val PHOTOS = 3_000L
    }
}
