package photopher.platform.instance

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The instance lock between real processes, as two launches of Photopher would meet it. */
class SingleInstanceProcessTest {
    @TempDir
    lateinit var appData: Path

    private fun probe(mode: String): Process {
        val java = ProcessHandle.current().info().command().orElse("java")
        return ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), InstanceProbe::class.java.name, appData.toString(), mode)
            .redirectErrorStream(true)
            .start()
    }

    /** The first line the process prints. */
    private fun firstLine(process: Process): String = process.inputStream.bufferedReader().readLine() ?: "(nothing)"

    private fun run(mode: String): String {
        val process = probe(mode)
        val line = firstLine(process)
        assertTrue(process.waitFor(60, TimeUnit.SECONDS), "the probe did not exit")
        return line
    }

    @Test
    fun `another process launched while Photopher runs is told it is already running and touches wake`() {
        val running = assertIs<InstanceStart.First>(SingleInstance({ }).acquireOrSignal(appData))
        try {
            assertEquals("AlreadyRunning", run("try"))
            assertTrue(Files.exists(appData.resolve("wake")))
        } finally {
            running.instance.close()
        }
    }

    @Test
    fun `once Photopher has closed, the next process takes the lock`() {
        val running = assertIs<InstanceStart.First>(SingleInstance({ }).acquireOrSignal(appData))
        running.instance.close()
        assertEquals("First", run("try"))
    }

    @Test
    fun `when the process holding the lock dies the lock is free again`() {
        val holder = probe("hold")
        try {
            assertEquals("First", firstLine(holder))
            assertIs<InstanceStart.AlreadyRunning>(SingleInstance({ }).acquireOrSignal(appData))
        } finally {
            holder.destroyForcibly().waitFor(60, TimeUnit.SECONDS)
        }
        val again = SingleInstance({ }).acquireOrSignal(appData)
        assertIs<InstanceStart.First>(again).instance.close()
    }
}
