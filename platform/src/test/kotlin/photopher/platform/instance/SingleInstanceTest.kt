package photopher.platform.instance

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SingleInstanceTest {
    @TempDir
    lateinit var appData: Path

    private val opened = mutableListOf<InstanceStart.First>()

    @AfterTest
    fun release() = opened.forEach { it.instance.close() }

    /** Records each handover, with the wake file's time as it was at that moment. */
    private inner class RecordingHandover : ForegroundHandover {
        val wakeTimesSeen = mutableListOf<FileTime?>()
        override fun allowAnyProcessToComeForward() {
            wakeTimesSeen += wakeTime()
        }
    }

    private fun wakeTime(): FileTime? = appData.resolve("wake").takeIf { Files.exists(it) }?.let { Files.getLastModifiedTime(it) }

    private fun instance(handover: ForegroundHandover = RecordingHandover(), now: () -> Instant = Instant::now) =
        SingleInstance(handover, now)

    private fun first(single: SingleInstance = instance()): InstanceStart.First =
        assertIs<InstanceStart.First>(single.acquireOrSignal(appData)).also { opened += it }

    @Test
    fun `the first launch takes the lock`() {
        first()
        assertTrue(Files.exists(appData.resolve("instance.lock")))
    }

    @Test
    fun `a launch while the lock is held is told Photopher is already running`() {
        first()
        assertIs<InstanceStart.AlreadyRunning>(instance().acquireOrSignal(appData))
    }

    @Test
    fun `the lock can be taken again once the running Photopher has closed`() {
        val running = first()
        running.instance.close()
        opened.clear()
        first()
    }

    @Test
    fun `a second launch hands over the right to come forward before it touches the wake file`() {
        first()
        val handover = RecordingHandover()
        instance(handover).acquireOrSignal(appData)
        assertEquals(listOf<FileTime?>(null), handover.wakeTimesSeen)
        assertTrue(wakeTime() != null)
    }

    @Test
    fun `the first launch hands nothing over and touches nothing`() {
        val handover = RecordingHandover()
        first(instance(handover))
        assertEquals(emptyList(), handover.wakeTimesSeen)
        assertEquals(null, wakeTime())
    }

    @Test
    fun `a second launch always makes the wake time later, even when the clock has gone back`() {
        first()
        val later = Instant.parse("2030-01-01T00:00:00Z")
        instance(now = { later }).acquireOrSignal(appData)
        val firstTouch = wakeTime()!!
        instance(now = { Instant.parse("2020-01-01T00:00:00Z") }).acquireOrSignal(appData)
        assertTrue(wakeTime()!! > firstTouch)
    }

    @Test
    fun `the lock is unavailable when its file can't be made`() {
        val notAFolder = appData.resolve("file")
        Files.writeString(notAFolder, "x")
        val start = instance().acquireOrSignal(notAFolder)
        assertIs<InstanceStart.Unavailable>(start)
    }

    // ---- activation requests ----

    private fun TestScope.collecting(running: InstanceStart.First): MutableList<Unit> {
        val seen = mutableListOf<Unit>()
        backgroundScope.launch { running.instance.activationRequests(StandardTestDispatcher(testScheduler)).collect { seen += it } }
        runCurrent()
        return seen
    }

    @Test
    fun `a second launch is seen within a second`() = runTest {
        val running = first()
        val seen = collecting(running)
        instance().acquireOrSignal(appData)
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(1, seen.size)
    }

    @Test
    fun `each second launch is one request, and nothing more comes while nothing happens`() = runTest {
        val running = first()
        val seen = collecting(running)
        instance().acquireOrSignal(appData)
        advanceTimeBy(1_001)
        runCurrent()
        instance().acquireOrSignal(appData)
        advanceTimeBy(1_000)
        runCurrent()
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(2, seen.size)
    }

    @Test
    fun `a wake time left from before the lock was taken is not a request`() = runTest {
        Files.writeString(appData.resolve("wake"), "")
        Files.setLastModifiedTime(appData.resolve("wake"), FileTime.from(Instant.parse("2020-01-01T00:00:00Z")))
        val running = first()
        val seen = collecting(running)
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(0, seen.size)
    }
}
