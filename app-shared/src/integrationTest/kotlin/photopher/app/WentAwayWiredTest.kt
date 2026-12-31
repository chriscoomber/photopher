package photopher.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.ports.JobRunner
import photopher.core.ports.LockProgress
import photopher.core.ports.SystemClock
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import photopher.core.work.LockState
import photopher.services.library.Library
import photopher.services.work.WorkQueue
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** What an outcome says went away, with the real catalog, scanner, library and work queue. */
@EnabledOnOs(OS.WINDOWS)
class WentAwayWiredTest {
    @TempDir
    lateinit var temp: Path

    /** The real scanner. [work] runs in its place around it, to stop time at its end or to fail. */
    private class Around(private val scanner: JobRunner, val work: suspend (suspend () -> JobResult) -> JobResult) : JobRunner {
        override val kinds = scanner.kinds
        override suspend fun run(job: LockJob, progress: LockProgress): JobResult = work { scanner.run(job, progress) }
    }

    private class Running(val rig: ScanRig, val library: Library, val queue: WorkQueue, val scope: CoroutineScope) {
        fun idOf(name: String): PhotoId = library.snapshot.value.photos.values.single { it.fileName == name }.id

        /** Sends the check, does [meanwhile], and gives the check's outcome. */
        fun check(meanwhile: suspend () -> Unit = {}): LockOutcome = runBlocking {
            val outcome = async(start = CoroutineStart.UNDISPATCHED) { queue.outcomes.first() }
            queue.send(LockJob.StartupCheck)
            meanwhile()
            withTimeout(60.seconds) { outcome.await() }
        }
    }

    private val pictures: Path get() = temp.resolve("library")

    /** Runs [body] over a library that has been looked through once, with everything started as the app starts it. */
    private fun running(work: suspend (suspend () -> JobResult) -> JobResult = { it() }, body: Running.() -> Unit) {
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            val queue = WorkQueue(listOf(Around(rig.assembly.scanner, work)), SystemClock)
            val library = Library(rig.catalog, rig.catalog.changes, rig.catalog, queue.lockState, rig.dispatchers.library)
            val scope = CoroutineScope(Job())
            try {
                runBlocking { library.start(scope) }
                queue.start(scope, library)
                Running(rig, library, queue, scope).body()
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun `a check that ends before the library has its last changes still tells all of them`() {
        writePicture(pictures.resolve("Kept.jpg"))
        writePicture(pictures.resolve("Deleted.jpg"))
        writePicture(pictures.resolve("Replaced.jpg"))
        val scanEnded = CompletableDeferred<LibrarySnapshot>()
        val release = CountDownLatch(1)
        lateinit var app: Running
        val work: suspend (suspend () -> JobResult) -> JobResult = { scan ->
            // The library is kept busy from the start of the scan until well after its end.
            val held = CompletableDeferred<Unit>()
            app.scope.launch(app.rig.dispatchers.library) {
                held.complete(Unit)
                release.await()
            }
            held.await()
            scan().also { scanEnded.complete(app.library.snapshot.value) }
        }
        running(work) {
            app = this
            val gone = setOf(idOf("Deleted.jpg"), idOf("Replaced.jpg"))
            Files.delete(pictures.resolve("Deleted.jpg"))
            // Another size and no date or camera: a different photo in its place.
            writePicture(pictures.resolve("Replaced.jpg"), width = 200, height = 100)
            val outcome = check(
                meanwhile = {
                    val seenAtTheEnd = withTimeout(60.seconds) { scanEnded.await() }
                    assertTrue(seenAtTheEnd.photos.keys.containsAll(gone), "the library must not have the changes yet, or this shows nothing")
                    assertIs<LockState.Locked>(queue.lockState.value)
                    release.countDown()
                },
            )
            assertEquals(setOf("Deleted.jpg", "Replaced.jpg"), outcome.library.wentAway.map { it.fileName }.toSet())
            assertEquals(gone, outcome.library.wentAway.map { it.id }.toSet())
            assertEquals(setOf("Kept.jpg", "Replaced.jpg"), outcome.library.after.photos.values.map { it.fileName }.toSet())
            assertTrue(outcome.library.after.version > outcome.library.versionBefore)
            assertEquals(LockState.Idle, queue.lockState.value)
        }
    }

    @Test
    fun `a check that finds nothing changed, or a photo turned by another program, tells that nothing went away`() {
        val taken = "2024:01:02 10:15:30"
        writeDatedPicture(pictures.resolve("Turned.jpg"), taken, 320, 240)
        running {
            assertEquals(emptyList(), check().library.wentAway)
            val before = idOf("Turned.jpg")
            writeDatedPicture(pictures.resolve("Turned.jpg"), taken, 240, 320)
            val change = check().library
            assertEquals(emptyList(), change.wentAway)
            assertEquals(setOf(before), change.after.photos.keys)
        }
    }

    @Test
    fun `a check that fails after its changes still tells what went away, and the next one does not say it again`() {
        writePicture(pictures.resolve("Kept.jpg"))
        writePicture(pictures.resolve("Deleted.jpg"))
        var fail = true
        running(work = { scan -> scan().also { if (fail) error("a bug after the last write") } }) {
            Files.delete(pictures.resolve("Deleted.jpg"))
            assertEquals(listOf("Deleted.jpg"), assertIs<LockOutcome.JobStopped>(check()).library.wentAway.map { it.fileName })
            fail = false
            assertEquals(emptyList(), assertIs<LockOutcome.Finished>(check()).library.wentAway)
        }
    }
}
