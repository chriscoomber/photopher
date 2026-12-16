package photopher.tools.perfreport

import java.lang.management.ManagementFactory
import java.lang.management.MemoryType
import kotlin.concurrent.thread

/** What one measured step cost. */
data class Metered(val wallMs: Double, val cpuMs: Double, val peakHeapBytes: Long, val peakCommittedBytes: Long)

/**
 * Measures a step: wall time, the process's CPU time (native threads included, as the operating system counts
 * them), the heap pools' peak use and the committed memory (sampled every 250 ms, the maximum). Only reads JVM
 * management beans and a clock, so it has no unit test; the first run proves it.
 */
internal class ProcessMeter {
    private val os = ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
    private val heapPools = ManagementFactory.getMemoryPoolMXBeans().filter { it.type == MemoryType.HEAP }

    /** Runs [block] and measures it. */
    suspend fun <T> measure(block: suspend () -> T): Pair<T, Metered> {
        heapPools.forEach { it.resetPeakUsage() }
        val running = java.util.concurrent.atomic.AtomicBoolean(true)
        val peakCommittedSeen = java.util.concurrent.atomic.AtomicLong(os.committedVirtualMemorySize)
        val sampler = thread(isDaemon = true, name = "perf-memory-sampler") {
            while (running.get()) {
                peakCommittedSeen.accumulateAndGet(os.committedVirtualMemorySize, ::maxOf)
                Thread.sleep(SAMPLE_MS)
            }
        }
        val cpuBefore = os.processCpuTime
        val start = System.nanoTime()
        val value = try {
            block()
        } finally {
            running.set(false)
        }
        val wallMs = (System.nanoTime() - start) / 1e6
        val cpuMs = (os.processCpuTime - cpuBefore) / 1e6
        sampler.join()
        val peakCommitted = maxOf(peakCommittedSeen.get(), os.committedVirtualMemorySize)
        val peakHeap = heapPools.sumOf { it.peakUsage.used }
        return value to Metered(wallMs, cpuMs, peakHeap, peakCommitted)
    }

    private companion object {
        const val SAMPLE_MS = 250L
    }
}
