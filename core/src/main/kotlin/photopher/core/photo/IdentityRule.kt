package photopher.core.photo

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * The identity fingerprint of a photo: the details that say whether a changed file is still the same photo.
 * [takenAt] is kept to the second, as the catalog stores it; null means no date was recorded.
 */
data class IdentityDetails(val takenAt: LocalDateTime?, val cameraMake: String?, val cameraModel: String?) {
    companion object {
        /** The identity details of a photo's recorded [details], its date cut to the second. */
        fun of(details: PhotoDetails): IdentityDetails =
            IdentityDetails(details.takenAt?.truncatedTo(ChronoUnit.SECONDS), details.camera.make, details.camera.model)
    }
}

/** What the identity rule decided about a changed file at a known place. */
enum class SameOrDifferent {
    /** The same photo, edited: it keeps its ID, albums and choices. */
    SAME,

    /** A different photo: the old one is forgotten and a new one takes its place. */
    DIFFERENT,
}

/**
 * Decides whether a file that changed since the last check is the same photo, edited, or a different photo.
 * Pure.
 *
 * Same only when the date taken is recorded both before and now and is equal (to the second), and the camera
 * make and model are each equal, where "not recorded" equals "not recorded". A photo with no recorded date
 * counts as a different photo whenever its file changes: with nothing to compare, a screenshot saved over
 * another would otherwise keep the old one's albums and choices.
 */
object IdentityRule {
    /** Same or different, comparing what was recorded [before] with what the file records [now]. */
    fun judge(before: IdentityDetails, now: IdentityDetails): SameOrDifferent {
        val beforeDate = before.takenAt?.truncatedTo(ChronoUnit.SECONDS) ?: return SameOrDifferent.DIFFERENT
        val nowDate = now.takenAt?.truncatedTo(ChronoUnit.SECONDS) ?: return SameOrDifferent.DIFFERENT
        val same = beforeDate == nowDate && before.cameraMake == now.cameraMake && before.cameraModel == now.cameraModel
        return if (same) SameOrDifferent.SAME else SameOrDifferent.DIFFERENT
    }
}
