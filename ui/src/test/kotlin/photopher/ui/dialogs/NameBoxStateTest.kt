package photopher.ui.dialogs

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import photopher.core.tracking.NameRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NameBoxStateTest {
    private fun state(name: String = "Holidays", others: List<String> = listOf("Pictures", "Photos")) =
        NameBoxState(name) { NameRules.checkFolderName(it, others) }

    private fun NameBoxState.type(text: String) = edit(TextFieldValue(text, TextRange(text.length)))

    @Test
    fun `opens with the filled-in name, all of it selected, so typing replaces it`() {
        val s = state()
        assertEquals(TextFieldValue("Holidays", TextRange(0, 8)), s.field)
    }

    @Test
    fun `an ordinary name gives no reason line and can be added`() {
        val s = state()
        assertNull(s.reason)
        assertTrue(s.canConfirm)
    }

    @Test
    fun `an empty box gives the plain empty reason and can't be added`() {
        val s = state()
        s.type("")
        assertEquals(NameReason.Empty, s.reason)
        assertFalse(s.canConfirm)
    }

    @Test
    fun `only spaces count as empty`() {
        val s = state()
        s.type("   ")
        assertEquals(NameReason.Empty, s.reason)
    }

    @Test
    fun `a name already used, ignoring capitals and end spaces, gives the problem reason with that folder's name and can't be added`() {
        val s = state()
        s.type(" photos ")
        assertEquals(NameReason.Taken("Photos"), s.reason)
        assertFalse(s.canConfirm)
    }

    @Test
    fun `a filled-in name already used shows the problem as soon as the dialog opens`() {
        val s = state(name = "Pictures")
        assertEquals(NameReason.Taken("Pictures"), s.reason)
    }

    @Test
    fun `at forty letters the plain limit reason shows and the name can still be added`() {
        val s = state()
        s.type("a".repeat(40))
        assertEquals(NameReason.AtLimit, s.reason)
        assertTrue(s.canConfirm)
    }

    @Test
    fun `a longer paste is cut to forty letters, with the cursor kept inside the text`() {
        val s = state()
        s.edit(TextFieldValue("b".repeat(55), TextRange(55)))
        assertEquals("b".repeat(40), s.field.text)
        assertEquals(TextRange(40), s.field.selection)
    }

    @Test
    fun `letters made of two characters count as one`() {
        val s = state()
        val smile = "\uD83D\uDE00"
        s.type(smile.repeat(41))
        assertEquals(smile.repeat(40), s.field.text)
    }

    @Test
    fun `the name given drops its end spaces`() {
        val s = state()
        s.type("  Summer 2020 ")
        assertEquals("Summer 2020", s.confirmedName())
    }

    @Test
    fun `there is no name to give while it can't be added`() {
        val s = state()
        s.type("PICTURES")
        assertNull(s.confirmedName())
    }

    @Test
    fun `an album's box opens empty and refuses another album's name`() {
        val s = NameBoxState("") { NameRules.checkAlbumName(it, listOf("Holiday")) }
        assertFalse(s.canConfirm)
        s.type("holiday ")
        assertEquals(NameReason.Taken("Holiday"), s.reason)
        s.type("Holiday 2")
        assertEquals("Holiday 2", s.confirmedName())
    }
}
