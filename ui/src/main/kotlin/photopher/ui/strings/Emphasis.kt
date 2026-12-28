package photopher.ui.strings

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Fills a string resource's numbered places (`%1$s`, `%2$s`…) and sets the names in it in Semibold, as the style
 * guide asks for a folder's name inside a sentence. The words put in are never read as places themselves. Pure.
 */
object Emphasis {
    /** Words to put in a place, and whether they are a name (Semibold). */
    data class Part(val text: String, val semibold: Boolean)

    /** A name: set in Semibold. */
    fun name(text: String) = Part(text, semibold = true)

    /** A word the sentence turns on, a "not" for example: set in Semibold. */
    fun strong(text: String) = Part(text, semibold = true)

    /** Plain words, a number for example. */
    fun plain(text: String) = Part(text, semibold = false)

    private val place = Regex("%(\\d+)\\\$s")

    /** [template] with each `%n$s` replaced by the nth of [parts]. */
    fun fill(template: String, vararg parts: Part): AnnotatedString = buildAnnotatedString {
        var from = 0
        for (match in place.findAll(template)) {
            append(template.substring(from, match.range.first))
            val part = parts[match.groupValues[1].toInt() - 1]
            if (part.semibold) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(part.text) } else append(part.text)
            from = match.range.last + 1
        }
        append(template.substring(from))
    }
}
