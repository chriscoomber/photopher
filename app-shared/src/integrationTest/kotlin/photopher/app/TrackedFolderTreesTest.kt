package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.LibrarySnapshot
import photopher.core.library.UpToDateLibrary
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import photopher.core.work.LockState
import photopher.services.work.WorkQueue
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

/** Several tracked folders, nested ones included, and the work queue running the real scanner. */
@EnabledOnOs(OS.WINDOWS)
class TrackedFolderTreesTest {
    @TempDir
    lateinit var temp: Path

    private val outer by lazy { temp.resolve("outer") }

    private fun rig(vararg allowed: Path) = ScanRig(temp.resolve("appdata"), allowed.toList())

    @Test
    fun `a tracked folder inside another is found once, however many tracked folders reach it`() {
        writePicture(outer.resolve("a.jpg"))
        writePicture(outer.resolve("inner").resolve("b.jpg"))
        rig(outer).use { rig ->
            val outerId = rig.track(outer, "Outer")
            val innerId = rig.track(outer.resolve("inner"), "Inner", reachedByOuter = true)
            rig.firstScan(listOf(outerId, innerId))
            assertEquals(2, rig.photoCount())
            // A second scan in the other order changes nothing.
            rig.firstScan(listOf(innerId, outerId))
            assertEquals(2, rig.photoCount())
        }
    }

    @Test
    fun `a tracked folder inside a hidden folder of another is found by its own walk only`() {
        writePicture(outer.resolve("a.jpg"))
        val hidden = outer.resolve("hidden-away")
        writePicture(hidden.resolve("b.jpg"))
        Files.setAttribute(hidden, "dos:hidden", true)
        rig(outer).use { rig ->
            val outerId = rig.track(outer, "Outer")
            val innerId = rig.track(hidden, "Inner", reachedByOuter = false)
            rig.firstScan(outerId)
            assertEquals(1, rig.photoCount(), "the outer walk went into the hidden folder")
            rig.firstScan(innerId)
            assertEquals(2, rig.photoCount())
            assertEquals(emptyList(), rig.skippedItems())
        }
    }

    @Test
    fun `the next tracked folder is scanned after one that has gone`() {
        val gone = temp.resolve("gone").also { Files.createDirectories(it) }
        val here = temp.resolve("here").also { writePicture(it.resolve("a.jpg")) }
        rig(gone, here).use { rig ->
            val goneId = rig.track(gone, "Gone")
            val hereId = rig.track(here, "Here")
            gone.toFile().deleteRecursively()
            val finished = rig.firstScan(listOf(goneId, hereId)).result
            assertEquals(listOf(goneId), finished.unreachable)
            assertEquals(1, finished.newPhotos)
        }
    }

    @Test
    fun `a first scan job through the work queue and the real scanner ends with the lock off and a finished outcome`() {
        writePicture(outer.resolve("a.jpg"))
        writePicture(outer.resolve("sub").resolve("b.jpg"))
        rig(outer).use { rig ->
            val id = rig.track(outer, "Outer")
            val queue = WorkQueue(listOf(rig.assembly.scanner), photopher.core.ports.SystemClock)
            val scope = CoroutineScope(Job())
            try {
                runBlocking {
                    queue.start(scope) { UpToDateLibrary(LibrarySnapshot.EMPTY, emptyList()) }
                    val outcome = scope.let {
                        val waiting = kotlinx.coroutines.CompletableDeferred<LockOutcome>()
                        val collector = it.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { waiting.complete(queue.outcomes.first()) }
                        queue.send(LockJob.FirstScan(listOf(id)))
                        assertIs<LockState.Locked>(queue.lockState.value, "the lock must be on as soon as the job is sent")
                        val got = withTimeout(60.seconds) { waiting.await() }
                        collector.cancel()
                        got
                    }
                    val finished = assertIs<LockOutcome.Finished>(outcome)
                    assertEquals(2, finished.result.newPhotos)
                    assertEquals(LockState.Idle, queue.lockState.value, "the lock ends before the outcome is emitted")
                }
            } finally {
                scope.cancel()
            }
        }
    }
}
