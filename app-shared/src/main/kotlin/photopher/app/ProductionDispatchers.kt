package photopher.app

import kotlinx.coroutines.Dispatchers
import photopher.core.concurrency.AppDispatchers
import kotlin.math.max

/** How many workers each context has; built from the same numbers as the dispatchers. */
data class WorkerCounts(val io: Int, val cpu: Int)

/** The real work contexts, created once at start-up. */
object ProductionDispatchers {
    private const val IO_WORKERS = 8

    /** One fewer worker than hardware threads, so the UI thread always has a core; at least one. */
    fun cpuWorkers(hardwareThreads: Int): Int = max(1, hardwareThreads - 1)

    /** The worker counts [create] uses for the same [hardwareThreads]: 8 IO workers, [cpuWorkers] CPU workers. */
    fun workerCounts(hardwareThreads: Int = Runtime.getRuntime().availableProcessors()): WorkerCounts =
        WorkerCounts(io = IO_WORKERS, cpu = cpuWorkers(hardwareThreads))

    /**
     * IO reads (8 at once), CPU work, the single writer shared by both stores, the single library
     * context (the snapshot's one mutator) and the single AI context. They share the underlying thread pools, only the number running at once differs.
     */
    fun create(hardwareThreads: Int = Runtime.getRuntime().availableProcessors()): AppDispatchers = AppDispatchers(
        io = Dispatchers.IO.limitedParallelism(IO_WORKERS),
        cpu = Dispatchers.Default.limitedParallelism(cpuWorkers(hardwareThreads)),
        writer = Dispatchers.IO.limitedParallelism(1),
        library = Dispatchers.IO.limitedParallelism(1),
        ai = Dispatchers.Default.limitedParallelism(1),
    )
}
