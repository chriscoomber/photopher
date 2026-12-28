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

    /** The first look in a folder the user has just added. */
    FOLDER_ADDED,
}

/** A piece of work that locks the app. */
sealed interface LockJob {
    /** Which kind of lock this job puts on. */
    val kind: LockKind

    /** The friendly name of the folder the lock is about, for kinds whose heading names one; null otherwise. */
    val folderName: String? get() = null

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

    /** The first look in [folder], just added by the user under the friendly name [name]. */
    data class FolderAdded(val folder: TrackedFolderId, val name: String) : LockJob {
        override val kind: LockKind get() = LockKind.FOLDER_ADDED
        override val folderName: String get() = name
    }
}

/** Whether the app is locked, and how far the locking job has got. */
sealed interface LockState {
    /** Nothing is running. */
    data object Idle : LockState

    /**
     * [done] never exceeds [aboutTotal]; neither decreases within one job. [startedAt] is when the
     * job was accepted (the lock goes on at once, before the job runs). [folderName] is the running job's
     * [LockJob.folderName], for the panel's heading.
     */
    data class Locked(
        val kind: LockKind,
        val done: Int,
        val aboutTotal: Int,
        val startedAt: Instant,
        val folderName: String? = null,
    ) : LockState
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
