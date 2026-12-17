package photopher.app

import org.junit.jupiter.api.io.TempDir
import photopher.platform.instance.InstanceStart
import photopher.platform.instance.RunningInstance
import photopher.platform.instance.SingleInstance
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LaunchGateTest {
    @TempDir
    lateinit var appData: Path

    private val reports = mutableListOf<String>()
    private val runs = mutableListOf<RunningInstance?>()

    private fun pass(at: Path?): Boolean = LaunchGate.passOrExit(at, SingleInstance({ }), reports::add) { runs += it }

    @Test
    fun `while another Photopher holds the lock, the rest of start-up never runs`() {
        val other = assertIs<InstanceStart.First>(SingleInstance({ }).acquireOrSignal(appData))
        try {
            // The rest is where every store, dispatcher and window is made: none of them is.
            assertEquals(false, pass(appData))
            assertEquals(emptyList(), runs)
            assertTrue(Files.exists(appData.resolve("wake")), "the running Photopher was not asked forward")
        } finally {
            other.instance.close()
        }
    }

    @Test
    fun `the only Photopher runs the rest holding the lock, and lets it go afterwards`() {
        var heldDuring = false
        val ran = LaunchGate.passOrExit(appData, SingleInstance({ }), reports::add) { running ->
            assertNotNull(running)
            heldDuring = SingleInstance({ }).acquireOrSignal(appData) is InstanceStart.AlreadyRunning
        }
        assertTrue(ran)
        assertTrue(heldDuring, "the lock was not held while the app ran")
        val after = assertIs<InstanceStart.First>(SingleInstance({ }).acquireOrSignal(appData))
        after.instance.close()
    }

    @Test
    fun `when the lock can't be taken the rest still runs, without the guard, and says why`() {
        val notAFolder = appData.resolve("file").also { Files.writeString(it, "x") }
        assertTrue(pass(notAFolder))
        assertNull(runs.single())
        assertEquals(1, reports.size)
    }

    @Test
    fun `with no app data folder found the rest runs without the guard, to show why it can't start`() {
        assertTrue(pass(null))
        assertNull(runs.single())
        assertEquals(emptyList(), reports)
    }
}
