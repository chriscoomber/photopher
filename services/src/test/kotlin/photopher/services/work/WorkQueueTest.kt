package photopher.services.work

import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.library.UpToDateLibrary
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.place.PathKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.place.TrackedFolderId
import photopher.core.ports.Clock
import photopher.core.ports.JobRunner
import photopher.core.ports.LibraryCatchUp
import photopher.core.ports.LockProgress
import photopher.core.scan.ScanResult
import photopher.core.work.JobResult
import photopher.core.work.LibraryChange
import photopher.core.work.LockJob
import photopher.core.work.LockKind
import photopher.core.work.LockOutcome
import photopher.core.work.LockState
import photopher.core.work.StopReason
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class WorkQueueTest {
    private val first = LockJob.FirstScan(listOf(TrackedFolderId(1)))
    private val second = LockJob.FirstScan(listOf(TrackedFolderId(2)))
    private val third = LockJob.FirstScan(listOf(TrackedFolderId(3)))
    private val finishedScan = ScanResult.Finished(emptyList(), emptyList(), newPhotos = 4, skippedItems = 1)

    /** A library that never holds or changes anything. */
    private val emptyLibrary = LibraryCatchUp { UpToDateLibrary(LibrarySnapshot.EMPTY, emptyList()) }

    private class Runner(var body: suspend (LockJob, LockProgress) -> JobResult) : JobRunner {
        override val kinds: Set<LockKind> = setOf(LockKind.FIRST_SCAN, LockKind.FOLDER_ADDED)
        override suspend fun run(job: LockJob, progress: LockProgress): JobResult = body(job, progress)
    }

    /**
     * Runs everything that is due, including work started in `backgroundScope`. The library's own
     * `advanceUntilIdle` stops as soon as only background work is left, so it would never run the queue.
     */
    private fun TestScope.advanceUntilIdle() {
        advanceTimeBy(60_000)
        runCurrent()
    }

    private fun TestScope.virtualClock() = Clock { Instant.ofEpochMilli(testScheduler.currentTime) }

    private fun TestScope.newQueue(runner: Runner?, problems: MutableList<String> = mutableListOf()) =
        WorkQueue(listOfNotNull(runner), virtualClock()) { problems += it }

    private fun TestScope.outcomesOf(queue: WorkQueue): MutableList<LockOutcome> {
        val seen = mutableListOf<LockOutcome>()
        // Unconfined, so the collector is subscribed before anything is emitted.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { queue.outcomes.collect { seen += it } }
        return seen
    }

    @Test
    fun `runs one job at a time`() = runTest {
        val running = AtomicInteger()
        var highest = 0
        var ran = 0
        val runner = Runner { _, _ ->
            highest = maxOf(highest, running.incrementAndGet())
            delay(100)
            running.decrementAndGet()
            ran++
            JobResult.Done(finishedScan)
        }
        val queue = newQueue(runner)
        listOf(first, second, third).forEach { queue.send(it) }
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(3, ran)
        assertEquals(1, highest)
    }

    @Test
    fun `a job locks with its kind and the time it was accepted`() = runTest {
        var seen: LockState? = null
        lateinit var queue: WorkQueue
        queue = newQueue(Runner { _, _ -> seen = queue.lockState.value; JobResult.Done(finishedScan) })
        delay(5_000)
        queue.send(first)
        // The queue starts later: the lock keeps the time the job was accepted.
        delay(1_000)
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(LockState.Locked(LockKind.FIRST_SCAN, 0, 0, Instant.ofEpochMilli(5_000)), seen)
    }

    @Test
    fun `an added folder's lock carries the folder's name, from the moment it is accepted`() = runTest {
        var seen: LockState? = null
        lateinit var queue: WorkQueue
        queue = newQueue(Runner { _, _ -> seen = queue.lockState.value; JobResult.Done(finishedScan) })
        queue.send(LockJob.FolderAdded(TrackedFolderId(7), "Holidays"))
        assertEquals("Holidays", (queue.lockState.value as LockState.Locked).folderName)
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(LockState.Locked(LockKind.FOLDER_ADDED, 0, 0, Instant.ofEpochMilli(0), "Holidays"), seen)
    }

    @Test
    fun `progress keeps the added folder's name`() = runTest {
        var seen: LockState? = null
        lateinit var queue: WorkQueue
        queue = newQueue(Runner { _, progress ->
            progress.update(3, 10)
            seen = queue.lockState.value
            JobResult.Done(finishedScan)
        })
        queue.send(LockJob.FolderAdded(TrackedFolderId(7), "Holidays"))
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals("Holidays", (seen as LockState.Locked).folderName)
    }

    @Test
    fun `progress from the runner updates the lock state`() = runTest {
        var seen: LockState? = null
        lateinit var queue: WorkQueue
        queue = newQueue(Runner { _, progress ->
            progress.update(3, 10)
            seen = queue.lockState.value
            JobResult.Done(finishedScan)
        })
        queue.send(first)
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        val locked = assertIs<LockState.Locked>(seen)
        assertEquals(3, locked.done)
        assertEquals(10, locked.aboutTotal)
        assertEquals(LockKind.FIRST_SCAN, locked.kind)
    }

    @Test
    fun `the lock ends before the outcome is emitted`() = runTest {
        lateinit var queue: WorkQueue
        queue = newQueue(Runner { _, _ -> JobResult.Done(finishedScan) })
        val lockWhenEmitted = mutableListOf<LockState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            queue.outcomes.collect { lockWhenEmitted += queue.lockState.value }
        }
        queue.send(first)
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(listOf<LockState>(LockState.Idle), lockWhenEmitted)
    }

    @Test
    fun `a finished job emits its result`() = runTest {
        val queue = newQueue(Runner { _, _ -> JobResult.Done(finishedScan) })
        val outcomes = outcomesOf(queue)
        queue.send(first)
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(listOf<LockOutcome>(LockOutcome.Finished(first, finishedScan)), outcomes)
        assertEquals(LockState.Idle, queue.lockState.value)
    }

    @Test
    fun `a full disk ends the lock and emits a stopped outcome for a full disk`() = runTest {
        val problems = mutableListOf<String>()
        val queue = newQueue(Runner { _, _ -> JobResult.DiskFull }, problems)
        val outcomes = outcomesOf(queue)
        queue.send(first)
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(listOf<LockOutcome>(LockOutcome.JobStopped(first, StopReason.DISK_FULL)), outcomes)
        assertEquals(LockState.Idle, queue.lockState.value)
        assertEquals(1, problems.size)
    }

    @Test
    fun `an exception ends the lock, emits a stopped outcome and reports the problem`() = runTest {
        val problems = mutableListOf<String>()
        val queue = newQueue(Runner { _, _ -> throw IllegalStateException("the catalog blew up") }, problems)
        val outcomes = outcomesOf(queue)
        queue.send(first)
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(listOf<LockOutcome>(LockOutcome.JobStopped(first, StopReason.UNEXPECTED)), outcomes)
        assertEquals(LockState.Idle, queue.lockState.value)
        val report = problems.single()
        assertTrue("IllegalStateException" in report, report)
        assertTrue("the catalog blew up" in report, report)
    }

    @Test
    fun `the next job still runs after one that failed`() = runTest {
        val queue = newQueue(Runner { job, _ -> if (job == first) error("broken") else JobResult.Done(finishedScan) })
        val outcomes = outcomesOf(queue)
        queue.send(first)
        queue.send(second)
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(
            listOf(LockOutcome.JobStopped(first, StopReason.UNEXPECTED), LockOutcome.Finished(second, finishedScan)),
            outcomes,
        )
    }

    @Test
    fun `a job no runner takes is stopped as unexpected`() = runTest {
        val problems = mutableListOf<String>()
        val queue = newQueue(runner = null, problems = problems)
        val outcomes = outcomesOf(queue)
        queue.send(first)
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(listOf<LockOutcome>(LockOutcome.JobStopped(first, StopReason.UNEXPECTED)), outcomes)
        assertEquals(LockState.Idle, queue.lockState.value)
        assertEquals(1, problems.size)
    }

    @Test
    fun `cancelling ends the lock and emits nothing`() = runTest {
        val queue = newQueue(Runner { _, _ -> awaitCancellation() })
        val outcomes = outcomesOf(queue)
        queue.send(first)
        queue.send(second)
        val loop = queue.start(backgroundScope, emptyLibrary)
        runCurrent()
        assertIs<LockState.Locked>(queue.lockState.value)
        loop.cancel()
        advanceUntilIdle()
        assertEquals(LockState.Idle, queue.lockState.value)
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun `the lock is on as soon as a job is accepted, before it runs`() = runTest {
        delay(250)
        val queue = newQueue(Runner { _, _ -> JobResult.Done(finishedScan) })
        queue.send(first)
        // The queue has not been started: nothing has run yet.
        assertEquals(LockState.Locked(LockKind.FIRST_SCAN, 0, 0, Instant.ofEpochMilli(250)), queue.lockState.value)
    }

    @Test
    fun `the lock stays on between two queued jobs`() = runTest {
        val queue = newQueue(Runner { _, _ -> delay(10); JobResult.Done(finishedScan) })
        val states = mutableListOf<LockState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { queue.lockState.collect { states += it } }
        queue.send(first)
        queue.send(second)
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(LockState.Idle, states.first())
        assertEquals(LockState.Idle, states.last())
        assertTrue(states.drop(1).dropLast(1).none { it is LockState.Idle }, "went idle between the jobs: $states")
        assertTrue(states.any { it is LockState.Locked })
    }

    @Test
    fun `jobs run in the order they were sent`() = runTest {
        val order = mutableListOf<LockJob>()
        val queue = newQueue(Runner { job, _ -> order += job; JobResult.Done(finishedScan) })
        listOf(second, first, third).forEach { queue.send(it) }
        queue.start(backgroundScope, emptyLibrary)
        advanceUntilIdle()
        assertEquals(listOf<LockJob>(second, first, third), order)
    }

    // ---- The library behind an outcome ----

    private fun library(version: Long) = LibrarySnapshot.EMPTY.copy(version = version)

    private fun photo(id: Long) = PhotoSummary(PhotoId(id), FolderId(1), "p$id.jpg", PathKey("P$id.JPG"), null, Camera.NOT_RECORDED)

    @Test
    fun `the lock lasts and the outcome waits until the library has all of the job's changes`() = runTest {
        val caughtUp = CompletableDeferred<UpToDateLibrary>()
        val answers = ArrayDeque(listOf(CompletableDeferred(UpToDateLibrary(library(4), emptyList())), caughtUp))
        val queue = newQueue(Runner { _, _ -> JobResult.Done(finishedScan) })
        val outcomes = outcomesOf(queue)
        queue.start(backgroundScope) { answers.removeFirst().await() }
        queue.send(first)
        advanceUntilIdle()
        assertIs<LockState.Locked>(queue.lockState.value)
        assertTrue(outcomes.isEmpty())

        caughtUp.complete(UpToDateLibrary(library(6), listOf(photo(1)), changed = setOf(PhotoId(2))))
        advanceUntilIdle()
        assertEquals(LockState.Idle, queue.lockState.value)
        assertEquals(LockOutcome.Finished(first, finishedScan, LibraryChange(4, library(6), listOf(photo(1)), changed = setOf(PhotoId(2)))), outcomes.single())
    }

    @Test
    fun `a job that stopped early still tells what it changed`() = runTest {
        for (result in listOf<suspend () -> JobResult>({ JobResult.DiskFull }, { error("a bug") })) {
            val answers = ArrayDeque(listOf(UpToDateLibrary(library(1), emptyList()), UpToDateLibrary(library(2), listOf(photo(1)))))
            val queue = newQueue(Runner { _, _ -> result() })
            val outcomes = outcomesOf(queue)
            queue.start(backgroundScope) { answers.removeFirst() }
            queue.send(first)
            advanceUntilIdle()
            assertEquals(LibraryChange(1, library(2), listOf(photo(1))), assertIs<LockOutcome.JobStopped>(outcomes.single()).library)
        }
    }

    @Test
    fun `what went away before a job is not the job's change`() = runTest {
        val answers = ArrayDeque(listOf(UpToDateLibrary(library(1), listOf(photo(1))), UpToDateLibrary(library(2), emptyList())))
        val queue = newQueue(Runner { _, _ -> JobResult.Done(finishedScan) })
        val outcomes = outcomesOf(queue)
        queue.start(backgroundScope) { answers.removeFirst() }
        queue.send(first)
        advanceUntilIdle()
        assertEquals(emptyList(), outcomes.single().library.wentAway)
    }

    @Test
    fun `a library that fails, or has stopped following, still ends the lock, and the next job runs`() = runTest {
        for (failure in listOf(IllegalStateException("a bug"), CancellationException("stopped following"))) {
            val problems = mutableListOf<String>()
            val queue = newQueue(Runner { _, _ -> JobResult.Done(finishedScan) }, problems)
            val outcomes = outcomesOf(queue)
            queue.start(backgroundScope) { throw failure }
            queue.send(first)
            advanceUntilIdle()
            queue.send(second)
            advanceUntilIdle()
            assertEquals(LockState.Idle, queue.lockState.value)
            assertEquals(listOf(LibraryChange.NONE, LibraryChange.NONE), outcomes.map { it.library })
            assertTrue(problems.isNotEmpty())
        }
    }
}
