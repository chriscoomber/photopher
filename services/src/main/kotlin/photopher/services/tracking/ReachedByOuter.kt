package photopher.services.tracking

import photopher.core.files.FileResult
import photopher.core.ports.FileSystemPort
import java.nio.file.Path

/**
 * Works out whether an outer tracked folder's walk would reach a folder inside it: every folder from just below
 * the outer one down to and including the inner one must be readable and neither hidden nor system, because
 * the walker never enters a hidden or system folder. A folder that can't be read counts as "not reached", which
 * only makes the inner folder its own top-level group (nothing is counted twice). Reads attributes only.
 */
class ReachedByOuter(private val files: FileSystemPort) {
    /** What [check] found. */
    enum class Reach {
        /** The outer folder's walk goes into the inner one. */
        REACHED,

        /** A hidden, system or unreadable folder on the way (or the inner folder itself) stops the walk. */
        NOT_REACHED,

        /** The inner folder, or a folder on the way to it, is not there: nothing can be said. */
        GONE,
    }

    /** Whether walking [outer] reaches [inner], which must lie below [outer]. */
    suspend fun check(outer: Path, inner: Path): Reach {
        val below = outer.relativize(inner)
        for (depth in 1..below.nameCount) {
            when (val entry = files.attributes(outer.resolve(below.subpath(0, depth)))) {
                is FileResult.Ok -> if (entry.value.hidden || entry.value.system) return Reach.NOT_REACHED
                FileResult.Absent -> return Reach.GONE
                else -> return Reach.NOT_REACHED
            }
        }
        return Reach.REACHED
    }

    /** True when walking [outer] reaches [inner]; a folder that is not there counts as not reached. */
    suspend fun reaches(outer: Path, inner: Path): Boolean = check(outer, inner) == Reach.REACHED
}
