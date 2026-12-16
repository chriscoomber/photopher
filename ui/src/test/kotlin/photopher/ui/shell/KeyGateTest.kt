package photopher.ui.shell

import androidx.compose.ui.input.key.Key
import photopher.core.work.LockKind
import photopher.core.work.LockState
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeyGateTest {
    private val locked = LockState.Locked(LockKind.FIRST_SCAN, 0, 0, Instant.EPOCH)

    @Test
    fun `stops no key when idle`() {
        for (key in listOf(Key.A, Key.Enter, Key.Tab, Key.F4)) {
            assertFalse(InputGate.blocksKey(LockState.Idle, altPressed = false, key = key), "$key")
        }
        assertFalse(InputGate.blocksKey(LockState.Idle, altPressed = true, key = Key.F4))
    }

    @Test
    fun `stops every ordinary key during a lock`() {
        for (key in listOf(Key.A, Key.Enter, Key.Tab, Key.Spacebar, Key.Escape, Key.DirectionDown, Key.Backspace)) {
            assertTrue(InputGate.blocksKey(locked, altPressed = false, key = key), "$key")
        }
    }

    @Test
    fun `lets Alt and F4 through during a lock so the window can always be closed`() {
        assertFalse(InputGate.blocksKey(locked, altPressed = true, key = Key.F4))
    }

    @Test
    fun `stops F4 alone and Alt with another key during a lock`() {
        assertTrue(InputGate.blocksKey(locked, altPressed = false, key = Key.F4))
        assertTrue(InputGate.blocksKey(locked, altPressed = true, key = Key.Tab))
        assertTrue(InputGate.blocksKey(locked, altPressed = true, key = Key.F3))
    }
}
