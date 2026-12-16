package photopher.tools.twocores

import kotlin.test.Test
import kotlin.test.assertEquals

class AffinityMaskTest {
    @Test
    fun `the mask is written in upper-case hex without a prefix`() {
        assertEquals("3C", AffinityMask.hex(0x3C))
        assertEquals("FF00", AffinityMask.hex(0xFF00))
        assertEquals("8000000000000000", AffinityMask.hex(1L shl 63))
    }

    @Test
    fun `counts the logical processors in a mask`() {
        assertEquals(4, AffinityMask.processorCount(0x3C))
        assertEquals(1, AffinityMask.processorCount(1L shl 63))
    }
}
