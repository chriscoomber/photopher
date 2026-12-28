package photopher.ui.shell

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
