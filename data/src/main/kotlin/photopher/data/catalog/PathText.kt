package photopher.data.catalog

/**
 * Splits path text the way the catalog stores it (as the OS gave it), without touching the file system.
 * The separator is taken from the text itself, so the answer does not depend on the computer running it.
 */
internal object PathText {
    /** Backslash when the path has one (Windows), else slash. */
    fun separatorOf(path: String): Char = if ('\\' in path) '\\' else '/'

    /**
     * The folder paths from [from] down to [to], both included, each the text up to a separator.
     * The first is [from] as written; [to] must start with [from] (its path key does).
     */
    fun chain(from: String, to: String, separator: Char): List<String> {
        val paths = mutableListOf(from)
        for (index in from.length + 1 until to.length) {
            if (to[index] == separator) paths += to.substring(0, index)
        }
        if (to.length > from.length) paths += to
        return paths
    }

    /** The path of the folder holding [path], or null for a drive top or the file system's top. */
    fun parentOf(path: String, separator: Char): String? {
        if (path.endsWith(separator)) return null
        val cut = path.lastIndexOf(separator)
        if (cut < 0) return null
        val parent = path.substring(0, cut)
        // "C:" is the drive's top, which the OS writes "C:\".
        return if (parent.isEmpty() || parent.endsWith(':')) parent + separator else parent
    }
}
