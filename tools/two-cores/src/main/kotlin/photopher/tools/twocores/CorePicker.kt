package photopher.tools.twocores

/** One physical core from GetLogicalProcessorInformationEx. [logicalMask] has one bit per logical processor of the core. */
data class PhysicalCore(val efficiencyClass: Int, val group: Int, val logicalMask: Long, val smt: Boolean)

/** Which cores the limited run uses. */
sealed interface CoreChoice {
    /** Two cores, and the affinity mask joining their logical processors. */
    data class Chosen(val cores: List<PhysicalCore>, val mask: Long) : CoreChoice

    /** Fewer than two usable cores were found. */
    data class TooFewCores(val found: Int) : CoreChoice
}

/** The rule for picking the two cores. Pure. */
object CorePicker {
    /**
     * Only processor group 0 is used. The cores of the highest efficiency class (performance cores on a
     * hybrid processor, any cores on an ordinary one) are preferred; when that class has at least three
     * cores the first (lowest-numbered) is skipped, because Windows services more interrupts there. The two
     * lowest-numbered cores of what is left are chosen; with fewer than two in the top class, the two
     * fastest cores overall, ties by lowest mask.
     */
    fun pick(cores: List<PhysicalCore>): CoreChoice {
        val usable = cores.filter { it.group == 0 }
        if (usable.size < 2) return CoreChoice.TooFewCores(usable.size)
        val topClass = usable.maxOf { it.efficiencyClass }
        var top = usable.filter { it.efficiencyClass == topClass }.sortedBy { it.logicalMask.toULong() }
        if (top.size >= 3) top = top.drop(1)
        val chosen = if (top.size >= 2) top.take(2)
        else usable.sortedWith(compareByDescending<PhysicalCore> { it.efficiencyClass }.thenBy { it.logicalMask.toULong() }).take(2)
        return CoreChoice.Chosen(chosen, chosen.fold(0L) { mask, core -> mask or core.logicalMask })
    }
}
