package photopher.tools.twocores

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import java.nio.charset.StandardCharsets

/** The foreign-function calls of the launcher and the harness: topology, this process's affinity, the processor name. */
internal object Kernel32Topology {
    private val isWindows = System.getProperty("os.name").startsWith("Windows")
    private val linker by lazy { Linker.nativeLinker() }
    private val capture by lazy { Linker.Option.captureCallState("GetLastError") }
    private val errorOffset by lazy { Linker.Option.captureStateLayout().byteOffset(MemoryLayout.PathElement.groupElement("GetLastError")) }

    private fun kernel(name: String, descriptor: FunctionDescriptor, vararg options: Linker.Option) =
        linker.downcallHandle(SymbolLookup.libraryLookup("kernel32", Arena.global()).find(name).orElseThrow(), descriptor, *options)

    /** GetLogicalProcessorInformationEx(RelationProcessorCore): once for the length (error 122 expected), then with a buffer. */
    fun readCores(): List<PhysicalCore>? {
        if (!isWindows) return null
        return try {
            val call = kernel(
                "GetLogicalProcessorInformationEx",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS),
                capture,
            )
            Arena.ofConfined().use { arena ->
                val state = arena.allocate(Linker.Option.captureStateLayout())
                val length = arena.allocate(ValueLayout.JAVA_INT)
                call.invoke(state, 0, MemorySegment.NULL, length) as Int
                val needed = length.get(ValueLayout.JAVA_INT, 0)
                if (needed <= 0) return null
                val buffer = arena.allocate(needed.toLong())
                if ((call.invoke(state, 0, buffer, length) as Int) == 0) return null
                ProcessorTopology.parse(buffer.toArray(ValueLayout.JAVA_BYTE).copyOf(length.get(ValueLayout.JAVA_INT, 0)))
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** The logical processors this process may run on, through GetProcessAffinityMask; null when not Windows or on failure. */
    fun currentProcessorCount(): Int? {
        if (!isWindows) return null
        return try {
            val getCurrent = kernel("GetCurrentProcess", FunctionDescriptor.of(ValueLayout.ADDRESS))
            val getMask = kernel(
                "GetProcessAffinityMask",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS),
            )
            Arena.ofConfined().use { arena ->
                val process = getCurrent.invoke() as MemorySegment
                val processMask = arena.allocate(ValueLayout.JAVA_LONG)
                val systemMask = arena.allocate(ValueLayout.JAVA_LONG)
                if ((getMask.invoke(process, processMask, systemMask) as Int) == 0) null
                else AffinityMask.processorCount(processMask.get(ValueLayout.JAVA_LONG, 0))
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** HKLM\HARDWARE\DESCRIPTION\System\CentralProcessor\0\ProcessorNameString through RegGetValueW; null when unreadable. */
    fun processorName(): String? {
        if (!isWindows) return null
        return try {
            val call = linker.downcallHandle(
                SymbolLookup.libraryLookup("advapi32", Arena.global()).find("RegGetValueW").orElseThrow(),
                FunctionDescriptor.of(
                    ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
                    ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                ),
            )
            Arena.ofConfined().use { arena ->
                val key = arena.allocateFrom("HARDWARE\\DESCRIPTION\\System\\CentralProcessor\\0", StandardCharsets.UTF_16LE)
                val value = arena.allocateFrom("ProcessorNameString", StandardCharsets.UTF_16LE)
                val buffer = arena.allocate(512)
                val size = arena.allocate(ValueLayout.JAVA_INT)
                size.set(ValueLayout.JAVA_INT, 0, 512)
                // HKEY_LOCAL_MACHINE = 0x80000002, RRF_RT_REG_SZ = 2
                val status = call.invoke(0x80000002L, key, value, 2, MemorySegment.NULL, buffer, size) as Int
                if (status != 0) null else buffer.getString(0, StandardCharsets.UTF_16LE).trim().takeIf { it.isNotEmpty() }
            }
        } catch (_: Throwable) {
            null
        }
    }

    @Suppress("unused")
    private val keepErrorOffset get() = errorOffset
}

/** This process's affinity, through GetProcessAffinityMask. */
object ProcessAffinity {
    /** The number of logical processors this process may run on; null when not Windows or on failure. */
    fun currentProcessorCount(): Int? = Kernel32Topology.currentProcessorCount()
}

/** The processor's marketing name from the registry. */
object ProcessorName {
    /** `ProcessorNameString`; null when unreadable. */
    fun read(): String? = Kernel32Topology.processorName()
}
