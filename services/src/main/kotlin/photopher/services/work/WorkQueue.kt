package photopher.services.work

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import photopher.core.library.UpToDateLibrary
import photopher.core.ports.Clock
import photopher.core.ports.JobRunner
import photopher.core.ports.LibraryCatchUp
import photopher.core.ports.LockJobs
import photopher.core.work.JobResult
import photopher.core.work.LibraryChange
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import photopher.core.work.LockState
import photopher.core.work.StopReason

/**
 * The scan lock. Jobs wait in an unlimited channel and run one at a time; [lockState] says whether the
 * app is locked and how far the running job has got.
 *
 * The lock goes on when a job is accepted, not when it starts, so a caller that has sent a job sees
 * `Locked` at once and the screen it switches to never shows the "nothing found" state in between. It
 * ends before the outcome is emitted whenever no other job is waiting.
 *
 * The lock lasts until the library has all of the job's changes, and the outcome brings them ([LibraryChange]). So what an
 * outcome says went away is never judged on a library that is still behind, and holds nothing the user does after the lock.
 *
 * [reportProblem] gets developer-facing lines (a full disk, an exception, a job nobody runs).
 */
class WorkQueue(
    private val runners: List<JobRunner>,
    private val clock: Clock,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) : LockJobs {
    private val state = MutableStateFlow<LockState>(LockState.Idle)
    private val outcomeFlow = MutableSharedFlow<LockOutcome>(replay = 0, extraBufferCapacity = OUTCOME_BUFFER)
    private val channel = Channel<LockJob>(Channel.UNLIMITED)

    // Guards `pending` and the lock-state changes that depend on it.
    private val lock = Any()
    private var pending = 0

    /** Whether the app is locked, and how far the job has got. */
    val lockState: StateFlow<LockState> get() = state

    /** How each job ended. Replay 0, buffer 16. */
    val outcomes: SharedFlow<LockOutcome> get() = outcomeFlow

    /**
     * Accepts [job]. When the lock is Idle it becomes `Locked(job.kind, 0, 0, now, job.folderName)` before this returns.
     * Never suspends for long: the channel is unlimited.
     */
    override suspend fun send(job: LockJob) {
        synchronized(lock) {
            pending++
            if (state.value is LockState.Idle) state.value = LockState.Locked(job.kind, 0, 0, clock.now(), job.folderName)
            channel.trySend(job)
        }
    }

    /**
     * Starts taking jobs in [scope]; returns the taking coroutine's Job. Call once, when [library] follows the catalog. A
     * [library] that fails to catch up is reported, and the job then ends with [LibraryChange.NONE].
     */
    fun start(scope: CoroutineScope, library: LibraryCatchUp): Job = scope.launch {
        try {
            for (job in channel) runOne(job, library)
        } finally {
            // Cancelled, or the channel closed: whatever was running no longer holds the lock.
            synchronized(lock) { state.value = LockState.Idle }
        }
    }

    private suspend fun runOne(job: LockJob, library: LibraryCatchUp) {
        // Before it too: what changed earlier is not this job's doing.
        val before = caughtUp(library)
        val ended = runCatchingJob(job)
        val after = caughtUp(library)
        val change = if (before == null || after == null) LibraryChange.NONE else LibraryChange(before.snapshot.version, after.snapshot, after.wentAway, after.changed)
        val outcome = when (ended) {
            is LockOutcome.Finished -> ended.copy(library = change)
            is LockOutcome.JobStopped -> ended.copy(library = change)
        }
        synchronized(lock) {
            pending--
            state.value = if (pending == 0) LockState.Idle else LockState.Locked(job.kind, 0, 0, clock.now(), job.folderName)
        }
        outcomeFlow.emit(outcome)
    }

    /** The [library] caught up with the catalog, or null when it can't: the lock must end all the same. */
    private suspend fun caughtUp(library: LibraryCatchUp): UpToDateLibrary? = try {
        library.upToDate()
    } catch (e: Exception) {
        // A library that has stopped following gives a cancellation too; only this queue's own ends the queue.
        currentCoroutineContext().ensureActive()
        reportProblem("the library could not catch up with a job: ${e::class.java.simpleName}: ${e.message}")
        null
    }

    private suspend fun runCatchingJob(job: LockJob): LockOutcome {
        val runner = runners.firstOrNull { job.kind in it.kinds }
        if (runner == null) {
            reportProblem("no runner takes a ${job.kind} job; it was dropped")
            return LockOutcome.JobStopped(job, StopReason.UNEXPECTED)
        }
        // The lock keeps the time it was accepted, whether that was this job or the one before it.
        synchronized(lock) {
            val startedAt = (state.value as? LockState.Locked)?.startedAt ?: clock.now()
            state.value = LockState.Locked(job.kind, 0, 0, startedAt, job.folderName)
        }
        return try {
            when (val result = runner.run(job, ::storeProgress)) {
                is JobResult.Done -> LockOutcome.Finished(job, result.result)
                JobResult.DiskFull -> {
                    reportProblem("the ${job.kind} job stopped: the disk is full")
                    LockOutcome.JobStopped(job, StopReason.DISK_FULL)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            reportProblem("the ${job.kind} job stopped unexpectedly: ${e::class.java.simpleName}: ${e.message}")
            LockOutcome.JobStopped(job, StopReason.UNEXPECTED)
        }
    }

    /** The scanner already merges progress monotonically, so the queue only stores the numbers. */
    private fun storeProgress(done: Int, aboutTotal: Int) {
        synchronized(lock) {
            val current = state.value
            if (current is LockState.Locked) state.value = current.copy(done = done, aboutTotal = aboutTotal)
        }
    }

    private companion object {
        const val OUTCOME_BUFFER = 16
    }
}
