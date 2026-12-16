package photopher.tools.twocores

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CorePickerTest {
    private fun core(mask: Long, efficiencyClass: Int = 0, group: Int = 0, smt: Boolean = true) = PhysicalCore(efficiencyClass, group, mask, smt)

    private fun chosen(cores: List<PhysicalCore>) = assertIs<CoreChoice.Chosen>(CorePicker.pick(cores))

    @Test
    fun `on a hybrid processor it picks two performance cores and skips the first`() {
        val performance = listOf(core(0x3, 1), core(0xC, 1), core(0x30, 1), core(0xC0, 1))
        val efficiency = listOf(core(0x100, 0, smt = false), core(0x200, 0, smt = false))
        val result = chosen(efficiency + performance)
        assertEquals(listOf(0xCL, 0x30L), result.cores.map { it.logicalMask })
        assertEquals(0x3CL, result.mask)
    }

    @Test
    fun `with exactly two performance cores it picks both`() {
        val result = chosen(listOf(core(0x3, 1), core(0xC, 1), core(0x10, 0, smt = false), core(0x20, 0, smt = false)))
        assertEquals(listOf(0x3L, 0xCL), result.cores.map { it.logicalMask })
    }

    @Test
    fun `with one performance core it falls back to the two fastest cores`() {
        val result = chosen(listOf(core(0x3, 1), core(0x10, 0), core(0x20, 0)))
        assertEquals(listOf(0x3L, 0x10L), result.cores.map { it.logicalMask })
    }

    @Test
    fun `on an ordinary processor with hyper-threading it picks two cores with four logical processors`() {
        val result = chosen((0 until 6).map { core(0x3L shl (it * 2)) })
        assertEquals(0xFL shl 2, result.mask)
        assertEquals(4, AffinityMask.processorCount(result.mask))
    }

    @Test
    fun `without hyper-threading the mask has two logical processors`() {
        val result = chosen((0 until 4).map { core(1L shl it, smt = false) })
        assertEquals(2, AffinityMask.processorCount(result.mask))
        assertEquals(0x6L, result.mask)
    }

    @Test
    fun `cores outside the first processor group are ignored`() {
        val result = chosen(listOf(core(0x1, group = 0, smt = false), core(0x2, group = 0, smt = false), core(0x1, group = 1), core(0x2, efficiencyClass = 5, group = 1)))
        assertEquals(listOf(0x1L, 0x2L), result.cores.map { it.logicalMask })
    }

    @Test
    fun `fewer than two cores is too few`() {
        assertEquals(CoreChoice.TooFewCores(1), CorePicker.pick(listOf(core(0x3), core(0x3, group = 1))))
        assertEquals(CoreChoice.TooFewCores(0), CorePicker.pick(emptyList()))
    }
}
