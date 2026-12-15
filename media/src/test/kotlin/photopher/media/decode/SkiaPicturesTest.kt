package photopher.media.decode

import photopher.core.ports.RgbaPicture
import kotlin.test.Test
import kotlin.test.assertEquals

class SkiaPicturesTest {
    @Test
    fun `converts an RGBA picture to a Skia image and back unchanged`() {
        // Distinct values in every channel catch swapped channels; every pixel is opaque, so premultiplying cannot change them.
        val rgba = ByteArray(3 * 2 * 4) { (it * 9 + 3).toByte() }
        rgba[3] = 0xFF.toByte()
        rgba[7] = 0xFF.toByte()
        rgba[11] = 0xFF.toByte()
        rgba[15] = 0xFF.toByte()
        rgba[19] = 0xFF.toByte()
        rgba[23] = 0xFF.toByte()
        val picture = RgbaPicture(3, 2, rgba)
        val back = SkiaPictures.toImage(picture).use { SkiaPictures.toRgba(it) }
        assertEquals(picture, back)
    }
}
