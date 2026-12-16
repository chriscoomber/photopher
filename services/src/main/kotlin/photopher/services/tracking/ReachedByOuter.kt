package photopher.services.tracking

import photopher.core.files.FileResult
import photopher.core.ports.FileSystemPort
import java.nio.file.Path

/**
 * Works out whether an outer tracked folder's walk would reach a new folder: every folder from just below
 * the outer one down to and including the new one must be readable and neither hidden nor system, because
 * the walker never enters a hidden or system folder. A folder that can't be read counts as "not reached",
 * which only makes the new folder its own top-level group (nothing is counted twice).
 */
internal class ReachedByOuter(private val files: FileSystemPort) {
    /** True when walking [outer] reaches [inner]; [inner] must lie below [outer]. */
    suspend fun reaches(outer: Path, inner: Path): Boolean {
        val below = outer.relativize(inner)
        for (depth in 1..below.nameCount) {
            val entry = files.attributes(outer.resolve(below.subpath(0, depth)))
            if (entry !is FileResult.Ok || entry.value.hidden || entry.value.system) return false
        }
        return true
    }
}
