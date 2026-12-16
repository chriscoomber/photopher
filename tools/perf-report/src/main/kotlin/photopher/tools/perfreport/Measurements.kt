package photopher.tools.perfreport

import java.util.Locale

/** Collects the report's measurement lines: `<what>: <value> <unit> | <checked against> | <words>`. */
internal class Measurements {
    private val collected = mutableListOf<String>()

    /** All lines so far. */
    val lines: List<String> get() = collected.toList()

    /** A line with no target or estimate. */
    fun plain(what: String, value: Double, unit: String, decimals: Int = 0) {
        collected += "$what: ${number(value, decimals)} $unit"
    }

    /** A line checked against a target. */
    fun againstTarget(what: String, value: Double, unit: String, target: Double, decimals: Int = 0, note: String? = null) {
        collected += join(what, number(value, decimals), unit, "target ${number(target, 0)} $unit", Words.againstTarget(target, value), note)
    }

    /** A line checked against an estimate. */
    fun againstEstimate(what: String, value: Double, unit: String, estimate: Estimate, decimals: Int = 0, note: String? = null) {
        collected += join(what, number(value, decimals), unit, "estimate ${range(estimate)} $unit", Words.againstEstimate(estimate, value), note)
    }

    /** A line checked against both a target and an estimate. */
    fun againstBoth(what: String, value: Double, unit: String, target: Double, estimate: Estimate, decimals: Int = 0, note: String? = null) {
        collected += join(
            what, number(value, decimals), unit,
            "target ${number(target, 0)} $unit; estimate ${range(estimate)} $unit",
            "${Words.againstTarget(target, value)}; ${Words.againstEstimate(estimate, value)}", note,
        )
    }

    /** A free text line (counts, routes). */
    fun text(line: String) {
        collected += line
    }

    private fun join(what: String, value: String, unit: String, checked: String, words: String, note: String?): String =
        "$what: $value $unit | $checked | $words" + (note?.let { " $it" } ?: "")

    private fun range(estimate: Estimate): String =
        if (estimate.low == 0.0) "under ${number(estimate.high, 0)}" else "${number(estimate.low, 0)} to ${number(estimate.high, 0)}"

    private fun number(value: Double, decimals: Int): String = String.format(Locale.ROOT, "%,.${decimals}f", value)
}
