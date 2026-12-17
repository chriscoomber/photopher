package photopher.tools.perfreport

import java.nio.file.Path
import java.util.Locale

/** The report's fixed sections and how the whole report is put together. Pure. */
object ReportText {
    private const val LINE_LIMIT = 110
    private const val QUALITY_LIMIT_BYTES = 19_000.0

    /** The quality table, the quality in use, the sweep's choice and, when they differ, what to change. */
    fun qualityLines(averageBytesByQuality: Map<Int, Double>, qualityInUse: Int): List<String> {
        val table = averageBytesByQuality.toSortedMap().map { (quality, bytes) -> "Quality $quality: ${String.format(Locale.ROOT, "%,.0f", bytes)} bytes on average" }
        val best = QualityChoice.highestWithin(averageBytesByQuality, QUALITY_LIMIT_BYTES)
        val lines = table.toMutableList()
        lines += "Preview quality in use: $qualityInUse."
        lines += "Highest quality with an average of at most 19 KB: ${best ?: "none from 70 to 95"}."
        if (best != qualityInUse) {
            lines += "The sweep disagrees with the quality in use: set the preview quality constant to ${best ?: "a value below 70"} and run perfReport again."
        }
        return lines
    }

    /** What the run does not cover; always the same four notes. */
    fun leavesOutLines(): List<String> = listOf(
        "Deleting the previews of photos found missing or replaced is not timed: the app does it after each rescan's writes, outside the scan.",
        "Non-photo images got previews too, because nothing sorts them out yet.",
        "Damaged files are read again at every rescan, because nothing records them yet.",
        "\"Cold\" previews: Photopher's own caches were empty; the operating system's file cache may still hold the file.",
    )

    /** Where the files are, how big they are, and how to steady the timings. */
    fun endLines(target: Path, sizeOnDiskBytes: Long, antivirus: AntivirusExclusion, libraryNotIndexed: Boolean?): List<String> {
        val gigabytes = String.format(Locale.ROOT, "%.1f", sizeOnDiskBytes / 1e9)
        val lines = mutableListOf("The folder $target takes $gigabytes GB. It is yours to delete when you are finished; nothing deletes it automatically.")
        if (!(antivirus == AntivirusExclusion.EXCLUDED && libraryNotIndexed == true)) {
            lines += "For steadier timings, exclude $target from antivirus real-time scanning and from search indexing."
        }
        return lines
    }

    /**
     * [header] (warnings and run conditions) first, then each section that has lines, in order, each with its title
     * after a blank line, and the fixed "What this run leaves out" before the end. Lines of [LINE_LIMIT] or more
     * are wrapped at the last space before the limit, the continuation indented by 4 spaces.
     */
    fun assemble(header: List<String>, measurements: List<String>, quality: List<String>, route: List<String>, end: List<String>): List<String> {
        val all = mutableListOf<String>()
        all += header
        fun section(title: String, lines: List<String>) {
            if (lines.isEmpty()) return
            all += ""
            all += title
            all += lines
        }
        section("Measurements", measurements)
        section("Preview quality", quality)
        section("JPEG decoding route", route)
        section("What this run leaves out", leavesOutLines())
        section("End", end)
        return all.flatMap(::wrap)
    }

    private fun wrap(line: String): List<String> {
        val out = mutableListOf<String>()
        var rest = line
        var indent = ""
        while (rest.length + indent.length >= LINE_LIMIT) {
            val room = LINE_LIMIT - 1 - indent.length
            val at = rest.lastIndexOf(' ', room).takeIf { it > 0 } ?: room
            out += indent + rest.substring(0, at)
            rest = rest.substring(at).trimStart(' ')
            indent = "    "
        }
        out += indent + rest
        return out
    }
}
