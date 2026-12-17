package photopher.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import photopher.core.library.LibrarySnapshot
import photopher.core.ports.KnownFolderKind
import photopher.ui.kit.KitSemantics
import photopher.ui.kit.PHOTO_TILE_TAG_PREFIX
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The window's content size for every layout check: the smallest the window can be. */
const val FIT_WIDTH = 1024
const val FIT_HEIGHT = 640

private const val LONG_NAME = "Holiday photos from the long summer trip with all the family"
private const val LONG_PLACE = "C:\\Users\\someone-with-a-long-name\\Documents\\Photos and Pictures\\From Many Years Ago\\Family Events"

/**
 * One screen state the layout must fit: how to put the window into it, the controls that must be in view, and
 * how many clickable controls there should be, photo tiles not counted. [uiTexts] are Photopher's own words
 * (changed by the pseudo-language);
 * [userTexts] are the user's own data (never changed). [enter] names the tiles to click, in turn, to reach the level
 * the case is about.
 */
@OptIn(ExperimentalTestApi::class)
class FitCase(
    private val name: String,
    val startOnWelcome: Boolean,
    val uiTexts: List<String>,
    val userTexts: List<String>,
    val clickables: Int,
    val toggleables: Int = 0,
    val enter: List<String> = emptyList(),
    val build: DesktopComposeUiTest.() -> Rig,
) {
    override fun toString() = name
}

private fun longSuggestions() = listOf(
    suggestionOf("$LONG_NAME one", KnownFolderKind.PICTURES, "$LONG_PLACE\\One"),
    suggestionOf("$LONG_NAME two", KnownFolderKind.DESKTOP, "$LONG_PLACE\\Two"),
    suggestionOf("$LONG_NAME three", KnownFolderKind.DOWNLOADS, "$LONG_PLACE\\Three"),
)

private fun tileLibrary(): LibrarySnapshot = libraryOf(1, (1..12).map { "$LONG_NAME $it" }, photosPerFolder = 2)

/**
 * Three tiles with long names, which all fit in the window: the lock cases stop the clock (the spinner never lets the
 * app go idle), and scrolling a tile into view needs the clock running.
 */
private fun lockedTileLibrary(): LibrarySnapshot = libraryOf(1, (1..3).map { "$LONG_NAME $it" }, photosPerFolder = 2)

private const val PICTURES = "C:\\Users\\someone\\Pictures"

/** Pictures, holding three sub-folders with long names and forty photos of its own. */
private fun levelLibrary(): LibrarySnapshot {
    val folders = listOf(folderNode(10, PICTURES)) + (1..3).map { folderNode(10L + it, "$PICTURES\\$LONG_NAME $it", parent = 10) }
    val photos = (1..40).map { photoSummary(it.toLong(), 10, "p$it.jpg") } + (1..3).map { photoSummary(100L + it, 10L + it, "s.jpg") }
    return snapshotOf(1, listOf(trackedFolder(1, PICTURES, "Pictures")), folders, photos)
}

private const val CHAIN_PLACE = "$LONG_PLACE\\Old phone backup from the family holidays\\DCIM pictures taken with the camera\\Camera roll of the summer"

/** A tracked folder holding only a chain of two more folders with long names, the last with photos and a sub-folder. */
private fun chainLibrary(): LibrarySnapshot {
    val first = "$LONG_PLACE\\Old phone backup from the family holidays"
    val second = "$first\\DCIM pictures taken with the camera"
    val folders = listOf(
        folderNode(10, first), folderNode(11, second, parent = 10), folderNode(12, CHAIN_PLACE, parent = 11),
        folderNode(13, "$CHAIN_PLACE\\$LONG_NAME", parent = 12),
    )
    val photos = (1..6).map { photoSummary(it.toLong(), 12, "p$it.jpg") } + photoSummary(50, 13, "x.jpg")
    return snapshotOf(1, listOf(trackedFolder(1, first, "$LONG_NAME backup")), folders, photos)
}

private const val CHAIN_TILE = "$LONG_NAME backup › DCIM pictures taken with the camera › Camera roll of the summer"

/** Three folders deep, each with a long name and a photo of its own, under a tracked folder with a long name. */
private fun deepLibrary(): LibrarySnapshot {
    val one = "$LONG_PLACE\\$LONG_NAME one"
    val two = "$one\\$LONG_NAME two"
    val three = "$two\\$LONG_NAME three"
    val folders = listOf(folderNode(10, one), folderNode(11, two, parent = 10), folderNode(12, three, parent = 11))
    val photos = listOf(photoSummary(1, 10, "a.jpg"), photoSummary(2, 11, "b.jpg"), photoSummary(3, 12, "c.jpg"))
    return snapshotOf(1, listOf(trackedFolder(1, one, "$LONG_NAME one")), folders, photos)
}

