package photopher.media.metadata

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CameraTextTest {
    @Test
    fun `trims spaces and NULs`() {
        assertEquals("Photopher", CameraText.clean("  Photopher \u0000\u0000"))
    }

    @Test
    fun `reads a blank value as not recorded`() {
        assertNull(CameraText.clean("   \u0000 "))
        assertNull(CameraText.clean(""))
        assertNull(CameraText.clean(null))
    }
}
