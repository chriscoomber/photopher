package photopher.platform.files

import photopher.core.ports.AllowedPlaces
import java.nio.file.Path

/**
 * The first two steps of the file port's guard: the path must be absolute and normalised (a caller's bug
 * if not), and it must lie inside an allowed place. Asks nothing of the file system.
 */
internal class PlaceGuard(private val allowed: AllowedPlaces) {
    /**
     * True when [path] may be listed or read.
     * @throws IllegalArgumentException when [path] is not absolute and normalised
     */
    fun permits(path: Path): Boolean {
        WindowsPaths.requireAbsoluteAndNormalised(path)
        return allowed.allows(path)
    }
}
