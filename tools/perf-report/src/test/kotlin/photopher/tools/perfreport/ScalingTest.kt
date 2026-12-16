package photopher.tools.perfreport

import kotlin.test.Test
import kotlin.test.assertEquals

class ScalingTest {
    @Test
    fun `totals scale linearly to 50,000`() {
        assertEquals(500.0, Scaling.toFiftyThousand(100.0, 10_000))
        assertEquals(50.0, Scaling.toFiftyThousand(50.0, 50_000))
    }

    @Test
    fun `the worked-out note names the count measured`() {
        assertEquals("(worked out from 10,000 files, not measured)", Scaling.workedOutNote(10_000))
        assertEquals("(worked out from 40 files, not measured)", Scaling.workedOutNote(40))
    }
}
