package photopher.ui.shell

import photopher.core.work.LockKind
import photopher.core.work.LockState
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InputGateTest {
    @Test
    fun `allows input when idle`() {
        assertTrue(InputGate.allows(LockState.Idle))
    }

    @Test
    fun `allows no input during a lock`() {
        assertFalse(InputGate.allows(LockState.Locked(LockKind.FIRST_SCAN, 0, 0, Instant.EPOCH)))
    }
}
