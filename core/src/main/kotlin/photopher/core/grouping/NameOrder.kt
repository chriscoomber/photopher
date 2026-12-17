package photopher.core.grouping

import java.text.Collator
import java.util.Locale

/**
 * The A to Z order of names the user sees in lists: folder tiles, and later friendly names, camera makes and
 * models and albums. Every such list uses this one comparator, so the order is the same everywhere.
 *
 * - Letters are compared in the UI language's order, ignoring capitals and treating accented letters as
 *   near their plain ones (a collator at secondary strength).
 * - A run of digits is compared by its value, so "Trip 2" comes before "Trip 10". Leading zeros don't
 *   count ("Photo 007" equals "Photo 7"), and numbers of any length compare correctly.
 * - At the same place, a run of digits comes before letters.
 *
 * Names it finds equal (for example "Holiday" and "holiday") compare as 0: callers that need a fixed order
 * add their own ties (see [Grouping]). Thread-safe.
 */
class NameOrder private constructor(private val collator: Collator) : Comparator<String> {

    override fun compare(a: String, b: String): Int {
        val left = Chunks(a)
        val right = Chunks(b)
        while (true) {
            val leftChunk = left.next()
            val rightChunk = right.next()
            if (leftChunk == null || rightChunk == null) {
                return when {
                    leftChunk == null && rightChunk == null -> 0
                    leftChunk == null -> -1
                    else -> 1
                }
            }
            val result = compareChunks(leftChunk, rightChunk)
            if (result != 0) return result
        }
    }

    private fun compareChunks(a: String, b: String): Int {
        val aDigits = a[0].isAsciiDigit()
        val bDigits = b[0].isAsciiDigit()
        return when {
            aDigits && bDigits -> compareNumbers(a, b)
            aDigits -> -1
            bDigits -> 1
            // RuleBasedCollator.compare is synchronized, so one collator can be shared between threads.
            else -> collator.compare(a, b)
        }
    }

    /** Compares two runs of digits by value without parsing them, so any length works. */
    private fun compareNumbers(a: String, b: String): Int {
        val aValue = a.trimStart('0')
        val bValue = b.trimStart('0')
        if (aValue.length != bValue.length) return aValue.length.compareTo(bValue.length)
        return aValue.compareTo(bValue)
    }

    /** Splits a name into alternating runs of digits and of everything else. */
    private class Chunks(private val text: String) {
        private var position = 0

        fun next(): String? {
            if (position >= text.length) return null
            val start = position
            val digits = text[start].isAsciiDigit()
            while (position < text.length && text[position].isAsciiDigit() == digits) position++
            return text.substring(start, position)
        }
    }

    companion object {
        /** The name order for the UI language [locale]. */
        fun forLocale(locale: Locale): NameOrder =
            NameOrder(Collator.getInstance(locale).apply { strength = Collator.SECONDARY })

        // Only ASCII digits count as numbers: other scripts' digits are rare in folder names, and treating them
        // as letters keeps their order the collator's.
        private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'
    }
}
