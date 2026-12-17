package photopher.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performScrollTo
import photopher.core.library.LibrarySnapshot
import photopher.core.ports.KnownFolderKind
import photopher.ui.kit.KitSemantics
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The window's content size for every layout check: the smallest the window can be. */
const val FIT_WIDTH = 1024
const val FIT_HEIGHT = 640

private const val LONG_NAME = "Holiday photos from the long summer trip with all the family"
private const val LONG_PLACE = "C:\\Users\\someone-with-a-long-name\\Documents\\Photos and Pictures\\From Many Years Ago\\Family Events"

/**
 * One screen state the layout must fit: how to put the window into it, the controls that must be in view, and
 * how many clickable controls there should be. [uiTexts] are Photopher's own words (changed by the pseudo-language);
 * [userTexts] are the user's own data (never changed).
 */
@OptIn(ExperimentalTestApi::class)
class FitCase(
    private val name: String,
    val startOnWelcome: Boolean,
    val uiTexts: List<String>,
    val userTexts: List<String>,
    val clickables: Int,
    val toggleables: Int = 0,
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
        uiTexts = listOf("My photos"), userTexts = listOf("$LONG_NAME 1"), clickables = 1,
    ) { Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(tileLibrary())) },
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
        uiTexts = listOf("Please wait"), userTexts = listOf("$LONG_NAME 1"), clickables = 1,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(tileLibrary())).also {
            it.clock = virtualClock()
            it.lock.value = lockedAt(0)
        }
    },
    FitCase(
        "the lock with the panel showing 1,250 of about 8,000", false,
        uiTexts = listOf("Please wait: Photopher is looking for your photos.", "1,250 of about 8,000 · You can look around once this is finished."),
        userTexts = emptyList(), clickables = 1,
    ) {
        mainClock.autoAdvance = false
        Rig(snapshot = kotlinx.coroutines.flow.MutableStateFlow(tileLibrary())).also {
            it.clock = virtualClock()
            it.lock.value = lockedAt(-5_000, done = 1250, total = 8000)
        }
    },
)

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
fun DesktopComposeUiTest.assertInsideWindow(description: String, node: androidx.compose.ui.test.SemanticsNodeInteraction) {
    fun inside(): Boolean {
        val bounds = node.getUnclippedBoundsInRoot()
        return bounds.left.value >= 0f && bounds.top.value >= 0f && bounds.right.value <= FIT_WIDTH && bounds.bottom.value <= FIT_HEIGHT
    }
    if (!inside()) node.performScrollTo()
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
        assertInsideWindow("'$text'", onAllNodes(hasText(text), useUnmergedTree = true)[0])
    }
    val clickables = onAllNodes(hasClickAction().or(isToggleable()))
    val nodes = clickables.fetchSemanticsNodes()
    assertEquals(case.clickables, nodes.size, "the number of clickable controls")
    for (i in nodes.indices) assertInsideWindow("clickable control ${i + 1}", clickables[i])
}
