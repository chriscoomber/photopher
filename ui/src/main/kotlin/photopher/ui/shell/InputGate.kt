package photopher.ui.shell

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import photopher.core.work.LockState

/**
 * The rule for input during a lock: none is allowed, except that the window can always be closed.
 * Later dialogs that work over a lock extend it here.
 */
object InputGate {
    /** True when the user may act on the app while [lock] is in force: only when nothing is locked. */
    fun allows(lock: LockState): Boolean = lock is LockState.Idle

    /**
     * Whether a key press must be stopped before it reaches the window. During a lock every key is stopped
     * except Alt+F4, which closes the window: the user can always leave, and what was saved stays.
     * Stopping Alt+F4 would block the close (tried), so it is let through by name.
     */
    fun blocksKey(lock: LockState, altPressed: Boolean, key: Key): Boolean =
        !allows(lock) && !(altPressed && key == Key.F4)
}

/**
 * While [locked], consumes every pointer event (press, release, move, scroll) in the initial pass, before any
 * child sees it. Handlers that skip consumed events, including every Foundation clickable, then do nothing.
 * A handler that listens without checking for consumption still fires, and must read the lock itself.
 */
fun Modifier.inputGate(locked: Boolean): Modifier =
    if (!locked) this
    else pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }
