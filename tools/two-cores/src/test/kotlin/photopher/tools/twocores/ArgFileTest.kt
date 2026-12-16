package photopher.tools.twocores

import kotlin.test.Test
import kotlin.test.assertEquals

class ArgFileTest {
    @Test
    fun `puts each argument in quotes on its own line`() {
        assertEquals(listOf("\"-Xmx1g\"", "\"-cp\"", "\"a b\""), ArgFile.lines(listOf("-Xmx1g", "-cp", "a b")))
    }

    @Test
    fun `doubles backslashes and escapes quotes`() {
        assertEquals(listOf("\"C:\\\\Program Files\\\\x\"", "\"say \\\"hi\\\"\""), ArgFile.lines(listOf("C:\\Program Files\\x", "say \"hi\"")))
    }
}
