package photopher.ui.shell

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DoublePressGuardTest {
    @Test
    fun `the second press of a double-click doesn't count, and a later one does`() = runTest {
        val guard = DoublePressGuard(backgroundScope)
        assertTrue(guard.accepts())
        advanceTimeBy(499)
        assertFalse(guard.accepts())
        // An ignored press doesn't put off the next one that counts.
        advanceTimeBy(1); runCurrent()
        assertTrue(guard.accepts())
    }

    @Test
    fun `asking whether it is holding starts nothing`() = runTest {
        val guard = DoublePressGuard(backgroundScope)
        assertFalse(guard.isHolding)
        assertTrue(guard.accepts())
        assertTrue(guard.isHolding)
        advanceTimeBy(500); runCurrent()
        assertFalse(guard.isHolding)
    }
}
