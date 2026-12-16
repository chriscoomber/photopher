package photopher.app

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class ProductionDispatchersTest {
    @Test
    fun `uses one fewer CPU worker than hardware threads, at least one`() {
        assertEquals(7, ProductionDispatchers.cpuWorkers(8))
        assertEquals(1, ProductionDispatchers.cpuWorkers(2))
        assertEquals(1, ProductionDispatchers.cpuWorkers(1))
    }

    @Test
    fun `worker counts give 8 readers and one CPU worker fewer than hardware threads`() {
        assertEquals(WorkerCounts(io = 8, cpu = 3), ProductionDispatchers.workerCounts(hardwareThreads = 4))
        assertEquals(WorkerCounts(io = 8, cpu = 1), ProductionDispatchers.workerCounts(hardwareThreads = 1))
    }

    @Test
    fun `creates IO, CPU, writer, library and AI contexts with the documented limits`() {
        val dispatchers = ProductionDispatchers.create(hardwareThreads = 4)

        assertEquals(8, peakRunningAtOnce(dispatchers.io))
        assertEquals(3, peakRunningAtOnce(dispatchers.cpu))
        assertEquals(1, peakRunningAtOnce(dispatchers.writer))
        assertEquals(1, peakRunningAtOnce(dispatchers.library))
        assertEquals(1, peakRunningAtOnce(dispatchers.ai))
    }

    @Test
    fun `the library context runs one task at a time`() {
        assertEquals(1, peakRunningAtOnce(ProductionDispatchers.create(hardwareThreads = 4).library))
    }

    /**
     * Launches more tasks than any limit allows. Each holds its place until the limit's worth of
     * tasks is running (or a timeout passes), so the peak is the limit and never more.
     */
    private fun peakRunningAtOnce(context: CoroutineDispatcher): Int {
        val running = AtomicInteger()
        val peak = AtomicInteger()
        runBlocking {
            (1..24).map {
                async(context) {
                    val now = running.incrementAndGet()
                    peak.accumulateAndGet(now, ::maxOf)
                    // Hold the slot long enough for the others the limit allows to start.
                    Thread.sleep(150)
                    running.decrementAndGet()
                }
            }.awaitAll()
        }
        return peak.get()
    }
}
