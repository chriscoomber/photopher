package photopher.services.tracking

import photopher.core.place.DriveIdentity
import photopher.core.place.PathKey
import photopher.core.place.covers
import java.nio.file.Path

/** A tracked (or about to be tracked) folder, as far as finding the folders around another one goes. */
class OuterCandidate(val drive: DriveIdentity, val key: PathKey, val path: Path)

/**
 * Finds the innermost folder around another on the same drive: the one whose walk would be the first to reach it.
 * The reached-by-outer flag is always worked out towards that folder, so nested tracked folders form a chain in
 * which each walk answers for the next folder in. Pure.
 */
object InnermostOuter {
    /** The innermost of [candidates] that strictly surrounds [folder] on its drive, or null when none does. */
    fun of(folder: OuterCandidate, candidates: List<OuterCandidate>): OuterCandidate? =
        candidates
            .filter { it.drive == folder.drive && it.key != folder.key && it.key.covers(folder.key) }
            .maxByOrNull { it.key.value.length }
}
