package photopher.ui.strings

import photopher.core.photo.Camera
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** The parts of a date taken, each in the language's words, for the words resource that puts them in order. */
data class DateTakenParts(val weekday: String, val day: String, val month: String, val year: String, val time: String)

/** Number, date and camera formats for on-screen words. */
object Formats {
    private val time24 = DateTimeFormatter.ofPattern("HH:mm")

    /** [value] as a whole number with the grouping separators of [locale], for example "1,250". */
    fun count(value: Int, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getIntegerInstance(locale).format(value)

    /**
     * The parts of [taken] for "Wednesday 25 December 2019, 10:41": the weekday and month in full in [locale]'s
     * words, the day without a leading zero, and the 24-hour time. Their order and punctuation come from the
     * words resource, because the language's usual full date (with a comma after the weekday in British English)
     * is not the wording the design gives.
     */
    fun dateTaken(taken: LocalDateTime, locale: Locale = Locale.getDefault()) = DateTakenParts(
        weekday = taken.dayOfWeek.getDisplayName(TextStyle.FULL, locale),
        day = taken.dayOfMonth.toString(),
        month = taken.month.getDisplayName(TextStyle.FULL, locale),
        year = taken.year.toString(),
        time = time24.format(taken),
    )

    /**
     * The camera as make and model ("Canon EOS 450D"), or null when neither is recorded. Many cameras repeat the
     * make at the start of the model ("Canon" / "Canon EOS 450D"); the make is then left out so it isn't said twice.
     */
    fun camera(camera: Camera): String? {
        val make = camera.make
        val model = camera.model
        return when {
            make == null -> model
            model == null -> make
            model.startsWith(make, ignoreCase = true) -> model
            else -> "$make $model"
        }
    }
}
