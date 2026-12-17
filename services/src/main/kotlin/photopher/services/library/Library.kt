package photopher.services.library

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import photopher.core.library.ChangeSet
import photopher.core.library.LibrarySnapshot
import photopher.core.ports.CatalogReader
import photopher.core.work.LockState

/**
 * The library's in-memory snapshot: loaded once from the catalog, then kept up to date from the catalog's
 * change sets without reading it again. While a lock is on, publications are spaced at least 300 ms apart
 * so a fast scan doesn't make the screens redraw hundreds of times a second.
 *
 * Everything that changes the model or publishes runs on [dispatcher], which must run one task at a time.
 * Time is coroutine time (it follows `delay`), so tests run it in virtual time. There is no clock to read in
 * coroutine time, so the 300 ms since the last publication is a timer started at each publication: it is
 * running or it has finished.
 */
class Library(
    private val catalogReader: CatalogReader,
    private val changes: SharedFlow<ChangeSet>,
    private val lockState: StateFlow<LockState>,
    private val dispatcher: CoroutineDispatcher,
) {
    private val published = MutableStateFlow(LibrarySnapshot.EMPTY)
    private val throttle = PublicationThrottle(INTERVAL_MILLIS)

    // [scope] is set once in [start] before anything else uses it, then only read; the rest is touched only on
    // [dispatcher].
    private lateinit var scope: CoroutineScope
    private lateinit var model: WorkingModel
    private var version = 0L
    private var holdOff: Job? = null
    private var scheduled: Job? = null
    private var changedSincePublication = false

    /** The latest snapshot; [LibrarySnapshot.EMPTY] until [start] returns. */
    val snapshot: StateFlow<LibrarySnapshot> get() = published

    /**
     * Loads from the catalog, subscribes to the change sets, then returns; collecting continues in [scope]
     * on the library's dispatcher. A change set emitted after this returns is never missed. Call once.
     */
    suspend fun start(scope: CoroutineScope) {
        val contents = catalogReader.loadLibrary()
        this.scope = scope
        withContext(dispatcher) {
            model = WorkingModel(contents)
            publish()
        }
        val subscribed = CompletableDeferred<Unit>()
        scope.launch(dispatcher) {
            changes.onSubscription { subscribed.complete(Unit) }.collect { onChange(it) }
        }
        scope.launch(dispatcher) {
            var wasLocked = lockState.value is LockState.Locked
            lockState.collect { state ->
                val isLocked = state is LockState.Locked
                if (wasLocked && !isLocked) onLockEnded()
                wasLocked = isLocked
            }
        }
        subscribed.await()
    }

    private fun onChange(change: ChangeSet) {
        if (!model.apply(change)) return
        changedSincePublication = true
        val timerRunning = holdOff?.isActive == true
        // The throttle's times: no time has passed while the timer runs, a whole interval has once it is done.
        val decision = throttle.onChange(
            nowMillis = if (timerRunning) 0 else INTERVAL_MILLIS,
            lastPublishedAtMillis = 0,
            locked = lockState.value is LockState.Locked,
            scheduled = scheduled?.isActive == true,
        )
        act(decision)
    }

    private fun onLockEnded() = act(throttle.onLockEnded(changedSincePublication))

    private fun act(decision: PublishDecision) {
        when (decision) {
            PublishDecision.PublishNow -> publish()
            is PublishDecision.ScheduleAt -> {
                val timer = holdOff
                scheduled = scope.launch(dispatcher) {
                    timer?.join()
                    // This job is the one `scheduled` holds and it is running: let go of it without cancelling itself.
                    scheduled = null
                    publish()
                }
            }
            PublishDecision.NoAction -> Unit
        }
    }

    /** Copies the model into the next snapshot, cancels a waiting publication and restarts the interval timer. */
    private fun publish() {
        scheduled?.cancel()
        scheduled = null
        version++
        published.value = model.snapshot(version)
        changedSincePublication = false
        holdOff?.cancel()
        holdOff = scope.launch(dispatcher) { delay(INTERVAL_MILLIS) }
    }

    private companion object {
        const val INTERVAL_MILLIS = 300L
    }
}
