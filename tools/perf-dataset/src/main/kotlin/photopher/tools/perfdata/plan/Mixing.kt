package photopher.tools.perfdata.plan

import kotlin.random.Random

/** The decisions a file's plan makes; each has its own random stream so changing one does not move another. */
internal enum class Aspect(val code: Long) {
    KIND(1), UNDATED(2), PLACEMENT(3), CAMERA(4), DATE(5), GPS(6), ORIENTATION(7), NAME(8), PICTURE(9),
    SUB_KIND(10), EVENT_DATE(11), EVENT_WORD(12), YEAR(13), MODIFIED(14), MUTATION(15), PICTURE_ROUND(16), EVENT_OFFSET(17),
}

/** The fixed 64-bit mixing the plan draws from. Pure. */
internal object Mixing {
    /** The SplitMix64 finaliser. */
    private fun finalise(value: Long): Long {
        var z = value
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    /** One 64-bit value from the four inputs; any change to any input changes it completely. */
    fun mix(generatorVersion: Int, seed: Long, id: Long, aspect: Long): Long {
        var h = finalise(generatorVersion.toLong() + GOLDEN)
        for (value in longArrayOf(seed, id, aspect)) h = finalise(h xor (value + GOLDEN))
        return h
    }

    /** A random stream for one decision about one thing. */
    fun random(generatorVersion: Int, seed: Long, id: Long, aspect: Aspect): Random = Random(mix(generatorVersion, seed, id, aspect.code))

    private const val GOLDEN = -0x61c8864680b583ebL
}
