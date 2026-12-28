package photopher.media.decode

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Color
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import photopher.core.ports.MetadataResult
import photopher.core.ports.SeeThroughLook
import photopher.media.metadata.ExifMetadataReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PixelSeeThroughCheckTest {
    private val check = PixelSeeThroughCheck(Dispatchers.Default)

    private fun look(bytes: ByteArray): SeeThroughLook = runBlocking { check.look(bytes) }

    /** 100 x 80 with a transparency channel, all of it at [ground] but for one pixel at [corner] in the last corner. */
    private fun picture(ground: Int, corner: Int = ground, format: EncodedImageFormat = EncodedImageFormat.PNG): ByteArray =
        Surface.makeRaster(ImageInfo(100, 80, ColorType.N32, ColorAlphaType.PREMUL)).use { surface ->
            surface.canvas.clear(Color.makeARGB(ground, 90, 140, 60))
            if (corner != ground) {
                Paint().use { paint ->
                    paint.blendMode = org.jetbrains.skia.BlendMode.SRC
                    paint.color = Color.makeARGB(corner, 90, 140, 60)
                    surface.canvas.drawRect(Rect.makeXYWH(99f, 79f, 1f, 1f), paint)
                }
            }
            surface.makeImageSnapshot().use { checkNotNull(it.encodeToData(format, 90)).bytes }
        }

    private fun little(size: Int) = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
    private fun threeBytes(value: Int) = byteArrayOf(value.toByte(), (value shr 8).toByte(), (value shr 16).toByte())
    private fun chunk(type: String, data: ByteArray) =
        type.toByteArray() + little(4).putInt(data.size).array() + data + ByteArray(data.size % 2)

    /** An extended WebP of 100 x 80 whose header has [flags], holding [chunks]. */
    private fun extendedWebp(flags: Int, chunks: ByteArray): ByteArray {
        val header = chunk("VP8X", little(4).putInt(flags).array() + threeBytes(99) + threeBytes(79))
        val body = "WEBP".toByteArray() + header + chunks
        return "RIFF".toByteArray() + little(4).putInt(body.size).array() + body
    }

    private fun saysItMayBeSeeThrough(bytes: ByteArray): Boolean =
        assertIs<MetadataResult.Read>(runBlocking { ExifMetadataReader(Dispatchers.Default).read(bytes) }).signs.hasTransparency

    @Test
    fun `a picture with a transparency channel and only solid pixels is solid`() {
        val bytes = picture(ground = 255)
        assertTrue(saysItMayBeSeeThrough(bytes))
        assertEquals(SeeThroughLook.SOLID, look(bytes))
    }

    @ParameterizedTest
    @EnumSource(EncodedImageFormat::class, names = ["PNG", "WEBP"])
    fun `a picture with see-through parts is see-through`(format: EncodedImageFormat) {
        assertEquals(SeeThroughLook.SEE_THROUGH, look(picture(ground = 0, corner = 255, format)))
        assertEquals(SeeThroughLook.SEE_THROUGH, look(picture(ground = 255, corner = 0, format)), "one pixel, the last")
    }

    @ParameterizedTest
    @CsvSource("254,SOLID", "128,SOLID", "127,SEE_THROUGH", "0,SEE_THROUGH")
    fun `a pixel counts as see-through only when it is more see-through than solid, so softened edges don't`(alpha: Int, expected: SeeThroughLook) {
        assertEquals(expected, look(picture(ground = 255, corner = alpha)))
    }

    @Test
    fun `a WebP whose header allows see-through parts but has none is solid`() {
        val solid = Surface.makeRaster(ImageInfo(100, 80, ColorType.N32, ColorAlphaType.OPAQUE)).use { surface ->
            surface.canvas.clear(Color.makeRGB(90, 140, 60))
            surface.makeImageSnapshot().use { checkNotNull(it.encodeToData(EncodedImageFormat.WEBP, 90)).bytes }
        }
        val flagged = extendedWebp(flags = 0x10, solid.copyOfRange(12, solid.size))
        assertTrue(saysItMayBeSeeThrough(flagged))
        assertEquals(SeeThroughLook.SOLID, look(flagged))
    }

    @Test
    fun `an animated sticker is judged by its first frame`() {
        // The still picture's own chunks (after its 12 + 18 byte headers) become the one frame.
        val still = picture(ground = 0, corner = 255, EncodedImageFormat.WEBP)
        val frame = threeBytes(0) + threeBytes(0) + threeBytes(99) + threeBytes(79) + threeBytes(100) + byteArrayOf(0) + still.copyOfRange(30, still.size)
        val animated = extendedWebp(flags = 0x12, chunk("ANIM", ByteArray(6)) + chunk("ANMF", frame))
        assertTrue(saysItMayBeSeeThrough(animated))
        assertEquals(SeeThroughLook.SEE_THROUGH, look(animated))
    }

    @Test
    fun `bytes that are cut off, damaged or no picture are unreadable`() {
        val whole = picture(ground = 0)
        assertEquals(SeeThroughLook.UNREADABLE, look(whole.copyOf(whole.size - 20)))
        assertEquals(SeeThroughLook.UNREADABLE, look(ByteArray(40) { it.toByte() }))
        assertEquals(SeeThroughLook.UNREADABLE, look(ByteArray(0)))
    }
}
