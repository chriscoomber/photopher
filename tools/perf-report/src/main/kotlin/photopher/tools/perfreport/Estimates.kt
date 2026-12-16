package photopher.tools.perfreport

import java.util.Locale

/** Which edition a run measures. */
enum class Edition(val folderName: String) { STANDARD("standard"), AI("ai") }

/** An estimate made at design time, as a range. */
data class Estimate(val low: Double, val high: Double) {
    companion object {
        /** "About x": a quarter either side. */
        fun about(x: Double): Estimate = Estimate(0.75 * x, 1.25 * x)

        /** "Under x": from nothing up to x. */
        fun under(x: Double): Estimate = Estimate(0.0, x)

        /** From [low] to [high]. */
        fun range(low: Double, high: Double): Estimate = Estimate(low, high)
    }
}

/** The report's words for a measurement against its target or its estimate. Pure. */
object Words {
    /**
     * `margin = target / measured`: 1.5 or more is "within target", 1.0 or more is "within target, little margin",
     * less is "misses target". A [measured] of zero or less counts as within target.
     */
    fun againstTarget(target: Double, measured: Double): String {
        if (measured <= 0.0) return "within target"
        val margin = target / measured
        return when {
            margin >= 1.5 -> "within target"
            margin >= 1.0 -> "within target, little margin"
            else -> "misses target"
        }
    }

    /** At or under the top of the estimate is "as estimated"; above it says how many times slower, to one decimal. */
    fun againstEstimate(estimate: Estimate, measured: Double): String =
        if (measured <= estimate.high) "as estimated"
        else "slower than estimated (${String.format(Locale.ROOT, "%.1f", measured / estimate.high)} times)"
}

/** Scaling a measured total on the generated library to the 50,000 photos the targets are about. */
object Scaling {
    private const val TARGET_FILES = 50_000

    /** A total measured over [count] files, scaled linearly to 50,000. */
    fun toFiftyThousand(measuredTotal: Double, count: Int): Double = measuredTotal * TARGET_FILES / count

    /** Says the figure is worked out, not measured, and from how many files. */
    fun workedOutNote(count: Int): String = "(worked out from ${String.format(Locale.ROOT, "%,d", count)} files, not measured)"
}

/** Choosing the preview quality from the sweep. */
object QualityChoice {
    /** The highest quality whose average is at most [limitBytes]; null when none is. */
    fun highestWithin(averageBytesByQuality: Map<Int, Double>, limitBytes: Double): Int? =
        averageBytesByQuality.filterValues { it <= limitBytes }.keys.maxOrNull()
}
