package photopher.ui.shell

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.ports.Clock
import photopher.core.work.LockKind
import photopher.core.work.LockState
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ShellStateTest {
    private val base = Instant.parse("2026-01-01T00:00:00Z")

    private class Rig(val lock: MutableStateFlow<LockState>, val clock: Clock, val shell: ShellState)

    private fun TestScope.rig(): Rig {
        val clock = Clock { base.plusMillis(currentTime) }
        val lock = MutableStateFlow<LockState>(LockState.Idle)
        val shell = ShellState(lock, clock, backgroundScope)
        runCurrent()
        return Rig(lock, clock, shell)
    }

    private fun Rig.startLock(done: Int = 0, total: Int = 0, startedAt: Instant = clock.now()) {
        lock.value = LockState.Locked(LockKind.FIRST_SCAN, done, total, startedAt)
    }

    @Test
    fun `shows nothing when idle`() = runTest {
        val r = rig()
        assertEquals(LockOverlay.None, r.shell.overlay.value)
    }

    @Test
    fun `shows the busy sign as soon as a lock starts`() = runTest {
        val r = rig()
        r.startLock()
        runCurrent()
        assertEquals(LockOverlay.BusySign, r.shell.overlay.value)
    }

    @Test
    fun `replaces the busy sign with the panel one second after the lock started`() = runTest {
        val r = rig()
        r.startLock()
        runCurrent()
        advanceTimeBy(999)
        runCurrent()
        assertEquals(LockOverlay.BusySign, r.shell.overlay.value)
        advanceTimeBy(1)
        runCurrent()
        assertTrue(r.shell.overlay.value is LockOverlay.Panel)
    }

    @Test
    fun `an added folder's panel carries the folder's name`() = runTest {
        val r = rig()
        r.lock.value = LockState.Locked(LockKind.FOLDER_ADDED, 0, 0, r.clock.now(), "Holidays")
        runCurrent()
        advanceTimeBy(1000)
        runCurrent()
        assertEquals(LockOverlay.Panel(LockKind.FOLDER_ADDED, 0f, null, "Holidays"), r.shell.overlay.value)
    }

    @Test
    fun `a lock that ends within a second never shows the panel`() = runTest {
        val r = rig()
        val seen = mutableListOf<LockOverlay>()
        backgroundScope.launch { r.shell.overlay.collect { seen += it } }
        r.startLock()
        runCurrent()
        advanceTimeBy(500)
        r.lock.value = LockState.Idle
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertTrue(seen.none { it is LockOverlay.Panel }, "Saw $seen")
        assertEquals(LockOverlay.None, r.shell.overlay.value)
    }

    @Test
    fun `a lock already older than a second shows the panel at once`() = runTest {
        val r = rig()
        advanceTimeBy(10_000)
        r.startLock(done = 3, total = 10, startedAt = r.clock.now().minusSeconds(5))
        runCurrent()
        assertEquals(
            LockOverlay.Panel(LockKind.FIRST_SCAN, 0.3f, ProgressCount(3, 10)),
            r.shell.overlay.value,
        )
    }

    @Test
    fun `the panel follows the done count and the total`() = runTest {
        val r = rig()
        r.startLock(done = 1250, total = 8000)
        runCurrent()
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(
            LockOverlay.Panel(LockKind.FIRST_SCAN, 0.15625f, ProgressCount(1250, 8000)),
            r.shell.overlay.value,
        )
        r.startLock(done = 2000, total = 8000)
        runCurrent()
        assertEquals(
            LockOverlay.Panel(LockKind.FIRST_SCAN, 0.25f, ProgressCount(2000, 8000)),
            r.shell.overlay.value,
        )
    }

    @Test
    fun `the panel shows no count while nothing has been found`() = runTest {
        val r = rig()
        r.startLock(done = 0, total = 0)
        runCurrent()
        advanceTimeBy(1_000)
        runCurrent()
        val panel = r.shell.overlay.value as LockOverlay.Panel
        assertEquals(null, panel.count)
    }

    @Test
    fun `the bar is empty while nothing has been found`() = runTest {
        val r = rig()
        r.startLock(done = 0, total = 0)
        runCurrent()
        advanceTimeBy(1_000)
        runCurrent()
        val panel = r.shell.overlay.value as LockOverlay.Panel
        assertEquals(0f, panel.fraction)
    }

    @Test
    fun `the panel goes as soon as the lock ends`() = runTest {
        val r = rig()
        r.startLock(done = 5, total = 10)
        runCurrent()
        advanceTimeBy(3_000)
        runCurrent()
        assertTrue(r.shell.overlay.value is LockOverlay.Panel)
        r.lock.value = LockState.Idle
        runCurrent()
        assertEquals(LockOverlay.None, r.shell.overlay.value)
    }

    @Test
    fun `a new lock starts with the busy sign again`() = runTest {
        val r = rig()
        r.startLock()
        runCurrent()
        advanceTimeBy(1_500)
        runCurrent()
        r.lock.value = LockState.Idle
        runCurrent()
        r.startLock()
        runCurrent()
        assertEquals(LockOverlay.BusySign, r.shell.overlay.value)
    }

    @Test
    fun `is locked while a lock is on and not otherwise`() = runTest {
        val r = rig()
        assertFalse(r.shell.locked.value)
        r.startLock()
        runCurrent()
        assertTrue(r.shell.locked.value)
        r.lock.value = LockState.Idle
        runCurrent()
        assertFalse(r.shell.locked.value)
    }
}
