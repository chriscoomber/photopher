package photopher.media.thumb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import photopher.core.photo.Fingerprint
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoId
import photopher.core.place.LocationKey
import photopher.core.ports.DecodeResult
import photopher.core.ports.DecodeRoute
import photopher.core.ports.RenderResult
import photopher.core.ports.ImageDecoder
import photopher.core.ports.PreviewSource
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredPreview
import photopher.core.ports.TargetSize
import photopher.core.ports.ThumbResult
import photopher.core.ports.ThumbnailStore
import photopher.media.TestPictures
import photopher.media.TestPictures.assertPixelNear
import photopher.media.decode.PictureDecoder
import photopher.media.decode.SkiaPictures
import photopher.media.heif.HeicDecodeResult
import photopher.media.heif.HeicDecoder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PreviewMakerTest {
    private class FakeStore(private val full: Boolean = false) : ThumbnailStore {
        val saved = mutableListOf<StoredPreview>()
        override val stored: SharedFlow<Set<PhotoId>> = MutableSharedFlow()

        override suspend fun put(preview: StoredPreview): SaveResult<Unit> {
            if (full) return SaveResult.DiskFull
            saved += preview
            return SaveResult.Ok(Unit)
        }

        override suspend fun get(id: PhotoId): StoredPreview? = saved.lastOrNull { it.photoId == id }

        override suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit> = SaveResult.Ok(Unit).also { saved += previews }

        override suspend fun remove(ids: Collection<PhotoId>): SaveResult<Unit> = error("unused")

        override suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint> =
            saved.filter { it.photoId in ids }.associate { it.photoId to it.fingerprint }
    }

    private class FixedDecoder(private val result: DecodeResult) : ImageDecoder {
        override suspend fun decode(bytes: ByteArray, orientation: Orientation, target: TargetSize) = result
    }

    private val fingerprint = Fingerprint(1234, 99)
    private val locationKey = LocationKey("drive|folder/name")
    private fun source(bytes: ByteArray = ByteArray(4)) = PreviewSource(PhotoId(7), locationKey, fingerprint, bytes, Orientation.NORMAL)

    private fun maker(decoder: ImageDecoder, store: ThumbnailStore) = PreviewMaker(decoder, store, Dispatchers.Default)

    private fun decodedJpeg(preview: StoredPreview): RgbaPicture =
        Image.makeFromEncoded(preview.jpeg).use { SkiaPictures.toRgba(it) }

    @Test
    fun `stores a 240 by 240 JPEG under the photo's id, location key and fingerprint`() {
        val store = FakeStore()
        val picture = TestPictures.twoColours(480, 240, TestPictures.rgb(255, 0, 0), TestPictures.rgb(255, 0, 0))
        val result = runBlocking { maker(FixedDecoder(DecodeResult.Decoded(picture, DecodeRoute.JPEG_FULL)), store).make(source()) }

        assertEquals(ThumbResult.Made, result)
        val preview = store.saved.single()
        assertEquals(PhotoId(7), preview.photoId)
        assertEquals(locationKey, preview.locationKey)
        assertEquals(fingerprint, preview.fingerprint)
        assertEquals(photopher.core.photo.ImageFormat.JPEG, photopher.core.photo.ImageFormats.detect(preview.jpeg))
        val decoded = decodedJpeg(preview)
        assertEquals(240, decoded.width)
        assertEquals(240, decoded.height)
    }

    @Test
    fun `crops the centre square of the decoded picture`() {
        // 360 x 240: the left and right 60 px are black, the middle 240 px white.
        val rgba = ByteArray(360 * 240 * 4)
        for (y in 0 until 240) for (x in 0 until 360) {
            val value = if (x in 60 until 300) 255 else 0
            val at = (y * 360 + x) * 4
            rgba[at] = value.toByte(); rgba[at + 1] = value.toByte(); rgba[at + 2] = value.toByte(); rgba[at + 3] = 0xFF.toByte()
        }
        val store = FakeStore()
        runBlocking { maker(FixedDecoder(DecodeResult.Decoded(RgbaPicture(360, 240, rgba), DecodeRoute.JPEG_FULL)), store).make(source()) }

        val decoded = decodedJpeg(store.saved.single())
        for ((x, y) in listOf(2 to 2, 237 to 2, 2 to 237, 237 to 237)) assertPixelNear(decoded, x, y, 255, 255, 255, "corner")
    }

    @Test
    fun `stores nothing and reports Damaged when the picture can't be decoded`() {
        val store = FakeStore()
        val result = runBlocking { maker(FixedDecoder(DecodeResult.Damaged), store).make(source()) }
        assertEquals(ThumbResult.Damaged, result)
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun `reports DiskFull when the store is full`() {
        val picture = TestPictures.twoColours(240, 240, TestPictures.rgb(0, 255, 0), TestPictures.rgb(0, 255, 0))
        val result = runBlocking { maker(FixedDecoder(DecodeResult.Decoded(picture, DecodeRoute.JPEG_FULL)), FakeStore(full = true)).make(source()) }
        assertEquals(ThumbResult.DiskFull, result)
    }

    @Test
    fun `makes transparent areas white`() {
        // The real decoder, so the white background is the decoder's work; a fully transparent PNG gives a white preview.
        val transparentPng = org.jetbrains.skia.Surface.makeRasterN32Premul(300, 300).use { surface ->
            surface.canvas.clear(0x00000000)
            surface.makeImageSnapshot().use { checkNotNull(it.encodeToData(EncodedImageFormat.PNG)).bytes }
        }
        val noHeic = object : HeicDecoder {
            override fun decode(bytes: ByteArray, minShortSide: Int?) = HeicDecodeResult.Damaged
            override fun hasHevcDecoder() = false
            override fun hasHevcEncoder() = false
        }
        val store = FakeStore()
        val result = runBlocking { maker(PictureDecoder(noHeic, Dispatchers.Default), store).make(source(transparentPng)) }

        assertIs<ThumbResult.Made>(result)
        val decoded = decodedJpeg(store.saved.single())
        assertPixelNear(decoded, 120, 120, 255, 255, 255, "centre")
        assertPixelNear(decoded, 5, 5, 255, 255, 255, "corner")
    }

    /** A picture with fine noise, so JPEG quality changes its size. */
    private fun noisy(): RgbaPicture {
        val random = java.util.Random(5)
        val rgba = ByteArray(300 * 300 * 4)
        for (i in 0 until 300 * 300) {
            rgba[i * 4] = random.nextInt(256).toByte(); rgba[i * 4 + 1] = random.nextInt(256).toByte()
            rgba[i * 4 + 2] = random.nextInt(256).toByte(); rgba[i * 4 + 3] = 0xFF.toByte()
        }
        return RgbaPicture(300, 300, rgba)
    }

    private fun jpegOf(result: RenderResult): ByteArray = assertIs<RenderResult.Rendered>(result).jpeg

    @Test
    fun `render gives a 240 pixel square JPEG from a decoded picture`() {
        val picture = TestPictures.twoColours(480, 240, red, blue)
        val jpeg = jpegOf(runBlocking { maker(FixedDecoder(DecodeResult.Damaged), FakeStore()).render(picture) })
        val decoded = Image.makeFromEncoded(jpeg).use { SkiaPictures.toRgba(it) }
        assertEquals(240, decoded.width)
        assertEquals(240, decoded.height)
    }

    @Test
    fun `render stores nothing`() {
        val store = FakeStore()
        runBlocking { maker(FixedDecoder(DecodeResult.Damaged), store).render(TestPictures.twoColours(240, 240, red, blue)) }
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun `a lower quality gives a smaller preview of a textured picture`() {
        val maker = maker(FixedDecoder(DecodeResult.Damaged), FakeStore())
        val high = jpegOf(runBlocking { maker.renderAtQuality(noisy(), 95) })
        val low = jpegOf(runBlocking { maker.renderAtQuality(noisy(), 70) })
        assertTrue(low.size < high.size, "70 gave ${low.size} bytes, 95 gave ${high.size}")
    }

    @Test
    fun `make stores exactly what render gives for the same decoded picture`() {
        val picture = noisy()
        val store = FakeStore()
        val maker = maker(FixedDecoder(DecodeResult.Decoded(picture, DecodeRoute.JPEG_FULL)), store)
        runBlocking { maker.make(source()) }
        assertContentEquals(jpegOf(runBlocking { maker.render(picture) }), store.saved.single().jpeg)
    }

    @Test
    fun `a quality outside 1 to 100 is refused`() {
        val maker = maker(FixedDecoder(DecodeResult.Damaged), FakeStore())
        val picture = TestPictures.twoColours(240, 240, red, blue)
        assertFailsWith<IllegalArgumentException> { runBlocking { maker.renderAtQuality(picture, 0) } }
        assertFailsWith<IllegalArgumentException> { runBlocking { maker.renderAtQuality(picture, 101) } }
    }

    private val red = TestPictures.rgb(255, 0, 0)
    private val blue = TestPictures.rgb(0, 0, 255)
}
