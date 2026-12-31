package photopher.ui.shell

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import photopher.core.library.LibrarySnapshot
import photopher.core.ports.LockJobs
import photopher.core.work.LockJob
import photopher.core.work.LockState
import photopher.ui.dialogs.DialogFlow
import photopher.ui.nav.NavState
import photopher.ui.select.SelectionState

/**
 * **Look for new photos** in the side bar: starts the look in every chosen folder, with its lock, and takes away the message of the look before,
 * so the one showing is always about her last press. How it ended is told by [AfterChange].
 *
 * A press does nothing without folders, during a lock, while [selecting], while a photo fills the window, while any of [dialogFlows] is under
 * way, and as the second of a double-click, which could come after a very short look.
 *
 * The lock is on when [start] returns. So whatever looks at it afterwards, such as the start of a [DialogFlow], finds it, and the two can never
 * cross. Main thread only; [scope] runs on the main thread.
 */
class LookForNewPhotosFlow(
    private val lockJobs: LockJobs,
    private val snapshot: StateFlow<LibrarySnapshot>,
    private val lockState: StateFlow<LockState>,
    private val nav: NavState,
    private val selecting: SelectionState,
    private val dialogFlows: List<DialogFlow>,
    private val messages: MessagesState,
    private val doublePress: DoublePressGuard,
    private val scope: CoroutineScope,
) {
    /** The button's press. */
    fun start() {
        if (!canStart() || !doublePress.accepts()) return
        messages.lookStarted()
        // At once rather than when the thread is next free: sending puts the lock on and never waits.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { lockJobs.send(LockJob.LookForNewPhotos) }
    }

    private fun canStart() = InputGate.allows(lockState.value) && snapshot.value.trackedFolders.isNotEmpty() &&
        !selecting.isSelecting && !nav.fullWindow.value && dialogFlows.none { it.isUnderWay() }
}
