package photopher.tools.perfreport

import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

class DefenderExclusionsTest {
    private val target = Paths.get("D:\\perf\\library-run")

    @Test
    fun `an exclusion of the target or a folder above it means excluded`() {
        assertEquals(AntivirusExclusion.EXCLUDED, DefenderExclusions.interpret("C:\\Windows\r\nd:\\PERF\\library-run\r\n", 0, target))
        assertEquals(AntivirusExclusion.EXCLUDED, DefenderExclusions.interpret("D:\\perf\\\r\n", 0, target))
        assertEquals(AntivirusExclusion.EXCLUDED, DefenderExclusions.interpret("D:\\\n", 0, target))
    }

    @Test
    fun `other exclusions mean not excluded`() {
        assertEquals(AntivirusExclusion.NOT_EXCLUDED, DefenderExclusions.interpret("C:\\Tools\r\nD:\\perfx\r\nD:\\perf\\library-run\\deeper\r\n", 0, target))
        assertEquals(AntivirusExclusion.NOT_EXCLUDED, DefenderExclusions.interpret("\r\n", 0, target))
    }

    @Test
    fun `the administrator placeholder means unknown`() {
        assertEquals(AntivirusExclusion.UNKNOWN, DefenderExclusions.interpret("N/A: Must be an administrator to view exclusions\r\n", 0, target))
    }

    @Test
    fun `no output or a failed command means unknown`() {
        assertEquals(AntivirusExclusion.UNKNOWN, DefenderExclusions.interpret(null, 0, target))
        assertEquals(AntivirusExclusion.UNKNOWN, DefenderExclusions.interpret("D:\\perf", 1, target))
        assertEquals(AntivirusExclusion.UNKNOWN, DefenderExclusions.interpret("D:\\perf", null, target))
    }
}
