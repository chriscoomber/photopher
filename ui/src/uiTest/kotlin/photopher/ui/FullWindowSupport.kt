package photopher.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import photopher.core.photo.PhotoId
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DIALOG_TAG
import photopher.ui.kit.EdgeSide
import photopher.ui.kit.FULL_WINDOW_TAG
import photopher.ui.kit.MESSAGE_BAR_TAG
import photopher.ui.kit.SETTINGS_PAGE_TAG
import photopher.ui.kit.edgeControlTag
import photopher.ui.kit.photoTileTag
import photopher.ui.photo.SHOW_IN_FULL_WINDOW_TAG
import photopher.ui.settings.EXPLAIN_AGAIN_TAG
import photopher.ui.shell.SETTINGS_TAG

/** Whether something with [tag] is on screen. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.isThere(tag: String): Boolean = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

/** Opens photo [id] of the level or album shown in the photo view. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openPhotoTile(id: Long) {
    val tile = hasTestTag(photoTileTag(PhotoId(id)))
    awaitUntil("the photos") { onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
    onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(tile)
    onNode(tile).performClick()
    awaitUntil("the photo view") { isThere(SHOW_IN_FULL_WINDOW_TAG) }
    // Long enough that the next press is one of its own.
    mainClock.advanceTimeBy(600)
    waitForIdle()
}

/** Clicks the tile of photo [id], whose file has gone, and waits until it is away. The clock has hardly moved since the click. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.clickGoneTile(id: Long) {
    val tile = hasTestTag(photoTileTag(PhotoId(id)))
    awaitUntil("the photos") { onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
    onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(tile)
    onNode(tile).performClick()
    // The tile is away while the photo view shows, too.
    awaitUntil("the message") { isThere(MESSAGE_BAR_TAG) && !isThere(SHOW_IN_FULL_WINDOW_TAG) && !isThere(photoTileTag(PhotoId(id))) }
}

/** Presses **Show in full window** in the photo view, and closes the explanation unless it is to stay ([explained]). */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.showInFullWindow(explained: Boolean = false) {
    onNode(hasTestTag(SHOW_IN_FULL_WINDOW_TAG)).performClick()
    awaitUntil("full window mode") { isThere(FULL_WINDOW_TAG) }
    waitForIdle()
    mainClock.advanceTimeBy(600)
    if (!explained && isThere(DIALOG_TAG)) {
        onNode(hasTestTag(DIALOG_MAIN_TAG)).performClick()
        mainClock.advanceTimeBy(600)
    }
    waitForIdle()
}

/** Opens photo [id] of the level or album shown, and fills the window with it. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.fillWindowWith(id: Long, explained: Boolean = false) {
    openPhotoTile(id)
    showInFullWindow(explained)
}

/** Moves the pointer to the middle of that edge of a window [width] wide, and waits until the control there has slid in. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.pointAtEdge(side: EdgeSide, width: Int = FIT_WIDTH) {
    onRoot().performMouseInput { moveTo(Offset(if (side == EdgeSide.LEFT) 60f else width - 60f, 320f)) }
    awaitUntil("the control at the $side edge") { isThere(edgeControlTag(side)) }
    mainClock.advanceTimeBy(250)
    waitForIdle()
}

/** Goes to Settings with the side bar's entry. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.openSettings() {
    awaitUntil("the side bar") { isThere(SETTINGS_TAG) }
    onNode(hasTestTag(SETTINGS_TAG)).performClick()
    awaitUntil("Settings") { isThere(SETTINGS_PAGE_TAG) }
    waitForIdle()
}

/** Presses **Show the explanation again** in Settings, and waits until it has gone. */
@OptIn(ExperimentalTestApi::class)
fun DesktopComposeUiTest.explainAgain() {
    onNode(hasTestTag(EXPLAIN_AGAIN_TAG)).performScrollTo().performClick()
    awaitUntil("the button to go") { !isThere(EXPLAIN_AGAIN_TAG) }
    waitForIdle()
}
