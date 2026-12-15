package photopher.media.decode

import org.jetbrains.skia.EncodedImageFormat
import photopher.core.photo.ImageFormat
import photopher.media.TestPictures
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CompletenessCheckTest {
    private val jpeg = TestPictures.redBlueEncoded(64, 64, EncodedImageFormat.JPEG)

    @Test
    fun `a JPEG that ends before its end marker is incomplete`() {
        assertTrue(CompletenessCheck.isComplete(jpeg, ImageFormat.JPEG))
        assertFalse(CompletenessCheck.isComplete(jpeg.copyOf(jpeg.size - 2), ImageFormat.JPEG))
        assertFalse(CompletenessCheck.isComplete(jpeg.copyOf(jpeg.size / 2), ImageFormat.JPEG))
    }

    @Test
    fun `a JPEG with data after its end marker is complete`() {
        assertTrue(CompletenessCheck.isComplete(jpeg + ByteArray(40) { 0x55 }, ImageFormat.JPEG))
    }

    @Test
    fun `a JPEG whose embedded thumbnail ends properly but whose main picture is cut is incomplete`() {
        // A whole little JPEG sits inside an APP1 segment, as camera thumbnails do. Its own end marker
        // must not be taken for the end of the main picture.
        val thumbnail = TestPictures.encoded(8, 8, TestPictures.rgb(0, 255, 0), EncodedImageFormat.JPEG)
        val app1 = ByteArrayOutputStream().apply {
            write(0xFF); write(0xE1)
            val length = thumbnail.size + 2
            write(length shr 8); write(length and 0xFF)
            write(thumbnail)
        }.toByteArray()
        val mainPicture = jpeg.copyOfRange(2, jpeg.size)
        val whole = byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + app1 + mainPicture
        assertTrue(CompletenessCheck.isComplete(whole, ImageFormat.JPEG))
        assertFalse(CompletenessCheck.isComplete(whole.copyOf(whole.size - 10), ImageFormat.JPEG))
    }

    private fun png(): ByteArray = TestPictures.encoded(16, 16, TestPictures.rgb(1, 2, 3), EncodedImageFormat.PNG)

    @Test
    fun `a PNG without IEND is incomplete`() {
        val whole = png()
        assertTrue(CompletenessCheck.isComplete(whole, ImageFormat.PNG))
        // IEND is the last chunk: 4 length + 4 type + 0 data + 4 CRC = 12 bytes.
        assertFalse(CompletenessCheck.isComplete(whole.copyOf(whole.size - 12), ImageFormat.PNG))
    }

    @Test
    fun `a PNG with a chunk running past the end is incomplete`() {
        val whole = png()
        assertFalse(CompletenessCheck.isComplete(whole.copyOf(whole.size - 5), ImageFormat.PNG))
        val signature = whole.copyOf(8)
        val bogusChunk = ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 0xFF.toByte(), 0xFF.toByte())) // claims 65535 bytes of data
            write("IDAT".toByteArray())
            write(ByteArray(10))
            write(CRC32().value.toInt().let { byteArrayOf(0, 0, 0, 0) })
        }.toByteArray()
        assertFalse(CompletenessCheck.isComplete(signature + bogusChunk, ImageFormat.PNG))
    }

    @Test
    fun `a WebP shorter than its RIFF size is incomplete`() {
        val webp = TestPictures.encoded(16, 16, TestPictures.rgb(9, 9, 9), EncodedImageFormat.WEBP)
        assertTrue(CompletenessCheck.isComplete(webp, ImageFormat.WEBP))
        assertFalse(CompletenessCheck.isComplete(webp.copyOf(webp.size - 1), ImageFormat.WEBP))
    }
}
