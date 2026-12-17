package photopher.platform.instance

import java.nio.file.Path

/**
 * Run in a separate process by the two-process tests: `<appData> try` prints how the launch started and exits;
 * `<appData> hold` takes the lock, prints it, and waits until the process is killed.
 */
object InstanceProbe {
    @JvmStatic
    fun main(args: Array<String>) {
        val start = SingleInstance({ }).acquireOrSignal(Path.of(args[0]))
        println(start::class.simpleName)
        System.out.flush()
        if (args[1] == "hold" && start is InstanceStart.First) Thread.sleep(Long.MAX_VALUE)
    }
}
