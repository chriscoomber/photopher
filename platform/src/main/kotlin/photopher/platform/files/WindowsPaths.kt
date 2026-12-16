package photopher.platform.files

import java.nio.file.Path

/** Path forms for the Windows calls. Both require an absolute, normalised path (`IllegalArgumentException` otherwise). */
internal object WindowsPaths {
    private const val LONG_PREFIX = "\\\\?\\"
    private const val UNC_PREFIX = "\\\\?\\UNC\\"

    /** `\\?\C:\a\b`, or `\\?\UNC\server\share\a` for a network path; an already prefixed path is kept. */
    fun longPath(path: Path): String {
        requireAbsoluteAndNormalised(path)
        val text = path.toString()
        return when {
            text.startsWith(LONG_PREFIX) -> text
            text.startsWith("\\\\") -> UNC_PREFIX + text.substring(2)
            else -> LONG_PREFIX + text
        }
    }

    /** The long path plus `\*` (`\\?\C:\*` for a drive root, which already ends in a backslash). */
    fun listingPattern(dir: Path): String {
        val long = longPath(dir)
        return if (long.endsWith("\\")) "$long*" else "$long\\*"
    }

    /** Shared by every entry point that takes a path from a caller. */
    fun requireAbsoluteAndNormalised(path: Path) {
        require(path.isAbsolute) { "The path must be absolute: $path" }
        require(path == path.normalize()) { "The path must be normalised: $path" }
    }
}
