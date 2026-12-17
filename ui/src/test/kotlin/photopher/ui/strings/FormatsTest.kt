package photopher.ui.strings

import photopher.core.photo.Camera
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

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

    @Test
    fun `a date taken is split into its weekday, day, month, year and 24-hour time in the language's names`() {
        val parts = Formats.dateTaken(LocalDateTime.of(2019, 12, 25, 10, 41), Locale.UK)
        assertEquals(DateTakenParts("Wednesday", "25", "December", "2019", "10:41"), parts)
        assertEquals("Mittwoch", Formats.dateTaken(LocalDateTime.of(2019, 12, 25, 10, 41), Locale.GERMANY).weekday)
    }

    @Test
    fun `an early morning time keeps its leading zero and a single-digit day has none`() {
        val parts = Formats.dateTaken(LocalDateTime.of(2020, 3, 1, 7, 5), Locale.UK)
        assertEquals("1", parts.day)
        assertEquals("07:05", parts.time)
    }

    @Test
    fun `a camera is its make and model, without the make twice when the model already starts with it`() {
        assertEquals("Canon EOS 450D", Formats.camera(Camera("Canon", "Canon EOS 450D")))
        assertEquals("Apple iPhone 12", Formats.camera(Camera("Apple", "iPhone 12")))
        assertEquals("NIKON CORPORATION NIKON D3200", Formats.camera(Camera("NIKON CORPORATION", "NIKON D3200")))
        assertEquals("Canon EOS 450D", Formats.camera(Camera("CANON", "Canon EOS 450D")))
    }

    @Test
    fun `a camera with only a make or only a model is that alone, and with neither it is not known`() {
        assertEquals("Canon", Formats.camera(Camera("Canon", null)))
        assertEquals("EOS 450D", Formats.camera(Camera(null, "EOS 450D")))
        assertNull(Formats.camera(Camera.NOT_RECORDED))
    }
}

