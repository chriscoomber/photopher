package photopher.tools.twocores

import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

/**
 * Starts a program limited to two cores, from outside it: `cmd /c start "" /b /wait /affinity <mask>` puts
 * the affinity in force from process creation, and a JVM also gets `-XX:ActiveProcessorCount` so its sizing
 * is certain. The launcher itself changes nothing about its own process. Plain blocking.
 */
object TwoCoreLauncher {
    /** Runs [args] (see [LauncherArgs]); returns the started program's exit code, or 2 when nothing was started. */
    fun run(args: Array<String>, out: (String) -> Unit): Int {
        val request = LauncherArgs.parse(args)
        if (request == null) {
            out("Usage: two-cores --java <java> --argfile-dir <folder> -- <java arguments>  or  two-cores --program <program> -- <arguments>")
            return 2
        }
        val cores = ProcessorTopology.read()
        if (cores == null) {
            out("Cannot limit to two cores: the processor layout could not be read (this tool works on Windows only).")
            return 2
        }
        val choice = CorePicker.pick(cores)
        if (choice !is CoreChoice.Chosen) {
            out("Cannot limit to two cores: fewer than two cores were found.")
            return 2
        }
        val hex = AffinityMask.hex(choice.mask)
        val count = AffinityMask.processorCount(choice.mask)
        val processors = (0 until 64).filter { choice.mask ushr it and 1L == 1L }.joinToString(", ")
        val noSmt = if (choice.cores.none { it.smt }) ", hyper-threading off when the chosen cores have no SMT" else ""
        out("Starting limited to 2 cores: logical processors $processors (mask $hex)$noSmt.")
        val target = when (request) {
            is LaunchRequest.Java -> "\"${request.java}\" @\"${writeArgFile(request, count, hex)}\""
            is LaunchRequest.Program -> (listOf(request.program.toString()) + request.args).joinToString(" ") { "\"$it\"" }
        }
        // `start /wait` leaves the program's exit code in the error level, but `cmd /c start` itself always exits 0,
        // so the error level is passed on by hand (delayed expansion, as it changes while the line runs). The one
        // argument is already wrapped in quotes, which Java then leaves alone and cmd strips from both ends.
        val line = "\"start \"\" /b /wait /affinity $hex $target & exit !errorlevel!\""
        val command = listOf("cmd", "/v:on", "/c", line)
        return ProcessBuilder(command).inheritIO().start().waitFor()
    }

    private fun writeArgFile(request: LaunchRequest.Java, count: Int, hex: String): Path {
        Files.createDirectories(request.argFileDir)
        val file = request.argFileDir.resolve("two-cores-${ProcessHandle.current().pid()}.args")
        val own = listOf(
            "-XX:ActiveProcessorCount=$count",
            "-Dphotopher.twoCores.mask=$hex",
            "-Dphotopher.twoCores.processorName=${ProcessorName.read().orEmpty()}",
        )
        Files.write(file, ArgFile.lines(own + request.javaArgs))
        return file
    }
}

/** The launcher's entry: exits with the started program's exit code. */
fun main(args: Array<String>) {
    exitProcess(TwoCoreLauncher.run(args, ::println))
}
