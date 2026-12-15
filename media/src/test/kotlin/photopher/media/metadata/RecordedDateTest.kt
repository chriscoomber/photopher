package photopher.media.metadata

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecordedDateTest {
    @Test
    fun `parses a recorded date and time`() {
        assertEquals(LocalDateTime.of(2021, 6, 15, 14, 30, 0), RecordedDate.parse("2021:06:15 14:30:00"))
    }

    @Test
    fun `ignores trailing NULs and spaces`() {
        assertEquals(LocalDateTime.of(2021, 6, 15, 14, 30, 0), RecordedDate.parse("2021:06:15 14:30:00\u0000 \u0000"))
    }

    @Test
    fun `reads an all-zero date as no date`() {
        assertNull(RecordedDate.parse("0000:00:00 00:00:00"))
    }

    @Test
    fun `reads a blank date as no date`() {
        assertNull(RecordedDate.parse(""))
        assertNull(RecordedDate.parse("   \u0000"))
        assertNull(RecordedDate.parse(null))
    }

    @Test
    fun `reads an invalid month or day as no date`() {
        assertNull(RecordedDate.parse("2021:13:15 14:30:00"))
        assertNull(RecordedDate.parse("2021:02:30 14:30:00"))
        assertNull(RecordedDate.parse("2021:06:15 14:30:00 extra"))
    }
}
