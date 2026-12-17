package photopher.ui.strings

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class FormatsTest {
    @Test
    fun `counts get the locale's grouping separators`() {
        assertEquals("1,250", Formats.count(1250, Locale.US))
        assertEquals("1.250", Formats.count(1250, Locale.GERMANY))
        assertEquals("1,234,567", Formats.count(1_234_567, Locale.US))
    }

    @Test
    fun `small counts have no separator`() {
        assertEquals("0", Formats.count(0, Locale.US))
        assertEquals("12", Formats.count(12, Locale.US))
        assertEquals("999", Formats.count(999, Locale.GERMANY))
    }
}
