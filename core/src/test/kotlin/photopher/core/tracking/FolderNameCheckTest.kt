package photopher.core.tracking

import kotlin.test.Test
import kotlin.test.assertEquals

class FolderNameCheckTest {
    @Test
    fun `an ordinary name can be used, with its end spaces dropped`() {
        assertEquals(NameCheck.Ok("Holidays", atLimit = false), NameRules.checkFolderName("  Holidays ", listOf("Pictures")))
    }

    @Test
    fun `an empty box cannot be used`() {
        assertEquals(NameCheck.Empty, NameRules.checkFolderName("", emptyList()))
    }

    @Test
    fun `a box holding only spaces counts as empty`() {
        assertEquals(NameCheck.Empty, NameRules.checkFolderName(" \t  ", emptyList()))
    }

    @Test
    fun `a name another folder has is taken, ignoring capitals and end spaces`() {
        assertEquals(NameCheck.Taken("Holidays"), NameRules.checkFolderName(" holidays ", listOf("Pictures", "Holidays")))
    }

    @Test
    fun `a taken name says the other folder's name as it is written`() {
        assertEquals(NameCheck.Taken("PHOTOS"), NameRules.checkFolderName("Photos", listOf("PHOTOS")))
    }

    @Test
    fun `a name that differs only inside is not taken`() {
        assertEquals(NameCheck.Ok("My  photos", atLimit = false), NameRules.checkFolderName("My  photos", listOf("My photos")))
    }

    @Test
    fun `a box holding forty letters can still be used and says it is at the limit`() {
        val forty = "a".repeat(40)
        assertEquals(NameCheck.Ok(forty, atLimit = true), NameRules.checkFolderName(forty, emptyList()))
    }

    @Test
    fun `thirty nine letters are not at the limit`() {
        assertEquals(NameCheck.Ok("a".repeat(39), atLimit = false), NameRules.checkFolderName("a".repeat(39), emptyList()))
    }

    @Test
    fun `letters outside the basic plane count as one letter each`() {
        val forty = "\uD83D\uDCF7".repeat(40)
        assertEquals(NameCheck.Ok(forty, atLimit = true), NameRules.checkFolderName(forty, emptyList()))
    }

    @Test
    fun `a taken name at forty letters is reported as taken`() {
        val forty = "b".repeat(40)
        assertEquals(NameCheck.Taken(forty), NameRules.checkFolderName(forty, listOf(forty)))
    }

    @Test
    fun `the box keeps only the first forty letters of a longer paste, spaces included`() {
        assertEquals(" " + "c".repeat(39), NameRules.cutToLimit(" " + "c".repeat(50)))
    }

    @Test
    fun `the box keeps a short text as it is`() {
        assertEquals(" Holidays ", NameRules.cutToLimit(" Holidays "))
    }

    @Test
    fun `the box never splits a letter outside the basic plane`() {
        val text = "d".repeat(39) + "\uD83D\uDCF7" + "e"
        assertEquals("d".repeat(39) + "\uD83D\uDCF7", NameRules.cutToLimit(text))
    }
}
