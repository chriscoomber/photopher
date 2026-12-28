package photopher.services.work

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
import photopher.core.ports.LockProgress
import photopher.core.scan.ScanResult
import photopher.core.work.JobResult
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
        queue.start(backgroundScope)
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
        queue.start(backgroundScope)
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
        queue.start(backgroundScope)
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
        queue.start(backgroundScope)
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
        queue.start(backgroundScope)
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
        queue.start(backgroundScope)
        advanceUntilIdle()
        assertEquals(listOf<LockState>(LockState.Idle), lockWhenEmitted)
    }

    @Test
    fun `a finished job emits its result`() = runTest {
        val queue = newQueue(Runner { _, _ -> JobResult.Done(finishedScan) })
        val outcomes = outcomesOf(queue)
        queue.send(first)
        queue.start(backgroundScope)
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
        queue.start(backgroundScope)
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
        queue.start(backgroundScope)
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
        queue.start(backgroundScope)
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
        queue.start(backgroundScope)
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
        val loop = queue.start(backgroundScope)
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
        queue.start(backgroundScope)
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
        queue.start(backgroundScope)
        advanceUntilIdle()
        assertEquals(listOf<LockJob>(second, first, third), order)
    }
}
