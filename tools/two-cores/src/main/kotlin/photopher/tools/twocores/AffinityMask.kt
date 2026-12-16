package photopher.tools.twocores

/** Affinity masks as Windows' `start /affinity` writes them. */
object AffinityMask {
    /** Upper-case hex without prefix. Unsigned, so bit 63 gives 8000000000000000, never a minus sign. */
    fun hex(mask: Long): String = mask.toULong().toString(16).uppercase()

    /** How many logical processors the mask names. */
    fun processorCount(mask: Long): Int = java.lang.Long.bitCount(mask)
}
