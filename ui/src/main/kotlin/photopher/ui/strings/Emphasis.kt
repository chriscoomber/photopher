package photopher.ui.strings

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/**
 * Fills a string resource's numbered places (`%1$s`, `%2$s`…) and sets the names in it in Semibold, as the style
 * guide asks for a folder's name inside a sentence. The words put in are never read as places themselves. Pure.
 */
object Emphasis {
    /** Words to put in a place, in the style they already have. */
    data class Part(val text: AnnotatedString)

    /** A name: set in Semibold. */
    fun name(text: String) = strong(text)

    /** Words the sentence turns on, a "not" for example: set in Semibold. */
    fun strong(text: String) = Part(AnnotatedString(text, SpanStyle(fontWeight = FontWeight.SemiBold)))

    /** Plain words, a number for example. */
    fun plain(text: String) = Part(AnnotatedString(text))

    /**
     * One or more [names], each in Semibold, as one list: the template [between] puts the next name (its second place) after
     * those before it (its first), and [last] does so for the last name.
     */
    fun names(names: List<String>, between: String, last: String = between): Part =
        names.map(::name).reduceIndexed { index, before, next -> Part(fill(if (index == names.lastIndex) last else between, before, next)) }

    private val place = Regex("%(\\d+)\\\$s")

    /** [template] with each `%n$s` replaced by the nth of [parts]. */
    fun fill(template: String, vararg parts: Part): AnnotatedString = buildAnnotatedString {
        var from = 0
        for (match in place.findAll(template)) {
            append(template.substring(from, match.range.first))
            append(parts[match.groupValues[1].toInt() - 1].text)
            from = match.range.last + 1
        }
        append(template.substring(from))
    }
}
