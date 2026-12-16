package photopher.tools.twocores

import java.nio.file.Files
import java.nio.file.Paths
import kotlin.system.exitProcess

/** A program for the launch tests: writes what it sees of its own limit to the file named by its first argument, then exits with 7. */
object AffinityProbe {
    @JvmStatic
    fun main(args: Array<String>) {
        val seen = "processors=${Runtime.getRuntime().availableProcessors()}\naffinity=${ProcessAffinity.currentProcessorCount()}\nmask=${System.getProperty("photopher.twoCores.mask")}\n"
        Files.writeString(Paths.get(args[0]), seen)
        exitProcess(7)
    }
}
