package photopher.build

import kotlin.math.ceil

/**
 * Turns a Compose resources `strings.xml` into its pseudo-language twin, used by the UI tests to
 * catch text that is not taken from a resource (it would lack the brackets) and layouts that break
 * when words get longer.
 *
 * For each string and plural item value:
 * - the letters a, e, i, o, u, c, n (and capitals) become accented forms;
 * - placeholders (`%1$s`, `%d`), XML entities (`&#39;`) and backslash escapes (`\'`) stay as they are;
 * - `~` is appended, as many as 40% of the letters (rounded up);
 * - the whole value is wrapped in `[` and `]`.
 *
 * Pure; no files are read here.
 */
object PseudoStrings {
    private const val SWAPS = "aáeéiíoóuúcçnñAÁEÉIÍOÓUÚCÇNÑ"

    /** Placeholders, XML entities and backslash escapes: copied through without change. */
    private val untouched = Regex("""%\d+\$[sd]|%[sd]|&#?\w+;|\\.""")

    private val valueElement = Regex(
        """(<string\b[^>]*>)(.*?)(</string>)|(<item\b[^>]*>)(.*?)(</item>)""",
        RegexOption.DOT_MATCHES_ALL,
    )

    /** The pseudo-language twin of [stringsXml]; everything outside the values is kept as is. */
    fun transformFile(stringsXml: String): String =
        valueElement.replace(stringsXml) { match ->
            val g = match.groupValues
            if (g[1].isNotEmpty()) g[1] + transformValue(g[2]) + g[3] else g[4] + transformValue(g[5]) + g[6]
        }

    /** One value, bracketed and padded. */
    fun transformValue(value: String): String {
        val out = StringBuilder()
        var letters = 0
        var index = 0
        while (index < value.length) {
            val kept = untouched.matchAt(value, index)
            if (kept != null) {
                out.append(kept.value)
                index += kept.value.length
                continue
            }
            val char = value[index]
            if (char.isLetter()) letters++
            val swap = SWAPS.indexOf(char)
            out.append(if (swap >= 0 && swap % 2 == 0) SWAPS[swap + 1] else char)
            index++
        }
        return "[" + out + "~".repeat(ceil(letters * 0.4).toInt()) + "]"
    }
}
