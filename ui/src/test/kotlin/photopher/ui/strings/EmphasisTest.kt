package photopher.ui.strings

import androidx.compose.ui.text.font.FontWeight
import kotlin.test.Test
import kotlin.test.assertEquals

class EmphasisTest {
    @Test
    fun `fills the numbered places with the words given`() {
        val text = Emphasis.fill("Finished looking in %1\$s. %2\$s photos found.", Emphasis.name("Holidays"), Emphasis.plain("340"))
        assertEquals("Finished looking in Holidays. 340 photos found.", text.text)
    }

    @Test
    fun `names are set in semibold and nothing else is`() {
        val text = Emphasis.fill("%2\$s has been added, inside %1\$s.", Emphasis.name("Pictures"), Emphasis.name("Holidays"))
        val bold = text.spanStyles.filter { it.item.fontWeight == FontWeight.SemiBold }.map { text.text.substring(it.start, it.end) }
        assertEquals(listOf("Holidays", "Pictures"), bold)
    }

    @Test
    fun `plain words get no style`() {
        val text = Emphasis.fill("%1\$s photos", Emphasis.plain("3"))
        assertEquals(emptyList(), text.spanStyles)
    }

    @Test
    fun `a name with a percent sign or dollar is put in as written`() {
        val text = Emphasis.fill("in %1\$s.", Emphasis.name("100% \$1\$s"))
        assertEquals("in 100% \$1\$s.", text.text)
    }

    @Test
    fun `text with no places is kept as it is`() {
        assertEquals("OK", Emphasis.fill("OK").text)
    }

    @Test
    fun `a list of names is joined as its templates say, with only the names in semibold`() {
        fun joined(vararg names: String) = Emphasis.names(names.toList(), between = "%1\$s, %2\$s", last = "%1\$s and %2\$s")
        assertEquals(listOf("A", "A and B", "A, B and C%1\$s"), listOf(joined("A"), joined("A", "B"), joined("A", "B", "C%1\$s")).map { it.text.text })
        val sentence = Emphasis.fill("Photos in %1\$s will stay.", joined("Holidays", "Scans"))
        assertEquals("Photos in Holidays and Scans will stay.", sentence.text)
        assertEquals(listOf("Holidays", "Scans"), sentence.spanStyles.map { sentence.text.substring(it.start, it.end) })
    }
}
