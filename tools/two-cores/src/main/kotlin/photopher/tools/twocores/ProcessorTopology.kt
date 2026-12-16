package photopher.tools.twocores

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Parses and reads the processor topology. */
object ProcessorTopology {
    private const val RELATION_PROCESSOR_CORE = 0
    private const val SMT_FLAG = 1

    /**
     * Parses a RelationProcessorCore buffer: records are walked by their Size field (offset 4). Per record:
     * Relationship at 0 (records of another relationship are skipped), Flags at 8 (1 = hyper-threading),
     * EfficiencyClass at 9, GroupCount at 30 (only the first group is read), GROUP_AFFINITY at 32: Mask
     * (8 bytes, little endian) then Group (2 bytes) at 40.
     */
    fun parse(buffer: ByteArray): List<PhysicalCore> {
        val bytes = ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN)
        val cores = mutableListOf<PhysicalCore>()
        var offset = 0
        while (offset + 8 <= buffer.size) {
            val size = bytes.getInt(offset + 4)
            if (size <= 0 || offset + size > buffer.size) break
            if (bytes.getInt(offset) == RELATION_PROCESSOR_CORE && size >= 42) {
                cores += PhysicalCore(
                    efficiencyClass = bytes.get(offset + 9).toInt() and 0xFF,
                    group = bytes.getShort(offset + 40).toInt() and 0xFFFF,
                    logicalMask = bytes.getLong(offset + 32),
                    smt = (bytes.get(offset + 8).toInt() and SMT_FLAG) != 0,
                )
            }
            offset += size
        }
        return cores
    }

    /** The machine's physical cores; Windows only (foreign function calls); null elsewhere or when the call fails. */
    fun read(): List<PhysicalCore>? = Kernel32Topology.readCores()
}
