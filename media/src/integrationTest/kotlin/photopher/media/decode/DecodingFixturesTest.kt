package photopher.media.decode

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.photo.Orientation
import photopher.core.ports.DecodeResult
import photopher.core.ports.MetadataResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredPreview
import photopher.core.ports.TargetSize
import photopher.core.ports.ThumbnailStore
import photopher.core.ports.PreviewSource
import photopher.core.ports.ThumbResult
import photopher.core.photo.Fingerprint
import photopher.core.photo.PhotoId
import photopher.core.place.LocationKey
import photopher.media.Fixtures
import photopher.media.RealHeif
import photopher.media.TestPictures.assertPixelNear
import photopher.media.cpu
import photopher.media.heif.HeicDecodeResult
import photopher.media.heif.HeifLoadResult
import photopher.media.heif.LibheifLoader
import photopher.media.metadata.ExifMetadataReader
import photopher.media.thumb.PreviewMaker
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class DecodingFixturesTest {
    private val decoder = PictureDecoder(RealHeif.decoder, cpu)
    private val metadata = ExifMetadataReader(cpu)

    private fun decode(path: String, orientation: Orientation = Orientation.NORMAL): DecodeResult =
        runBlocking { decoder.decode(Fixtures.bytes(path), orientation, TargetSize.Cover(240)) }

    private fun decoded(path: String, orientation: Orientation = Orientation.NORMAL): RgbaPicture =
        assertIs<DecodeResult.Decoded>(decode(path, orientation)).picture

    /** The upright quadrant pattern at cover size 480 x 240: red, green, blue, yellow clockwise from top-left... in reading order. */
    private fun assertQuadrants(picture: RgbaPicture, what: String) {
        assertEquals(480, picture.width, "$what width")
        assertEquals(240, picture.height, "$what height")
        assertPixelNear(picture, 60, 60, 255, 0, 0, "$what top-left")
        assertPixelNear(picture, 420, 60, 0, 255, 0, "$what top-right")
        assertPixelNear(picture, 60, 180, 0, 0, 255, "$what bottom-left")
        assertPixelNear(picture, 420, 180, 255, 255, 0, "$what bottom-right")
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "formats/pattern-lower.jpg", "formats/pattern-upper.JPG", "formats/pattern-lower.png", "formats/pattern-upper.PNG",
            "formats/pattern-lower.webp", "formats/pattern-upper.WEBP", "formats/pattern-lower.heic", "formats/pattern-upper.HEIC",
        ],
    )
    fun `decodes every format fixture whatever the case of its extension`(path: String) {
        assertQuadrants(decoded(path), path)
    }

    @Test
    fun `decodes a PNG named as a JPEG`() {
        assertQuadrants(decoded("formats/png-named-as.jpg"), "png-named-as.jpg")
    }

    @ParameterizedTest
    @ValueSource(ints = [1, 2, 3, 4, 5, 6, 7, 8])
    fun `turns each of the eight EXIF orientations the right way up`(code: Int) {
        val path = "orientation/orientation-$code.jpg"
        val read = assertIs<MetadataResult.Read>(runBlocking { metadata.read(Fixtures.bytes(path)) })
        assertEquals(Orientation.fromExifCode(code), read.details.orientation)
        assertQuadrants(decoded(path, read.details.orientation), path)
    }

    @Test
    fun `applies a HEIC's container rotation exactly once`() {
        // ROTATE_90_CW is passed explicitly, as the Exif block of the file says; it must still be ignored for HEIC.
        assertQuadrants(decoded("orientation/heic-container-rotation.heic", Orientation.ROTATE_90_CW), "container rotation")
    }

    @Test
    fun `uses a HEIC's embedded thumbnail when it covers the preview size`() {
        val result = assertIs<HeicDecodeResult.Decoded>(RealHeif.decoder.decode(Fixtures.bytes("heic/with-thumbnail.heic"), 240))
        assertEquals(320, result.pixels.width)
        assertEquals(240, result.pixels.height)
    }

    @Test
    fun `decodes a HEIC's primary image when no size is asked for`() {
        val result = assertIs<HeicDecodeResult.Decoded>(RealHeif.decoder.decode(Fixtures.bytes("heic/with-thumbnail.heic"), null))
        assertEquals(1600, result.pixels.width)
        assertEquals(1200, result.pixels.height)
    }

    private class RecordingStore : ThumbnailStore {
        var last: StoredPreview? = null
        override suspend fun put(preview: StoredPreview): SaveResult<Unit> {
            last = preview
            return SaveResult.Ok(Unit)
        }
        override suspend fun get(id: PhotoId): StoredPreview? = last
    }

    @Test
    fun `uses an oriented HEIC's thumbnail and shows it the right way up`() {
        val bytes = Fixtures.bytes("heic/rotated-with-thumbnail.heic")
        val thumbnail = assertIs<HeicDecodeResult.Decoded>(RealHeif.decoder.decode(bytes, 240)).pixels
        assertEquals(320, thumbnail.width)
        assertEquals(240, thumbnail.height)

        val store = RecordingStore()
        val maker = PreviewMaker(decoder, store, cpu)
        val source = PreviewSource(PhotoId(1), LocationKey("k"), Fingerprint(bytes.size.toLong(), 0), bytes, Orientation.ROTATE_90_CW)
        assertEquals(ThumbResult.Made, runBlocking { maker.make(source) })

        val preview = org.jetbrains.skia.Image.makeFromEncoded(checkNotNull(store.last).jpeg).use { SkiaPictures.toRgba(it) }
        assertPixelNear(preview, 40, 60, 250, 220, 40, "sun")
        assertPixelNear(preview, 200, 40, 100, 160, 230, "sky")
        assertPixelNear(preview, 120, 220, 70, 150, 60, "ground")
    }

    @Test
    fun `loading libheif a second time returns a decoder without loading again`() {
        RealHeif.decoder // the first, real load
        var loads = 0
        val result = LibheifLoader { loads++ }.load(Path.of("a folder that does not exist"))
        assertIs<HeifLoadResult.Loaded>(result)
        assertEquals(0, loads)
    }

    @Test
    fun `gives Damaged for a truncated JPEG without throwing`() {
        assertEquals(DecodeResult.Damaged, decode("problems/truncated.jpg"))
    }

    @Test
    fun `gives Damaged for an empty file without throwing`() {
        assertEquals(DecodeResult.Damaged, decode("problems/empty.jpg"))
    }

    @Test
    fun `gives Damaged for random bytes without throwing`() {
        assertEquals(DecodeResult.Damaged, decode("problems/random-bytes.jpg"))
    }

    @Test
    fun `gives Damaged for a broken HEIC without throwing`() {
        assertEquals(DecodeResult.Damaged, decode("problems/broken.heic"))
    }
}
