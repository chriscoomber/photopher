package photopher.tools.perfreport

import java.util.Locale

/** Median decode times (ms) of the scaled-decoding step; scaled ones null when not offered. */
data class DecodeTimes(val full12Mp: Double, val full48Mp: Double, val scaled12Mp: Double?, val scaled48Mp: Double?)

/** The report's "JPEG decoding route" section. Pure. */
object JpegRouteSection {
    /**
     * `first scan ms per file x t48 / t12`, with the times of the route in use. It deliberately treats the whole
     * per-file cost as growing with the decode time, so it errs on the slow side.
     */
    fun projectedMsAt48Mp(firstScanWallMsPerFile: Double, times: DecodeTimes, scaledInUse: Boolean): Double {
        val t12 = if (scaledInUse) times.scaled12Mp ?: times.full12Mp else times.full12Mp
        val t48 = if (scaledInUse) times.scaled48Mp ?: times.full48Mp else times.full48Mp
        return firstScanWallMsPerFile * t48 / t12
    }

    /** The section's lines; [firstScanWallMsPerFile] null (pre-checks) leaves out the projection and the owner's sentence. */
    fun lines(times: DecodeTimes, offered: Boolean, scaledInUse: Boolean, firstScanWallMsPerFile: Double?, targetMs: Double): List<String> {
        fun ms(value: Double) = String.format(Locale.ROOT, "%.1f", value)
        fun yesNo(value: Boolean) = if (value) "yes" else "no"
        val lines = mutableListOf(
            "Scaled JPEG decoding offered by Skiko: ${yesNo(offered)}.",
            "12 MP to a preview: full ${ms(times.full12Mp)} ms" + (times.scaled12Mp?.let { ", scaled ${ms(it)} ms" } ?: ""),
            "48 MP to a preview: full ${ms(times.full48Mp)} ms" + (times.scaled48Mp?.let { ", scaled ${ms(it)} ms" } ?: ""),
            "Scaled decoding in use: ${yesNo(scaledInUse)}.",
        )
        var words: String? = null
        if (firstScanWallMsPerFile != null) {
            val projected = projectedMsAt48Mp(firstScanWallMsPerFile, times, scaledInUse)
            words = Words.againstTarget(targetMs, projected)
            lines += "First scan if every photo were 48 MP: ${String.format(Locale.ROOT, "%.0f", projected)} ms per file | target ${String.format(Locale.ROOT, "%.0f", targetMs)} ms | $words"
        }
        val slower = (times.scaled12Mp?.let { it >= times.full12Mp } ?: false) || (times.scaled48Mp?.let { it >= times.full48Mp } ?: false)
        if (scaledInUse && slower) lines += "Scaled decoding is in use but measured slower here: the setting should be checked."
        if (words == "misses target" || words == "within target, little margin") {
            lines += "Whether another JPEG decoding route is wanted is the owner's decision at this gate."
        }
        return lines
    }
}
