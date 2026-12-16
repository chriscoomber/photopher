package photopher.tools.perfreport

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RunConditionsTextTest {
    private val limited = RunConditions(
        edition = Edition.STANDARD, logicalProcessorsSeen = 4, affinityProcessors = 4, launcherMask = "3C", cpuWorkers = 3, ioWorkers = 8,
        heapLimitBytes = 1024L * 1024 * 1024, javaVersion = "25.0.2", processorName = "Test CPU", seed = 1, count = 10_000, generatorVersion = 1,
        scaledJpegOffered = true, scaledJpegUsed = false, libraryNotIndexed = true, antivirus = AntivirusExclusion.EXCLUDED,
    )

    private fun lines(conditions: RunConditions) = RunConditionsText.lines(conditions)

    @Test
    fun `the header names the edition, processors, workers, heap, Java, processor, library and scanning conditions`() {
        val text = lines(limited).joinToString("\n")
        for (expected in listOf(
            "Run conditions", "Edition: standard", "Logical processors seen: 4", "affinity: 4", "Launcher mask: 3C", "CPU workers: 3", "IO workers: 8",
            "Heap limit: 1024 MB", "Java version: 25.0.2", "Processor: Test CPU", "Library seed: 1", "File count: 10000", "Generator version: 1",
            "Scaled JPEG decoding: offered, not used", "Library folder indexed: no", "Antivirus real-time scanning of the target: excluded",
        )) assertTrue(expected in text, expected)
        assertTrue("Scaled JPEG decoding: offered and used" in lines(limited.copy(scaledJpegUsed = true)).joinToString("\n"))
        assertTrue("Scaled JPEG decoding: not offered" in lines(limited.copy(scaledJpegOffered = false)).joinToString("\n"))
        assertTrue("Processor: unknown" in lines(limited.copy(processorName = null)).joinToString("\n"))
        assertTrue("Library folder indexed: unknown" in lines(limited.copy(libraryNotIndexed = null)).joinToString("\n"))
    }

    @Test
    fun `a run started without the launcher is flagged as not limited`() {
        val conditions = limited.copy(launcherMask = null)
        assertFalse(RunConditionsText.limitedToTwoCores(conditions))
        assertTrue(lines(conditions).first().startsWith("NOT LIMITED TO 2 CORES"))
    }

    @Test
    fun `a run whose affinity has more than four processors is flagged as not limited`() {
        assertFalse(RunConditionsText.limitedToTwoCores(limited.copy(affinityProcessors = 8)))
        assertFalse(RunConditionsText.limitedToTwoCores(limited.copy(affinityProcessors = null)))
    }

    @Test
    fun `a run that sees more than four processors is flagged as not limited`() {
        assertFalse(RunConditionsText.limitedToTwoCores(limited.copy(logicalProcessorsSeen = 16)))
    }

    @Test
    fun `a limited run has no warning`() {
        assertTrue(RunConditionsText.limitedToTwoCores(limited))
        assertEquals("", lines(limited).first())
        assertEquals("Run conditions", lines(limited)[1])
    }

    @Test
    fun `a limited run on two logical processors says there is no hyper-threading`() {
        val first = lines(limited.copy(affinityProcessors = 2, logicalProcessorsSeen = 2)).first()
        assertEquals("The chosen cores have no hyper-threading: 2 logical processors instead of the reference computer's 4.", first)
    }

    @Test
    fun `an unreadable antivirus setting says administrator rights are needed`() {
        assertTrue("unknown (reading the exclusion list needs administrator rights)" in lines(limited.copy(antivirus = AntivirusExclusion.UNKNOWN)).joinToString("\n"))
    }

    @Test
    fun `pre-checks are announced as not limited on purpose`() {
        assertTrue(lines(limited.copy(launcherMask = null, preChecks = true)).first().startsWith("Pre-checks, not limited"))
    }
}
