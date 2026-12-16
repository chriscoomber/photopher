package photopher.tools.perfreport

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QualityChoiceTest {
    @Test
    fun `chooses the highest quality whose average is within the limit`() {
        assertEquals(80, QualityChoice.highestWithin(mapOf(70 to 12_000.0, 80 to 18_500.0, 85 to 21_000.0, 90 to 30_000.0), 19_000.0))
    }

    @Test
    fun `an average exactly at the limit counts`() {
        assertEquals(85, QualityChoice.highestWithin(mapOf(80 to 15_000.0, 85 to 19_000.0, 90 to 19_000.1), 19_000.0))
    }

    @Test
    fun `no quality within the limit gives none`() {
        assertNull(QualityChoice.highestWithin(mapOf(70 to 25_000.0, 71 to 26_000.0), 19_000.0))
        assertNull(QualityChoice.highestWithin(emptyMap(), 19_000.0))
    }
}
