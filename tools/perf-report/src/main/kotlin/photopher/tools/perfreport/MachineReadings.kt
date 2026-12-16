package photopher.tools.perfreport

import photopher.platform.files.RawAttributeReader
import photopher.platform.files.RawAttributesResult
import photopher.platform.files.WindowsFileAttributes
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/** Things the report reads from the machine. Blocking. */
internal class MachineReadings(private val attributes: RawAttributeReader) {
    /** True when the folder is left out of search indexing, false when it is indexed, null when unreadable. */
    fun notIndexed(folder: Path): Boolean? =
        (attributes.read(folder) as? RawAttributesResult.Found)?.let { (it.raw.attributeBits and WindowsFileAttributes.NOT_CONTENT_INDEXED) != 0 }

    /** Asks Defender for its exclusion list; any failure or the 20 second limit gives UNKNOWN. */
    fun antivirus(target: Path): AntivirusExclusion {
        val process = try {
            ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", "(Get-MpPreference).ExclusionPath")
                .redirectErrorStream(true).start()
        } catch (_: java.io.IOException) {
            return AntivirusExclusion.UNKNOWN
        }
        val output = StringBuilder()
        val reader = Thread { output.append(process.inputStream.bufferedReader().readText()) }.apply { isDaemon = true; start() }
        if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return AntivirusExclusion.UNKNOWN
        }
        reader.join()
        return DefenderExclusions.interpret(output.toString(), process.exitValue(), target)
    }

    private companion object {
        const val TIMEOUT_SECONDS = 20L
    }
}
