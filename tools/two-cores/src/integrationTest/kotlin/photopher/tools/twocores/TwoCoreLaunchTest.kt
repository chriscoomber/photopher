package photopher.tools.twocores

import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@EnabledOnOs(OS.WINDOWS)
class TwoCoreLaunchTest {
    @TempDir
    lateinit var temp: Path

    private val javaExe = Path.of(System.getProperty("java.home"), "bin", "java.exe")

    @Test
    fun `reads this machine's cores`() {
        val cores = assertNotNull(ProcessorTopology.read())
        assertTrue(cores.size >= 2, "found ${cores.size} cores")
        assertTrue(cores.all { it.logicalMask != 0L })
        assertNotNull(ProcessAffinity.currentProcessorCount())
        assertNotNull(ProcessorName.read())
    }

    private fun launchProbe(report: Path): Int =
        TwoCoreLauncher.run(
            arrayOf(
                "--java", javaExe.toString(), "--argfile-dir", temp.resolve("args folder").toString(), "--",
                "--enable-native-access=ALL-UNNAMED", "-cp", System.getProperty("java.class.path"),
                "photopher.tools.twocores.AffinityProbe", report.toString(),
            ),
            out = {},
        )

    @Test
    fun `a program started limited sees only the chosen logical processors`() {
        val report = temp.resolve("probe report.txt")
        launchProbe(report)
        val lines = Files.readAllLines(report).associate { it.substringBefore('=') to it.substringAfter('=') }
        val expected = AffinityMask.processorCount(java.lang.Long.parseUnsignedLong(lines.getValue("mask"), 16))
        assertTrue(expected in 2..4, "the chosen mask has $expected logical processors")
        assertEquals(expected.toString(), lines["affinity"], "the process's affinity")
        assertEquals(expected.toString(), lines["processors"], "what the JVM sizes itself by")
    }

    @Test
    fun `the launcher returns the program's exit code`() {
        assertEquals(7, launchProbe(temp.resolve("exit.txt")))
    }
}
