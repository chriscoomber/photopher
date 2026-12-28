package photopher.build

import kotlin.test.Test
import kotlin.test.assertEquals

class EditionJvmArgsTest {
    @Test
    fun `the options are the heap limit, native access and no performance data file`() {
        assertEquals(listOf("-Xmx1g", "--enable-native-access=ALL-UNNAMED", "-XX:-UsePerfData"), EditionJvmArgs.of("1g"))
    }

    @Test
    fun `the heap limit comes from the edition`() {
        assertEquals("-Xmx3g", EditionJvmArgs.of("3g").first())
    }
}
