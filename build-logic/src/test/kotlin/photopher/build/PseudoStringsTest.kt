package photopher.build

import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PseudoStringsTest {
    @Test
    fun `wraps the value in square brackets`() {
        val value = PseudoStrings.transformValue("Hi")
        assertTrue(value.startsWith("[") && value.endsWith("]"), value)
    }

    @Test
    fun `swaps the letters for accented forms and keeps the capitals' case`() {
        assertEquals("[áéíóúçñ~~~]", PseudoStrings.transformValue("aeioucn"))
        assertEquals("[ÁÉÍÓÚÇÑ~~~]", PseudoStrings.transformValue("AEIOUCN"))
    }

    @Test
    fun `leaves other letters, digits and punctuation alone`() {
        assertEquals("[xyz 12, 3!~~]", PseudoStrings.transformValue("xyz 12, 3!"))
    }

    @Test
    fun `appends tildes for forty percent of the letters, rounded up`() {
        for (letters in 1..12) {
            val value = PseudoStrings.transformValue("x".repeat(letters))
            assertEquals(ceil(letters * 0.4).toInt(), value.count { it == '~' }, "for $letters letters")
        }
    }

    @Test
    fun `counts letters only, not spaces digits or placeholders`() {
        // Two letters: one tilde. The spaces, the digits and the placeholder add none.
        assertEquals("[x  12 %1${'$'}s y~]", PseudoStrings.transformValue("x  12 %1${'$'}s y"))
    }

    @Test
    fun `leaves placeholders unchanged`() {
        val value = PseudoStrings.transformValue("%1${'$'}s of about %2${'$'}s, %d and %s")
        assertTrue(value.contains("%1${'$'}s") && value.contains("%2${'$'}s") && value.contains("%d") && value.contains("%s"), value)
        assertTrue(value.contains("óf ábóút"), value)
    }

    @Test
    fun `leaves xml entities and backslash escapes unchanged`() {
        val value = PseudoStrings.transformValue("it&#39;s a don\\'t")
        assertTrue(value.contains("&#39;"), value)
        assertTrue(value.contains("\\'"), value)
    }

    @Test
    fun `transforms every string and plural item of a resource file and keeps the rest`() {
        val source = """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="one">Hello</string>
                <plurals name="photos">
                    <item quantity="one">%1${'$'}s photo</item>
                    <item quantity="other">%1${'$'}s photos</item>
                </plurals>
            </resources>
        """.trimIndent()
        val result = PseudoStrings.transformFile(source)
        assertTrue(result.contains("""<string name="one">[Hélló~~]</string>"""), result)
        assertTrue(result.contains("""<item quantity="one">[%1${'$'}s phótó~~]</item>"""), result)
        assertTrue(result.contains("""<item quantity="other">[%1${'$'}s phótós~~~]</item>"""), result)
        assertTrue(result.startsWith("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>"), result)
        assertTrue(result.trimEnd().endsWith("</resources>"), result)
    }
}
