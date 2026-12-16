package photopher.tools.twocores

import java.nio.file.Path
import java.nio.file.Paths

/** What the launcher was asked to start. */
sealed interface LaunchRequest {
    /** Start a JVM: [java] executable, then [javaArgs] (options, `-cp`, main class, program arguments), through an argument file in [argFileDir]. */
    data class Java(val java: Path, val javaArgs: List<String>, val argFileDir: Path) : LaunchRequest

    /** Start any program with its arguments. */
    data class Program(val program: Path, val args: List<String>) : LaunchRequest
}

/** The launcher's own command line. */
object LauncherArgs {
    /** `--java <exe> --argfile-dir <dir> -- <args...>` or `--program <exe> -- <args...>`; null for anything else. */
    fun parse(args: Array<String>): LaunchRequest? {
        val separator = args.indexOf("--")
        if (separator < 0) return null
        val own = args.take(separator)
        val rest = args.drop(separator + 1)
        return when {
            own.size == 4 && own[0] == "--java" && own[2] == "--argfile-dir" -> LaunchRequest.Java(Paths.get(own[1]), rest, Paths.get(own[3]))
            own.size == 2 && own[0] == "--program" -> LaunchRequest.Program(Paths.get(own[1]), rest)
            else -> null
        }
    }
}
