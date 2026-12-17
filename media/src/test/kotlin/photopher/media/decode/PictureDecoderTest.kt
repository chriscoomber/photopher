package photopher.media.decode

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import photopher.core.photo.Orientation
import photopher.core.ports.DecodeResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.TargetSize
import photopher.media.TestPictures
import photopher.media.TestPictures.assertPixelNear
import photopher.media.heif.HeicDecodeResult
import photopher.media.heif.HeicDecoder
import photopher.media.heif.HeicSource
import photopher.core.ports.DecodeRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PictureDecoderTest {
    /** A HEIC decoder that returns [result] and remembers what it was asked. */
    private class FakeHeicDecoder(private val result: HeicDecodeResult) : HeicDecoder {
        var calls = 0
        var lastMinShortSide: Int? = null

        override fun decode(bytes: ByteArray, minShortSide: Int?): HeicDecodeResult {
            calls++
            lastMinShortSide = minShortSide
            return result
        }

        override fun hasHevcDecoder() = true
        override fun hasHevcEncoder() = false
    }

    // Twelve bytes are enough to be recognised as HEIC: a box size, "ftyp" and the brand "heic".
    private val heicBytes = byteArrayOf(0, 0, 0, 24) + "ftypheic".toByteArray() + ByteArray(16)

    private val red = TestPictures.rgb(255, 0, 0)
    private val blue = TestPictures.rgb(0, 0, 255)
    private val cover240 = TargetSize.Cover(240)

    private fun decoder(heic: HeicDecoder = FakeHeicDecoder(HeicDecodeResult.Damaged)) = PictureDecoder(heic, Dispatchers.Default)

    private fun decode(decoder: PictureDecoder, bytes: ByteArray, orientation: Orientation = Orientation.NORMAL): DecodeResult =
        runBlocking { decoder.decode(bytes, orientation, cover240) }

    private fun picture(result: DecodeResult): RgbaPicture = assertIs<DecodeResult.Decoded>(result).picture

    @Test
    fun `ignores the recorded orientation for a HEIC`() {
        val landscape = TestPictures.twoColours(600, 300, red, blue)
        val heic = FakeHeicDecoder(HeicDecodeResult.Decoded(landscape, HeicSource.PRIMARY))
        val result = picture(decode(decoder(heic), heicBytes, Orientation.ROTATE_90_CW))
        assertEquals(480, result.width)
        assertEquals(240, result.height)
        assertPixelNear(result, 60, 120, 255, 0, 0, "left")
        assertPixelNear(result, 420, 120, 0, 0, 255, "right")
    }

    @Test
    fun `returns a picture of the cover size as packed RGBA`() {
        val jpeg = TestPictures.encoded(1000, 500, red, EncodedImageFormat.JPEG)
        val result = picture(decode(decoder(), jpeg))
        assertEquals(480, result.width)
        assertEquals(240, result.height)
        assertEquals(4 * result.width * result.height, result.rgba.size)
    }

    @Test
    fun `asks the HEIC decoder for thumbnails that cover the target edge`() {
        val heic = FakeHeicDecoder(HeicDecodeResult.Decoded(TestPictures.twoColours(320, 240, red, blue), HeicSource.THUMBNAIL))
        decode(decoder(heic), heicBytes)
        assertEquals(1, heic.calls)
        assertEquals(240, heic.lastMinShortSide)
    }

    @Test
    fun `applies the recorded orientation for a JPEG`() {
        // Stored: red left, blue right. Orientation 6 turns it a quarter clockwise, so red ends up on top.
        val jpeg = TestPictures.redBlueEncoded(100, 50, EncodedImageFormat.JPEG, quality = 100)
        val result = picture(decode(decoder(), jpeg, Orientation.ROTATE_90_CW))
        assertEquals(240, result.width)
        assertEquals(480, result.height)
        assertPixelNear(result, 120, 60, 255, 0, 0, "top")
        assertPixelNear(result, 120, 420, 0, 0, 255, "bottom")
    }

    @Test
    fun `gives Damaged for bytes of no known format without calling any decoder`() {
        val heic = FakeHeicDecoder(HeicDecodeResult.Decoded(TestPictures.twoColours(10, 10, red, blue), HeicSource.PRIMARY))
        assertEquals(DecodeResult.Damaged, decode(decoder(heic), ByteArray(100) { 7 }))
        assertEquals(0, heic.calls)
    }

    @Test
    fun `gives Damaged when the HEIC decoder does`() {
        assertEquals(DecodeResult.Damaged, decode(decoder(FakeHeicDecoder(HeicDecodeResult.Damaged)), heicBytes))
    }

    @Test
    fun `gives Damaged for a cut-off JPEG`() {
        val jpeg = TestPictures.redBlueEncoded(100, 50, EncodedImageFormat.JPEG)
        assertTrue(decode(decoder(), jpeg.copyOf(jpeg.size / 2)) is DecodeResult.Damaged)
    }

    @Test
    fun `a HEIC decoded from its thumbnail says so`() {
        val heic = FakeHeicDecoder(HeicDecodeResult.Decoded(TestPictures.twoColours(320, 240, red, blue), HeicSource.THUMBNAIL))
        assertEquals(DecodeRoute.HEIC_THUMBNAIL, assertIs<DecodeResult.Decoded>(decode(decoder(heic), heicBytes)).route)
    }

    @Test
    fun `a HEIC decoded from its primary image says so`() {
        val heic = FakeHeicDecoder(HeicDecodeResult.Decoded(TestPictures.twoColours(640, 480, red, blue), HeicSource.PRIMARY))
        assertEquals(DecodeRoute.HEIC_PRIMARY, assertIs<DecodeResult.Decoded>(decode(decoder(heic), heicBytes)).route)
    }

    @Test
    fun `a fit-within target never scales a small picture up`() {
        val heic = FakeHeicDecoder(HeicDecodeResult.Decoded(TestPictures.twoColours(320, 240, red, blue), HeicSource.PRIMARY))
        val result = runBlocking { decoder(heic).decode(heicBytes, Orientation.NORMAL, TargetSize.FitWithin(1920, 1080)) }
        val decoded = picture(result)
        assertEquals(320, decoded.width)
        assertEquals(240, decoded.height)
        assertEquals(null, heic.lastMinShortSide)
    }

    @Test
    fun `an at-most-pixels target scales a large picture down to that many pixels at most`() {
        val heic = FakeHeicDecoder(HeicDecodeResult.Decoded(TestPictures.twoColours(400, 300, red, blue), HeicSource.PRIMARY))
        val decoded = picture(runBlocking { decoder(heic).decode(heicBytes, Orientation.NORMAL, TargetSize.AtMostPixels(30_000)) })
        assertEquals(200, decoded.width)
        assertEquals(150, decoded.height)
        assertEquals(null, heic.lastMinShortSide, "a copy is made from the full picture, never a thumbnail")
    }

    @Test
    fun `an at-most-pixels target applies the recorded orientation of a JPEG`() {
        val landscape = TestPictures.redBlueEncoded(400, 200, EncodedImageFormat.JPEG)
        val decoded = picture(runBlocking { decoder().decode(landscape, Orientation.ROTATE_90_CW, TargetSize.AtMostPixels(1_000_000)) })
        assertEquals(200, decoded.width)
        assertEquals(400, decoded.height)
    }
}

