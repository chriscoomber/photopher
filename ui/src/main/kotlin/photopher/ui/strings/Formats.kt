package photopher.ui.strings

import java.text.NumberFormat
import java.util.Locale

/** Number formats for on-screen words. */
object Formats {
    /** [value] as a whole number with the grouping separators of [locale], for example "1,250". */
    fun count(value: Int, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getIntegerInstance(locale).format(value)
}
