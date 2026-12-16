package photopher.tools.perfreport

import photopher.tools.perfdata.GeneratorArgs
import photopher.tools.perfdata.GeneratorArgsParser
import photopher.tools.perfdata.ParsedArgs

/** What the harness's command line asked for. */
data class PerfArgs(val library: GeneratorArgs, val preChecks: Boolean)

/** Reads `--target <dir> [--count <n>] [--seed <n>] [--pre-checks]` with the generator's rules. */
object PerfArgsParser {
    /** The arguments, or a one-line message naming what is wrong. */
    fun parse(args: Array<String>): Result<PerfArgs> {
        val preChecks = "--pre-checks" in args
        return when (val parsed = GeneratorArgsParser.parse(args.filter { it != "--pre-checks" }.toTypedArray())) {
            is ParsedArgs.Invalid -> Result.failure(IllegalArgumentException(parsed.message))
            is ParsedArgs.Parsed ->
                if (parsed.args.mutateSharePercent != null) Result.failure(IllegalArgumentException("Option --mutate is not used by the report."))
                else Result.success(PerfArgs(parsed.args, preChecks))
        }
    }
}
