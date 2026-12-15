package photopher.media.metadata

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

/** Reads the text of an EXIF date tag (`yyyy:MM:dd HH:mm:ss`) as recorded, with no time zone. */
internal object RecordedDate {
    // STRICT so that month 13 or day 32 is refused instead of being rolled over into the next month.
    private val format = DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT)

    /** Trailing NULs and spaces are ignored; anything else that is not exactly a valid date and time (blank, all zeros, extra text) is null. */
    fun parse(text: String?): LocalDateTime? {
        val trimmed = text?.trimEnd('\u0000', ' ') ?: return null
        return try {
            LocalDateTime.parse(trimmed, format)
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
