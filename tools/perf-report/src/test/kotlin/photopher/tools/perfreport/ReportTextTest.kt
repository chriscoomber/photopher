package photopher.tools.perfreport

import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReportTextTest {
    private val target = Paths.get("D:\\perf")
    private val sweep = mapOf(70 to 12_000.0, 75 to 15_000.0, 80 to 18_000.0, 85 to 22_000.0)

    private fun assembled() = ReportText.assemble(listOf("", "Run conditions", "Edition: standard"), listOf("Walk: 1 s"), ReportText.qualityLines(sweep, 80), listOf("route"), listOf("end"))

    @Test
    fun `sections come in order - header, measurements, preview quality, decoding route, what is left out, end`() {
        val titles = listOf("Run conditions", "Measurements", "Preview quality", "JPEG decoding route", "What this run leaves out", "End")
        val at = titles.map { assembled().indexOf(it) }
        assertTrue(at.all { it >= 0 }, at.toString())
        assertEquals(at.sorted(), at)
    }

    @Test
    fun `each section starts with its title after a blank line`() {
        val lines = assembled()
        for (title in listOf("Measurements", "Preview quality", "JPEG decoding route", "What this run leaves out", "End")) {
            assertEquals("", lines[lines.indexOf(title) - 1], title)
        }
    }

    @Test
    fun `the left-out section always lists its three notes`() {
        assertEquals(3, ReportText.leavesOutLines().size)
        val lines = ReportText.assemble(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        // The longest note is wrapped, so each is found by its start.
        assertTrue(ReportText.leavesOutLines().all { note -> lines.any { it.startsWith(note.take(60)) } })
    }

    @Test
    fun `the quality section asks for a new constant only when the sweep disagrees with the quality in use`() {
        assertFalse(ReportText.qualityLines(sweep, 80).any { it.startsWith("The sweep disagrees") })
        assertTrue("The sweep disagrees with the quality in use: set the preview quality constant to 80 and run perfReport again." in ReportText.qualityLines(sweep, 85))
        assertTrue("Highest quality with an average of at most 19 KB: 80." in ReportText.qualityLines(sweep, 80))
        assertEquals("Quality 70: 12,000 bytes on average", ReportText.qualityLines(sweep, 80).first())
    }

    @Test
    fun `the quality section says when no quality from 70 to 95 is within 19 KB`() {
        val lines = ReportText.qualityLines(mapOf(70 to 25_000.0, 95 to 60_000.0), 80)
        assertTrue("Highest quality with an average of at most 19 KB: none from 70 to 95." in lines)
        assertTrue(lines.any { it.contains("set the preview quality constant to a value below 70") })
    }

    @Test
    fun `the end section gives the folder's size in GB and says nothing deletes it`() {
        val line = ReportText.endLines(target, 12_340_000_000, AntivirusExclusion.EXCLUDED, true).single()
        assertEquals("The folder D:\\perf takes 12.3 GB. It is yours to delete when you are finished; nothing deletes it automatically.", line)
    }

    @Test
    fun `the end section suggests exclusions unless antivirus and indexing are both already off`() {
        val suggestion = "For steadier timings, exclude D:\\perf from antivirus real-time scanning and from search indexing."
        assertFalse(suggestion in ReportText.endLines(target, 1, AntivirusExclusion.EXCLUDED, true))
        assertTrue(suggestion in ReportText.endLines(target, 1, AntivirusExclusion.EXCLUDED, false))
        assertTrue(suggestion in ReportText.endLines(target, 1, AntivirusExclusion.NOT_EXCLUDED, true))
        assertTrue(suggestion in ReportText.endLines(target, 1, AntivirusExclusion.UNKNOWN, null))
    }

    @Test
    fun `no assembled line reaches 110 characters`() {
        val long = "word ".repeat(80).trim()
        val lines = ReportText.assemble(listOf(long), listOf("x".repeat(300)), listOf(long), emptyList(), ReportText.endLines(Paths.get("D:\\" + "folder\\".repeat(20)), 5, AntivirusExclusion.UNKNOWN, null))
        assertTrue(lines.all { it.length < 110 }, lines.maxOf { it.length }.toString())
    }

    @Test
    fun `a long line is wrapped at a space with an indented continuation`() {
        val line = "alpha ".repeat(30).trim()
        val lines = ReportText.assemble(listOf(line), emptyList(), emptyList(), emptyList(), emptyList())
        assertTrue(lines[0].endsWith("alpha") && lines[0].length < 110)
        assertTrue(lines[1].startsWith("    alpha"))
        assertEquals(line.replace(" ", ""), (lines[0] + lines[1] + lines.drop(2).takeWhile { it.startsWith("    ") }.joinToString("")).replace(" ", ""))
    }
}
