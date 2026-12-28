package photopher.ui.shell

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import photopher.core.ports.Clock
import photopher.core.work.LockKind
import photopher.core.work.LockState
import java.time.Duration
import java.time.Instant

/** How many photos have been dealt with out of about how many have been found. */
data class ProgressCount(val done: Int, val aboutTotal: Int)

/** What the lock puts over the app. */
sealed interface LockOverlay {
    /** Nothing: the app is not locked. */
    data object None : LockOverlay

    /** The lock has only just started: a small "please wait" sign. */
    data object BusySign : LockOverlay

    /**
     * The progress panel. [fraction] is in 0 to 1 (0 when nothing has been found yet); [count] is null while
     * nothing has been found yet. [folderName] is the added folder's name for an added folder's lock, else null.
     */
    data class Panel(val kind: LockKind, val fraction: Float, val count: ProgressCount?, val folderName: String? = null) : LockOverlay
}

/**
 * What the shell shows for the scan lock: nothing, the busy sign for the first second, then the progress
 * panel until the lock ends. Time is read from the injected [clock], so tests can run it in virtual time.
 *
 * Main thread only. [scope] runs the collecting coroutine.
 */
class ShellState(private val lockState: StateFlow<LockState>, private val clock: Clock, scope: CoroutineScope) {
    // The lock's start is its first Locked state's time: the done count and total change while it runs, and
    // later states may carry a later time (a queued job), but the panel, once showing, stays until the lock ends.
    private var lockStartedAt: Instant? = null
    private var panelReached = false

    private val overlayState = MutableStateFlow(overlayFor(lockState.value))
    private val lockedState = MutableStateFlow(!InputGate.allows(lockState.value))

    /** What to draw over the app now. */
    val overlay: StateFlow<LockOverlay> get() = overlayState

    /** True while the app is locked: input is ignored and every control looks greyed out. */
    val locked: StateFlow<Boolean> get() = lockedState

    init {
        scope.launch {
            lockState.collectLatest { lock ->
                lockedState.value = !InputGate.allows(lock)
                overlayState.value = overlayFor(lock)
                val startedAt = lockStartedAt
                if (overlayState.value == LockOverlay.BusySign && startedAt != null) {
                    delay(PANEL_AFTER.toMillis() - Duration.between(startedAt, clock.now()).toMillis())
                    // Collecting restarts on every new lock state, so [lock] is still the latest here.
                    overlayState.value = overlayFor(lock)
                }
            }
        }
    }

    private fun overlayFor(lock: LockState): LockOverlay {
        if (lock !is LockState.Locked) {
            lockStartedAt = null
            panelReached = false
            return LockOverlay.None
        }
        val startedAt = lockStartedAt ?: lock.startedAt.also { lockStartedAt = it }
        if (!panelReached && Duration.between(startedAt, clock.now()) >= PANEL_AFTER) panelReached = true
        return if (panelReached) LockOverlay.Panel(lock.kind, fractionOf(lock), countOf(lock), lock.folderName) else LockOverlay.BusySign
    }

    private fun fractionOf(lock: LockState.Locked): Float =
        if (lock.aboutTotal == 0) 0f else lock.done.toFloat() / lock.aboutTotal

    private fun countOf(lock: LockState.Locked): ProgressCount? =
        if (lock.aboutTotal == 0) null else ProgressCount(lock.done, lock.aboutTotal)

    private companion object {
        /** The busy sign becomes the panel this long after the lock was accepted. */
        val PANEL_AFTER: Duration = Duration.ofMillis(1000)
    }
}