@OptIn(ExperimentalTestApi::class)
val fitCases: List<FitCase> = listOf(
    FitCase(
        "the welcome screen with three suggestions with long names and long places", true,
        uiTexts = listOf("Welcome to Photopher", "Where are your photos?", "Look for photos in 0 folders", "Not now"),
        userTexts = longSuggestions().flatMap { listOf(it.name, it.path.toString()) },
        clickables = 5, toggleables = 3,
    ) { Rig(tracking = FakeTracking(longSuggestions())) },
    FitCase(
        "the welcome screen with no suggestions", true,
        uiTexts = listOf("Welcome to Photopher", "Not now"), userTexts = emptyList(), clickables = 1,
    ) { Rig(tracking = FakeTracking(emptyList())) },
    FitCase(
        "the welcome screen while loading", true,
        uiTexts = listOf("Welcome to Photopher", "It never moves, changes or deletes them."), userTexts = emptyList(), clickables = 0,
    ) { Rig(tracking = FakeTracking(longSuggestions(), kotlinx.coroutines.CompletableDeferred())) },
    FitCase(
        "My photos with twelve tiles with long names", false,
        uiTexts = listOf("My photos"), userTexts = listOf("$LONG_NAME 1"), clickables = 13,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(tileLibrary())) },
    FitCase(
        "a folder with sub-folder tiles and photos", false,
        uiTexts = listOf("Up to My photos", "Photos in this folder"), userTexts = listOf("$LONG_NAME 1", PICTURES),
        clickables = 6, enter = listOf("Pictures"),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(levelLibrary())) },
    FitCase(
        "a combined chain with long names at the top level", false,
        uiTexts = listOf("My photos"), userTexts = listOf(CHAIN_TILE), clickables = 2,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(chainLibrary())) },
    FitCase(
        "inside a combined chain with long names", false,
        uiTexts = listOf("Up to My photos", "Photos in this folder"), userTexts = listOf(CHAIN_TILE, CHAIN_PLACE),
        clickables = 4, enter = listOf(CHAIN_TILE),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(chainLibrary())) },
    FitCase(
        "a long path three folders deep", false,
        uiTexts = listOf("Up to $LONG_NAME two", "Photos in this folder"),
        userTexts = listOf("$LONG_NAME one", "$LONG_NAME two", "$LONG_NAME three"),
        clickables = 5, enter = listOf("$LONG_NAME one", "$LONG_NAME two", "$LONG_NAME three"),
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(deepLibrary())) },
    FitCase(
        "the no folders empty state", false,
        uiTexts = listOf("No photos yet.", "Tell Photopher which folder your photos are in."), userTexts = emptyList(), clickables = 1,
    ) { Rig() },
    FitCase(
        "the nothing found empty state", false,
        uiTexts = listOf("We didn't find any photos in your folders."), userTexts = emptyList(), clickables = 1,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(snapshotOf(1, tracked = listOf(trackedFolder(1, "C:\\Photos\\none", "Empty"))))) },
    FitCase(
        "the lock with the busy sign", false,
        uiTexts = listOf("Please wait"), userTexts = listOf("$LONG_NAME 1"), clickables = 4,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(lockedTileLibrary())).also {
            it.clock = virtualClock()
            it.lock.value = lockedAt(0)
        }
    },
    FitCase(
        "the lock with the panel showing 1,250 of about 8,000", false,
        uiTexts = listOf("Please wait: Photopher is looking for your photos.", "1,250 of about 8,000 · You can look around once this is finished."),
        userTexts = emptyList(), clickables = 4,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(lockedTileLibrary())).also {
            it.clock = virtualClock()
            it.lock.value = lockedAt(-5_000, done = 1250, total = 8000)
        }
    },
    FitCase(
        "the startup check's panel over tiles showing 3,214 of about 8,000", false,
        uiTexts = listOf("Please wait: Photopher is checking your folders for changes.", "You can look around once this is finished.", "3,214 of about 8,000"),
        userTexts = emptyList(), clickables = 4,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(lockedTileLibrary())).also {
            it.clock = virtualClock()
            it.lock.value = lockedAt(-5_000, done = 3214, total = 8000, kind = photopher.core.work.LockKind.STARTUP_CHECK)
        }
    },
    FitCase(
        "the startup check's panel with no tiles before anything is checked", false,
        uiTexts = listOf("Please wait: Photopher is checking your folders for changes.", "You can look around once this is finished."),
        userTexts = emptyList(), clickables = 1,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(snapshotOf(1, tracked = listOf(trackedFolder(1, "C:\\Photos\\none", "Empty"))))).also {
            it.clock = virtualClock()
            it.lock.value = lockedAt(-5_000, kind = photopher.core.work.LockKind.STARTUP_CHECK)
        }
    },
)

