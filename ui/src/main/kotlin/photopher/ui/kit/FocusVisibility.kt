package photopher.ui.kit

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.key.Key
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** True while every kit control must look greyed out and ignore input (a lock is on). */
val LocalInputLocked: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** True when focus rings may be drawn: only after the keyboard has been used, never after a mouse press. */
val LocalFocusVisible: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/**
 * Whether focus rings show. A mouse user would see a ring after every click if rings always showed, so they
 * appear only once a key that moves or presses is used, and go again on the next pointer press.
 *
 * Starts hidden. Main thread only. A plain state holder: no composition is needed to use or test it. The window
 * root feeds it from its key and pointer handlers and provides [LocalFocusVisible] from [visible].
 */
class FocusVisibility {
    private val state = MutableStateFlow(false)

    /** Whether focus rings show right now. */
    val visible: StateFlow<Boolean> get() = state

    /**
     * A key went down. Tab, the arrows, Space, Enter and keypad Enter make focus visible; any other key leaves it
     * as it was. Callers pass key-down events only.
     */
    fun onKeyDown(key: Key) {
        if (key in KEYS_THAT_MOVE_OR_PRESS) state.value = true
    }

    /** Any pointer button went down: focus rings go. */
    fun onPointerPress() {
        state.value = false
    }

    private companion object {
        val KEYS_THAT_MOVE_OR_PRESS = setOf(
            Key.Tab, Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight,
            Key.Spacebar, Key.Enter, Key.NumPadEnter,
        )
    }
}
