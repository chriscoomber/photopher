package photopher.ui.shell

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tells the second press of a double-click from a press of its own, for buttons whose press puts something else in the
 * same place: the next photo, or an Undo. The non-technical user often double-clicks buttons, and the second click must
 * not act on what has just appeared under the pointer. One guard serves the whole window, as a press can also move
 * the other buttons, or take away a message that covered them.
 *
 * Main thread only: [scope] runs on the main thread.
 */
class DoublePressGuard(private val scope: CoroutineScope) {
    private var holding = false

    /** True while a press would not count, being the second of a double-click. Asking starts nothing. */
    val isHolding: Boolean get() = holding

    /** Whether a press now counts: not when the last one that counted was less than [HOLD_MILLIS] ago. */
    fun accepts(): Boolean {
        if (holding) return false
        holding = true
        scope.launch {
            delay(HOLD_MILLIS)
            holding = false
        }
        return true
    }

    companion object {
        /** Windows' own standard time between the clicks of a double-click. */
        const val HOLD_MILLIS = 500L
    }
}

/**
 * Keeps the second press of a double-click from everything inside this: for tiles, which act on any press, where a dialog
 * that has just closed may have covered them. The mouse only; keys and scrolling are left alone.
 */
fun Modifier.ignoresSecondPress(guard: DoublePressGuard): Modifier = pointerInput(guard) {
    awaitPointerEventScope {
        while (true) {
            // Before any child sees it, as the input gate does.
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press && guard.isHolding) event.changes.forEach { it.consume() }
        }
    }
}