/** Clicks the tiles [FitCase.enter] names, in turn, waiting for each to show first. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.enterLevels(case: FitCase) {
    for (name in case.enter) {
        val tile = hasText(name).and(hasClickAction())
        awaitUntil("the tile '$name' of '$case'") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(tile)[0].performClick()
        waitForIdle()
    }
}

/** Waits until the case's screen has drawn (its user texts, or else its clickables, are there). */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.awaitDrawn(case: FitCase) {
    awaitUntil("the screen of '$case' to draw") {
        // Every state draws at least one text; the loading state draws its title.
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().size >= 2 &&
            case.userTexts.all { shows(it) }
    }
    // Let a few more frames through so layout and any second pass settle.
    repeat(5) { mainClock.advanceTimeByFrame() }
}

/**
 * [node] is in view and inside the window. A screen that scrolls (Welcome, the tiles) may have it below the fold:
 * then it must be reachable by scrolling to it, and it is checked there. The design does not say whether the
 * main Welcome button must be in view without scrolling, so that stricter reading is not tested.
 */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.assertInsideWindow(
    description: String,
    node: androidx.compose.ui.test.SemanticsNodeInteraction,
    matcher: SemanticsMatcher? = null,
) {
    fun inside(): Boolean {
        // An item a lazy grid has not composed yet has no node at all: it is not in view.
        if (matcher != null && onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) return false
        val bounds = node.getUnclippedBoundsInRoot()
        return bounds.left.value >= 0f && bounds.top.value >= 0f && bounds.right.value <= FIT_WIDTH && bounds.bottom.value <= FIT_HEIGHT
    }
    if (!inside()) {
        // A lazy grid may not have placed an item below the fold, so ask the grid to bring it in by what it shows.
        val grids = onAllNodes(hasScrollToIndexAction())
        if (matcher != null && grids.fetchSemanticsNodes().isNotEmpty()) grids[0].performScrollToNode(matcher) else node.performScrollTo()
    }
    node.assertIsDisplayed()
    assertTrue(inside(), "$description is not inside the $FIT_WIDTH x $FIT_HEIGHT window: ${node.getUnclippedBoundsInRoot()}")
}

/** No text of the window is cut off: every text node reports that its layout did not overflow. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.assertNoTextClipped() {
    val clipped = onAllNodes(SemanticsMatcher.expectValue(KitSemantics.TextOverflowed, true), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .map { it.config.getOrNull(SemanticsProperties.Text)?.joinToString { text -> text.text } }
    assertEquals(emptyList(), clipped, "these texts are cut off")
    val measured = onAllNodes(SemanticsMatcher.keyIsDefined(KitSemantics.TextOverflowed), useUnmergedTree = true).fetchSemanticsNodes()
    assertTrue(measured.isNotEmpty(), "no text reported its layout, so nothing was checked")
}

/** The controls of [case] that must be in view, found by their own words and by their number. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.assertRequiredControlsInView(case: FitCase, includeUiTexts: Boolean) {
    val texts = (if (includeUiTexts) case.uiTexts else emptyList()) + case.userTexts.take(if (case.toggleables > 0) case.userTexts.size else 1)
    for (text in texts) {
        assertInsideWindow("'$text'", onAllNodes(hasText(text), useUnmergedTree = true)[0], hasText(text))
    }
    // Photo tiles are left out of the count: the grid makes only as many as fit, which depends on the appearance.
    val photoTile = SemanticsMatcher("is a photo tile") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(PHOTO_TILE_TAG_PREFIX) == true
    }
    val clickables = onAllNodes(hasClickAction().or(isToggleable()).and(photoTile.not()))
    val nodes = clickables.fetchSemanticsNodes()
    assertEquals(case.clickables, nodes.size, "the number of clickable controls")
    for (i in nodes.indices) assertInsideWindow("clickable control ${i + 1}", clickables[i])
}
