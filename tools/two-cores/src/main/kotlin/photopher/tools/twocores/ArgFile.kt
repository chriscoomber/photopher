package photopher.tools.twocores

/** Java argument files (`@file`), which keep long classpaths and Windows paths out of the command line. */
object ArgFile {
    /** One argument per line, each in double quotes, with backslashes and quotes escaped by a backslash. */
    fun lines(args: List<String>): List<String> =
        args.map { "\"" + it.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" }
}
