package photopher.tools.texture

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PhotoTextureTest {
    private fun pixels(image: Image): ByteArray = Bitmap().use { bitmap ->
        bitmap.allocPixels(image.imageInfo)
        check(image.readPixels(bitmap))
        checkNotNull(bitmap.readPixels(image.imageInfo, image.width * 4, 0, 0))
    }

    @Test
    fun `the same seed draws the same pixels`() {
        val first = PhotoTexture.draw(320, 240, 5).use { pixels(it) }
        val second = PhotoTexture.draw(320, 240, 5).use { pixels(it) }
        assertContentEquals(first, second)
    }

    @Test
    fun `different seeds draw different pixels`() {
        val first = PhotoTexture.draw(320, 240, 5).use { pixels(it) }
        val second = PhotoTexture.draw(320, 240, 6).use { pixels(it) }
        assertFalse(first.contentEquals(second))
    }

    @Test
    fun `the picture has the size asked for`() {
        PhotoTexture.draw(321, 123, 1).use {
            assertEquals(321, it.width)
            assertEquals(123, it.height)
        }
    }
}
