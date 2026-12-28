package photopher.ui.browse

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import photopher.core.grouping.ShowBy
import photopher.core.ports.SaveResult
import photopher.core.work.LockState
import photopher.services.settings.Prefs
import photopher.ui.nav.NavState

/**
 * Changing how My photos is shown. A choice is saved in [prefs] first, and only then does [nav] go to it, so what is
 * on screen is always what the next start opens with. When it can't be saved nothing changes, and until a screen
 * message exists for that, [reportProblem] is all that is told.
 *
 * Main thread only; [scope] runs on the main thread.
 */
class ShowByChoice(
    private val prefs: Prefs,
    private val nav: NavState,
    private val lockState: StateFlow<LockState>,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = System.err::println,
) {
    // One change at a time, in the order pressed, each compared with what the one before it left: the last wins.
    private val changing = Mutex()

    /**
     * A **Show by** button: saves [showBy] and shows its top level, scrolled to the top. Does nothing when it is the
     * choice in force already, or during a lock.
     */
    fun choose(showBy: ShowBy) {
        if (lockState.value is LockState.Locked) return
        scope.launch {
            changing.withLock {
                if (showBy != prefs.settings.value.showBy && save(showBy)) nav.changeShowBy(showBy)
            }
        }
    }

    /**
     * Makes [showBy] the choice in force, then calls [go], which takes [nav] to a place in it. When it can't be saved
     * [go] is not called, so the user stays where she is. For going straight to a group from a message. [go] may
     * suspend to work out where to go: a **Show by** button pressed meanwhile waits for it, and so wins.
     */
    fun chooseThen(showBy: ShowBy, go: suspend () -> Unit) {
        scope.launch { changing.withLock { if (save(showBy)) go() } }
    }

    /** Saves [showBy], writing nothing when it is in force already; false when it could not be saved. */
    private suspend fun save(showBy: ShowBy): Boolean {
        val problem = try {
            when (prefs.update { it.copy(showBy = showBy) }) {
                is SaveResult.Ok -> return true
                SaveResult.DiskFull -> "the disk is full"
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            e.toString()
        }
        reportProblem("Photopher could not save how photos are shown: $problem")
        return false
    }
}
