package photopher.app.skeleton

import photopher.core.photo.Camera
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CameraLabelTest {
    @Test
    fun `joins make and model`() {
        assertEquals("Photopher Fixture One", cameraLabel(Camera("Photopher", "Fixture One")))
    }

    @Test
    fun `shows only the model when it already starts with the make, ignoring case`() {
        assertEquals("CANON EOS 5D", cameraLabel(Camera("Canon", "CANON EOS 5D")))
    }

    @Test
    fun `shows whichever one is recorded`() {
        assertEquals("Canon", cameraLabel(Camera("Canon", null)))
        assertEquals("EOS 5D", cameraLabel(Camera(null, "EOS 5D")))
    }

    @Test
    fun `shows nothing when neither is recorded`() {
        assertNull(cameraLabel(Camera.NOT_RECORDED))
    }
}
