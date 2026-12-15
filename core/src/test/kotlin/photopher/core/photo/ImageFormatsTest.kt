package photopher.core.photo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImageFormatsTest {
    private fun ascii(text: String) = text.toByteArray(Charsets.ISO_8859_1)

    private fun ftyp(major: String, vararg compatible: String): ByteArray {
        val body = ascii("ftyp") + ascii(major) + ByteArray(4) + compatible.flatMap { ascii(it).toList() }
        val size = body.size + 4
        return byteArrayOf(0, 0, 0, size.toByte()) + body + ByteArray(8)
    }

    @Test
    fun `recognises a JPEG by its first bytes`() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) + ByteArray(12)
        assertEquals(ImageFormat.JPEG, ImageFormats.detect(bytes))
    }

    @Test
    fun `recognises a PNG by its signature`() {
        val bytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + ByteArray(8)
        assertEquals(ImageFormat.PNG, ImageFormats.detect(bytes))
    }

    @Test
    fun `recognises a WebP by its RIFF and WEBP marks`() {
        val bytes = ascii("RIFF") + ByteArray(4) + ascii("WEBP") + ByteArray(4)
        assertEquals(ImageFormat.WEBP, ImageFormats.detect(bytes))
    }

    @Test
    fun `recognises a HEIC by its ftyp brands`() {
        assertEquals(ImageFormat.HEIC, ImageFormats.detect(ftyp("heic", "mif1")))
        assertEquals(ImageFormat.HEIC, ImageFormats.detect(ftyp("mif1", "miaf", "heix")))
    }

    @Test
    fun `does not take an AVIF for a HEIC`() {
        assertNull(ImageFormats.detect(ftyp("avif", "mif1", "miaf")))
        assertNull(ImageFormats.detect(ftyp("mif1")))
    }

    @Test
    fun `returns no format for random bytes`() {
        assertNull(ImageFormats.detect(ByteArray(64) { (it * 7 + 3).toByte() }))
    }

    @Test
    fun `returns no format for fewer than twelve bytes`() {
        assertNull(ImageFormats.detect(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())))
    }
}
