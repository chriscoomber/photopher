package photopher.ui.shell

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import photopher.core.photo.PhotoId

/** What a press on the photos and tiles was on. */
sealed interface PressedTile {
    /** The photo [id], which stays on screen when pressed while selecting. */
    data class Photo(val id: PhotoId) : PressedTile

    /** A group tile: other tiles take its place when it opens. */
    data object Group : PressedTile
}

/**
 * Makes a double-click count once around selecting, full window mode and the dialogs of a folder, by where and when the mouse was pressed. A press is the second of a
 * double-click when it comes within [HOLD_MILLIS] of the last press that counted, at the same spot. Such a press is ignored:
 * - everywhere in the window, when the first one started or stopped selecting: the bar that has appeared under the pointer must
 *   not be pressed, and neither must a photo that has moved there. The same when it entered or left full window mode, which
 *   changes everything under the pointer, and when it opened or closed a dialog of a folder: neither a button of the dialog nor
 *   one behind it must be pressed;
 * - on the photos and group tiles, while selecting: the photo stays ticked, and nothing is ticked in a group that has just opened
 *   there. Except on another photo than the first press was on: the photos were scrolled in between, by whatever means, so these are
 *   clicks on two photos and both count.
 *
 * It is not [DoublePressGuard], which ignores every press for a while wherever it is: here no quick click on another photo
 * may be lost, and no quick step to another photo. Anything else it lets through. Main thread only.
 */
class SameSpotGuard {
    private class Press(val at: Offset, val millis: Long, val selecting: Boolean, val fullWindow: Boolean, val folderDialog: Boolean) {
        /** Null for a press on no tile, such as one on **Up**. */
        var tile: PressedTile? = null
    }

    private var counted: Press? = null
    private var countedBefore: Press? = null
    private var isSecond = false

    /**
     * Call it for every press, before anything else sees it: [at] in the window at the time [millis], with whether she is
     * [selecting], whether a photo fills the window ([fullWindow]) and whether a dialog of a folder is open ([folderDialog]) now. Presses closer than [spot] are at the same spot. True when the press must be ignored everywhere.
     */
    fun ignoresPress(at: Offset, millis: Long, selecting: Boolean, spot: Float, fullWindow: Boolean = false, folderDialog: Boolean = false): Boolean {
        val first = counted
        isSecond = first != null && millis - first.millis < HOLD_MILLIS && (at - first.at).getDistance() < spot
        countedBefore = first
        counted = Press(at, millis, selecting, fullWindow, folderDialog)
        val changedUnderIt = first?.selecting != selecting || first.fullWindow != fullWindow || first.folderDialog != folderDialog
        return ignoredWhen(isSecond && changedUnderIt)
    }

    /** For a press on [tile] that has just been let through by [ignoresPress]: true when it must be ignored there. */
    fun ignoresPressOn(tile: PressedTile): Boolean {
        val press = counted ?: return false
        press.tile = tile
        val first = countedBefore?.tile
        val onAnotherPhoto = first is PressedTile.Photo && first != tile
        return ignoredWhen(isSecond && press.selecting && !onAnotherPhoto)
    }

    private fun ignoredWhen(ignored: Boolean): Boolean {
        // The next press is held against the last that counted, so an ignored one puts nothing off.
        if (ignored) counted = countedBefore
        return ignored
    }

    companion object {
        /** Windows' own standard time between the clicks of a double-click. */
        const val HOLD_MILLIS = DoublePressGuard.HOLD_MILLIS
    }
}

/**
 * For the whole window: shows [guard] every press of the main mouse button before anything inside sees it, and keeps those it
 * ignores from everything. Presses closer than [spot] are at the same spot: use the gap between two photos, so clicks on two
 * photos never are. [selecting], [fullWindow] and [folderDialog] tell whether she is selecting, whether a photo fills the window and
 * whether a dialog of a folder is open, at that moment. Presses a lock has used up are left out.
 */
fun Modifier.ignoresSecondAtSpot(
    guard: SameSpotGuard, spot: Dp, selecting: () -> Boolean, fullWindow: () -> Boolean, folderDialog: () -> Boolean,
): Modifier = pointerInput(guard, spot) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (!event.isMainPress()) continue
            val press = event.changes.first()
            val ignored = guard.ignoresPress(press.position, press.uptimeMillis, selecting(), spot.toPx(), fullWindow(), folderDialog())
            if (ignored) event.changes.forEach { it.consume() }
        }
    }
}

/** For one photo or group [tile] inside [ignoresSecondAtSpot]: keeps the presses from it that [guard] ignores there. */
fun Modifier.ignoresSecondOn(tile: PressedTile, guard: SameSpotGuard): Modifier = pointerInput(guard, tile) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.isMainPress() && guard.ignoresPressOn(tile)) event.changes.forEach { it.consume() }
        }
    }
}

// The event's button (the back button must go on moving her) is still marked experimental.
@OptIn(ExperimentalComposeUiApi::class)
private fun PointerEvent.isMainPress(): Boolean =
    type == PointerEventType.Press && button == PointerButton.Primary && changes.none { it.isConsumed }
