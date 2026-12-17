package photopher.core.work

import photopher.core.place.TrackedFolderId
import photopher.core.scan.ScanResult
import java.time.Instant

/** The kinds of work that lock the app while they run. */
enum class LockKind {
    /** The first look in the folders chosen on Welcome. */
    FIRST_SCAN,

    /** The check of every tracked folder each time the app starts. */
    STARTUP_CHECK,
}

/** A piece of work that locks the app. */
sealed interface LockJob {
    /** Which kind of lock this job puts on. */
    val kind: LockKind

    /** The first look for photos in the [folders] the user just chose. */
    data class FirstScan(val folders: List<TrackedFolderId>) : LockJob {
        override val kind: LockKind get() = LockKind.FIRST_SCAN
    }

    /**
     * The check made each time the app starts: every tracked folder, read from the catalog when the job
     * runs, so it takes in what was added, changed or deleted while the app was closed.
     */
    data object StartupCheck : LockJob {
        override val kind: LockKind get() = LockKind.STARTUP_CHECK
    }
}

/** Whether the app is locked, and how far the locking job has got. */
sealed interface LockState {
    /** Nothing is running. */
    data object Idle : LockState

    /**
     * [done] never exceeds [aboutTotal]; neither decreases within one job. [startedAt] is when the
     * job was accepted (the lock goes on at once, before the job runs).
     */
    data class Locked(val kind: LockKind, val done: Int, val aboutTotal: Int, val startedAt: Instant) : LockState
}

/** What a runner gives back for a job. */
sealed interface JobResult {
    /** The job ran to its end. */
    data class Done(val result: ScanResult.Finished) : JobResult

    /** The job stopped because there was no room to write. */
    data object DiskFull : JobResult
}

/** Why a job stopped early. */
enum class StopReason { DISK_FULL, UNEXPECTED }

/** How a lock job ended. */
sealed interface LockOutcome {
    /** The job this is about. */
    val job: LockJob

    /** The job ran to its end. */
    data class Finished(override val job: LockJob, val result: ScanResult.Finished) : LockOutcome

    /** The job stopped early for [reason]. */
    data class JobStopped(override val job: LockJob, val reason: StopReason) : LockOutcome
}
