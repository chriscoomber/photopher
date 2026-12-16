package photopher.tools.perfreport

import java.nio.file.Files
import java.nio.file.Path

/** The report as a plain text file in the run folder. */
internal object ReportFile {
    const val NAME = "report.txt"

    /** Writes [lines] as UTF-8 to `report.txt` in [runFolder]. */
    fun write(runFolder: Path, lines: List<String>): Path {
        val file = runFolder.resolve(NAME)
        Files.write(file, lines, Charsets.UTF_8)
        return file
    }
}
