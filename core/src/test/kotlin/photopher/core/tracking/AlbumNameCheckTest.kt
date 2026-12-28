package photopher.core.tracking

import kotlin.test.Test
import kotlin.test.assertEquals

class AlbumNameCheckTest {
    @Test
    fun `an ordinary name can be used, with its end spaces dropped`() {
        assertEquals(NameCheck.Ok("Holiday", atLimit = false), NameRules.checkAlbumName(" Holiday  ", listOf("Pets")))
    }

    @Test
    fun `an empty box, or one holding only spaces, cannot be used`() {
        for (text in listOf("", "   ", "\t ")) assertEquals(NameCheck.Empty, NameRules.checkAlbumName(text, emptyList()))
    }

    @Test
    fun `a name another album has is taken, ignoring capitals and end spaces, and said as it is written`() {
        assertEquals(NameCheck.Taken("Holiday"), NameRules.checkAlbumName(" hOLIDAY ", listOf("Pets", "Holiday")))
    }

    @Test
    fun `a box holding forty letters can still be used and says it is at the limit`() {
        val forty = "a".repeat(40)
        assertEquals(NameCheck.Ok(forty, atLimit = true), NameRules.checkAlbumName(forty, emptyList()))
    }
}
