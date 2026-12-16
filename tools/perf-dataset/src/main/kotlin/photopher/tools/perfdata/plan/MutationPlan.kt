package photopher.tools.perfdata.plan

import java.time.LocalDateTime
import kotlin.math.max
import kotlin.math.roundToInt

/** What one mutation round does, as sorted file indices. */
data class MutationRound(
    val round: Int,
    val sharePercent: Double,
    val changed: List<Int>,
    val replaced: List<Int>,
    val deleted: List<Int>,
    val restored: List<Int>,
)

/** Decides which files each mutation round touches and what they become. Pure and seeded. */
object MutationPlan {
    private const val DAY_MILLIS = 86_400_000L

    /**
     * Round [round] given the [earlier] rounds (replayed from the marker). `n = max(4, count x share / 100)`
     * files are touched, a quarter deleted, a quarter replaced, up to a quarter put back from earlier
     * deletions (oldest first), and the rest changed. Only photos not touched earlier are chosen.
     */
    fun round(plan: LibraryPlan, count: Int, round: Int, sharePercent: Double, earlier: List<MutationRound>): MutationRound {
        val n = max(4, (count * sharePercent / 100).roundToInt())
        val q = n / 4
        val touched = earlier.flatMapTo(HashSet()) { it.changed + it.replaced + it.deleted }
        val eligible = (0 until count).filter { it !in touched && plan.file(it).kind == FileKind.PHOTO }
        val shuffled = eligible.shuffled(Mixing.random(LibraryPlan.GENERATOR_VERSION, plan.seed, round.toLong(), Aspect.MUTATION))
        val alreadyRestored = earlier.flatMapTo(HashSet()) { it.restored }
        val restorable = earlier.flatMap { it.deleted.sorted() }.filter { it !in alreadyRestored }.take(q)
        val deleted = shuffled.take(q)
        val replaced = shuffled.drop(q).take(q)
        val changed = shuffled.drop(2 * q).take(max(0, n - 2 * q - restorable.size))
        return MutationRound(round, sharePercent, changed.sorted(), replaced.sorted(), deleted.sorted(), restorable.sorted())
    }

    /** What a changed (or, with [replaced], replaced) file becomes in [round]. */
    fun mutated(file: PlannedFile, round: Int, replaced: Boolean): PlannedFile {
        val seed = Mixing.mix(LibraryPlan.GENERATOR_VERSION, file.pictureSeed, round.toLong(), Aspect.PICTURE_ROUND.code)
        val takenAt: LocalDateTime? = if (!replaced) file.details.takenAt
        else (file.details.takenAt?.plusDays(400) ?: LocalDateTime.of(2016, 6, 1, 12, 0, 0)).plusDays(round.toLong())
        return file.copy(
            details = file.details.copy(takenAt = takenAt),
            pictureSeed = seed,
            modifiedAtMillis = file.modifiedAtMillis + round * DAY_MILLIS,
            // A changed HEIC gets new bytes with the same text; a replaced one is written as the template writes.
            spacePadded = file.picture == PictureKind.HEIC_PHOTO && !replaced,
        )
    }
}
