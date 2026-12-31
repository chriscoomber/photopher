package photopher.core.ports

import photopher.core.library.UpToDateLibrary
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import photopher.core.work.LockKind
import java.time.Instant

/** Accepts lock jobs. Implemented by the work queue, which turns the lock on before [send] returns. */
fun interface LockJobs {
    /** Accepts [job]; never waits for it to run. */
    suspend fun send(job: LockJob)
}

/** The library, asked to catch up with the catalog. Implemented by the library. */
fun interface LibraryCatchUp {
    /**
     * Waits until the library's snapshot has every change of the catalog writes that have returned, and gives it with the photos
     * whose files took them away since the last call. Publishes at once what was still waiting. Fails, rather than waiting for ever, when the library
     * follows the catalog no longer.
     */
    suspend fun upToDate(): UpToDateLibrary
}

/** Runs lock jobs of [kinds]. */
interface JobRunner {
    /** The kinds of job this runner can run. */
    val kinds: Set<LockKind>

    /** Runs [job], reporting progress to [progress]; expected failures come back as a [JobResult]. */
    suspend fun run(job: LockJob, progress: LockProgress): JobResult
}

/** Receives a running job's progress. May be called from any thread. */
fun interface LockProgress {
    /** [done] of about [aboutTotal] files are decided. */
    fun update(done: Int, aboutTotal: Int)
}

/** Wall-clock time; tests tie it to virtual time. */
fun interface Clock {
    /** The current time. */
    fun now(): Instant
}

/** The real clock. */
object SystemClock : Clock {
    override fun now(): Instant = Instant.now()
}
