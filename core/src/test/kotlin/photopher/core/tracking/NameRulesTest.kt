package photopher.core.tracking

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class NameRulesTest {
    @Test
    fun `the name key drops spaces at both ends`() {
        assertEquals(NameRules.nameKey("holiday"), NameRules.nameKey("  Holiday \t"))
    }

    @Test
    fun `the name key ignores capitals`() {
        assertEquals(NameRules.nameKey("my photos"), NameRules.nameKey("My PHOTOS"))
    }

    @Test
    fun `the name key treats sharp s and double s as the same`() {
        assertEquals(NameRules.nameKey("STRASSE"), NameRules.nameKey("Stra\u00DFe"))
    }

    @Test
    fun `the name key keeps inner spaces`() {
        assertNotEquals(NameRules.nameKey("my photos"), NameRules.nameKey("myphotos"))
        assertNotEquals(NameRules.nameKey("my photos"), NameRules.nameKey("my  photos"))
    }

    @Test
    fun `fitting cuts a name to forty letters`() {
        assertEquals(40, NameRules.MAX_LENGTH)
        val fitted = NameRules.fit("a".repeat(55))
        assertEquals("a".repeat(40), fitted)
    }

    @Test
    fun `fitting leaves a short name alone`() {
        assertEquals("Holiday 2020", NameRules.fit("Holiday 2020"))
    }

    @Test
    fun `fitting never splits a letter made of two characters`() {
        val faces = "\uD83D\uDE00".repeat(45) // each one is two UTF-16 characters
        val fitted = NameRules.fit(faces)
        assertEquals(40, fitted.codePointCount(0, fitted.length))
        assertEquals("\uD83D\uDE00".repeat(40), fitted)
    }

    @Test
    fun `fitting drops spaces at both ends before cutting`() {
        val fitted = NameRules.fit("   " + "b".repeat(38) + "   ")
        assertEquals("b".repeat(38), fitted)
    }
}
