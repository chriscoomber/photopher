package photopher.tools.twocores

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals

class ProcessorTopologyTest {
    /** One RelationProcessorCore record of [size] bytes as Windows lays it out. */
    private fun record(flags: Int, efficiencyClass: Int, mask: Long, group: Int, size: Int = 48, relationship: Int = 0): ByteArray {
        val bytes = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        bytes.putInt(0, relationship)
        bytes.putInt(4, size)
        bytes.put(8, flags.toByte())
        bytes.put(9, efficiencyClass.toByte())
        bytes.putShort(30, 1)
        bytes.putLong(32, mask)
        bytes.putShort(40, group.toShort())
        return bytes.array()
    }

    @Test
    fun `parses each core's efficiency class, hyper-threading flag and mask from the records`() {
        val buffer = record(flags = 1, efficiencyClass = 2, mask = 0x3, group = 0) + record(flags = 0, efficiencyClass = 0, mask = 0x1L shl 63, group = 1)
        assertEquals(
            listOf(PhysicalCore(2, 0, 0x3, smt = true), PhysicalCore(0, 1, 1L shl 63, smt = false)),
            ProcessorTopology.parse(buffer),
        )
    }

    @Test
    fun `walks records by their size field`() {
        // The first record is longer than the fixed part (more group masks follow it); the next must still be found.
        val buffer = record(flags = 1, efficiencyClass = 1, mask = 0x3, group = 0, size = 72) + record(flags = 1, efficiencyClass = 1, mask = 0xC, group = 0)
        assertEquals(listOf(0x3L, 0xCL), ProcessorTopology.parse(buffer).map { it.logicalMask })
    }
}
