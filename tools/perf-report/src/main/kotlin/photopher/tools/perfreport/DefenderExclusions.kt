package photopher.tools.perfreport

import photopher.core.place.UpperCaseUtf16PathKeys
import java.nio.file.Path

/** Whether antivirus real-time scanning leaves the target alone. */
enum class AntivirusExclusion { EXCLUDED, NOT_EXCLUDED, UNKNOWN }

/** Reads Microsoft Defender's exclusion list as printed by `(Get-MpPreference).ExclusionPath`. Pure. */
object DefenderExclusions {
    /**
     * No output, a failed command (non-zero [exitCode] or none, as after a timeout) or Defender's `N/A`
     * placeholder (shown to accounts without administrator rights) is [AntivirusExclusion.UNKNOWN]. Otherwise each
     * non-blank line is a path, and the target is excluded when one of them is the target or a folder above it.
     */
    fun interpret(output: String?, exitCode: Int?, target: Path): AntivirusExclusion {
        if (output == null || exitCode != 0 || output.contains("N/A")) return AntivirusExclusion.UNKNOWN
        val targetKey = key(target.toAbsolutePath().normalize().toString())
        val excluded = output.lines().map { it.trim() }.filter { it.isNotEmpty() }.any { line ->
            val folder = key(line)
            targetKey == folder || targetKey.startsWith("$folder\\")
        }
        return if (excluded) AntivirusExclusion.EXCLUDED else AntivirusExclusion.NOT_EXCLUDED
    }

    private fun key(path: String): String = UpperCaseUtf16PathKeys.keyOf(path.replace('/', '\\')).value.trimEnd('\\')
}
