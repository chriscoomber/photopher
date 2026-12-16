package photopher.tools.perfreport

import photopher.app.EditionContext
import photopher.app.EditionFeatures

/**
 * The harness: runs every measurement for one edition and prints and saves the report. Returns the process exit
 * code: 0 done, 2 invalid arguments or refused target, 3 could not start. Blocking.
 */
fun runPerfReport(args: Array<String>, edition: Edition, buildFeatures: (EditionContext) -> EditionFeatures): Int {
    val parsed = PerfArgsParser.parse(args).getOrElse {
        println(it.message)
        return 2
    }
    return PerfRun(parsed, edition, buildFeatures, ::println).run()
}
