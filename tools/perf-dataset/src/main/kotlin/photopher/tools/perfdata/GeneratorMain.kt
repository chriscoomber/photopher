package photopher.tools.perfdata

import photopher.core.photo.PixelSize
import photopher.platform.OsFamily
import photopher.platform.files.PlatformFiles
import photopher.platform.files.RawAttributeReader
import photopher.tools.perfdata.guard.Refusal
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.system.exitProcess

/** What the command line asked for. */
data class GeneratorArgs(val target: Path, val count: Int, val seed: Long, val mutateSharePercent: Double?)

/** What reading the command line gave. */
sealed interface ParsedArgs {
    /** A valid command line. */
    data class Parsed(val args: GeneratorArgs) : ParsedArgs

    /** A one-line message naming the flag that is wrong. */
    data class Invalid(val message: String) : ParsedArgs
}

/** Reads `--target <dir> [--count <n>] [--seed <n>] [--mutate <share>]`. */
object GeneratorArgsParser {
    /** Count 1 to 1,000,000 (default 10000); seed any Long (default 1); share above 0 and at most 50. */
    fun parse(args: Array<String>): ParsedArgs {
        val values = mutableMapOf<String, String>()
        var i = 0
        while (i < args.size) {
            val flag = args[i]
            if (flag !in FLAGS) return ParsedArgs.Invalid("Unknown option $flag.")
            if (i + 1 >= args.size) return ParsedArgs.Invalid("Option $flag needs a value.")
            values[flag] = args[i + 1]
            i += 2
        }
        val target = values["--target"] ?: return ParsedArgs.Invalid("Option --target is required.")
        val count = values["--count"]?.let { it.toIntOrNull() ?: return ParsedArgs.Invalid("Option --count must be a whole number.") } ?: 10_000
        if (count !in 1..1_000_000) return ParsedArgs.Invalid("Option --count must be from 1 to 1000000.")
        val seed = values["--seed"]?.let { it.toLongOrNull() ?: return ParsedArgs.Invalid("Option --seed must be a whole number.") } ?: 1L
        val share = values["--mutate"]?.let { it.toDoubleOrNull() ?: return ParsedArgs.Invalid("Option --mutate must be a number.") }
        if (share != null && !(share > 0.0 && share <= 50.0)) return ParsedArgs.Invalid("Option --mutate must be above 0 and at most 50.")
        return ParsedArgs.Parsed(GeneratorArgs(Paths.get(target), count, seed, share))
    }

    private val FLAGS = setOf("--target", "--count", "--seed", "--mutate")
}

/**
 * The generator's command line. Returns the exit code: 0 done, 2 invalid arguments, a refused target or (for
 * `--mutate`) no matching library. `main` passes the real values and exits with the code.
 */
fun runGenerator(
    args: Array<String>,
    repoRoot: Path,
    attributes: RawAttributeReader,
    environment: (String) -> String?,
    out: (String) -> Unit,
    photoSize: PixelSize = PixelSize(4000, 3000),
): Int {
    val parsed = when (val result = GeneratorArgsParser.parse(args)) {
        is ParsedArgs.Invalid -> { out(result.message); return 2 }
        is ParsedArgs.Parsed -> result.args
    }
    val parallelism = Runtime.getRuntime().availableProcessors()
    val libraries = PerfLibraries(repoRoot, attributes, environment, parallelism, out, photoSize)
    val request = LibraryRequest(parsed.target, parsed.count, parsed.seed)
    val library: GeneratedLibrary
    var made = 0
    var restored = 0
    if (parsed.mutateSharePercent != null) {
        library = when (val existing = libraries.existing(request)) {
            is ExistingResult.Found -> existing.library
            is ExistingResult.NotMatching -> { out(existing.reason); return 2 }
            is ExistingResult.Refused -> { out(describe(existing.refusal)); return 2 }
        }
        val summary = LibraryMutator(parallelism, out, photoSize).mutate(library, parsed.mutateSharePercent)
        out("Round ${summary.round} done: ${summary.changed} changed, ${summary.replaced} replaced, ${summary.deleted} deleted, ${summary.restored} put back.")
    } else {
        out("Estimated library size: about ${gigabytes(libraries.estimatedBytes(request))} GB.")
        when (val result = libraries.prepare(request)) {
            is PrepareResult.Refused -> { out(describe(result.refusal)); return 2 }
            is PrepareResult.Ready -> { library = result.library; made = result.made; restored = result.restored }
        }
        out("Library ready at ${library.libraryDir}: ${library.count} files, $made made now, $restored put back.")
    }
    out("The folder ${library.target} now uses ${libraries.sizeOnDisk(library) / (1024 * 1024)} MB.")
    out("Delete the folder ${library.target} when you are finished; nothing deletes it automatically.")
    return 0
}

private fun gigabytes(bytes: Long): String = String.format(java.util.Locale.ROOT, "%.1f", bytes / 1e9)

private fun describe(refusal: Refusal): String = when (refusal) {
    is Refusal.InsideRepository -> "That folder is inside the Photopher repository (${refusal.repoRoot}). Choose a folder outside it."
    is Refusal.ContainsRepository -> "That folder holds the Photopher repository (${refusal.repoRoot}). Choose a folder that does not."
    is Refusal.HoldsOtherFiles -> "That folder already holds other files (${refusal.names.joinToString(", ")}). Choose an empty or new folder."
    is Refusal.SyncedFolder -> "That folder is kept in sync with an online service (${refusal.evidence}). Choose a plain local folder."
    Refusal.NotAFolder -> "That path is a file, not a folder."
    is Refusal.NotEnoughSpace -> "The library needs about ${gigabytes(refusal.neededBytes)} GB but that drive has only ${gigabytes(refusal.freeBytes)} GB free. Choose a folder on a drive with more space, or a smaller --count."
    is Refusal.Unreadable -> "That folder exists but cannot be read (${refusal.reason}). Choose another folder."
}

/** Reads the repository root from the `photopher.repoRoot` property the Gradle task sets. */
fun main(args: Array<String>) {
    val repoRoot = Paths.get(requireNotNull(System.getProperty("photopher.repoRoot")) { "photopher.repoRoot is not set" })
    exitProcess(runGenerator(args, repoRoot, PlatformFiles.rawAttributeReader(OsFamily.of(System.getProperty("os.name"))), System::getenv, ::println))
}
