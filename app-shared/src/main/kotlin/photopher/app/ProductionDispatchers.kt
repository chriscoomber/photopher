package photopher.app

import kotlinx.coroutines.Dispatchers
import photopher.core.concurrency.AppDispatchers
import kotlin.math.max

/** The real work contexts, created once at start-up. */
object ProductionDispatchers {
    /** One fewer worker than hardware threads, so the UI thread always has a core; at least one. */
    fun cpuWorkers(hardwareThreads: Int): Int = max(1, hardwareThreads - 1)

    /**
     * IO reads (8 at once), CPU work, the single writer shared by both stores, and the single AI
     * context. They share the underlying thread pools, only the number running at once differs.
     */
    fun create(hardwareThreads: Int = Runtime.getRuntime().availableProcessors()): AppDispatchers = AppDispatchers(
        io = Dispatchers.IO.limitedParallelism(8),
        cpu = Dispatchers.Default.limitedParallelism(cpuWorkers(hardwareThreads)),
        writer = Dispatchers.IO.limitedParallelism(1),
        ai = Dispatchers.Default.limitedParallelism(1),
    )
}
