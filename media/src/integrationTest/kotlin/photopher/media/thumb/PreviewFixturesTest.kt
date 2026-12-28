package photopher.media.thumb

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Image
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.photo.Fingerprint
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoId
import photopher.core.place.LocationKey
import photopher.core.ports.MetadataResult
import photopher.core.ports.PreviewSource
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredPreview
import photopher.core.ports.ThumbResult
import photopher.core.ports.ThumbnailStore
import photopher.media.Fixtures
import photopher.media.RealHeif
import photopher.media.TestPictures.assertPixelNear
import photopher.media.cpu
import photopher.media.decode.PictureDecoder
import photopher.media.decode.SkiaPictures
import photopher.media.metadata.ExifMetadataReader
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PreviewFixturesTest {
    private class RecordingStore : ThumbnailStore {
        var last: StoredPreview? = null
        override val stored: SharedFlow<Set<PhotoId>> = MutableSharedFlow()
        override suspend fun put(preview: StoredPreview): SaveResult<Unit> {
            last = preview
            return SaveResult.Ok(Unit)
        }
        override suspend fun get(id: PhotoId): StoredPreview? = last
        override suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit> = SaveResult.Ok(Unit)
        override suspend fun remove(ids: Collection<PhotoId>): SaveResult<Unit> = error("unused")
        override suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint> = emptyMap()
    }

    @ParameterizedTest
    @ValueSource(ints = [1, 2, 3, 4, 5, 6, 7, 8])
    fun `makes a right-way-up 240 by 240 preview for every orientation fixture`(code: Int) {
        val bytes = Fixtures.bytes("orientation/orientation-$code.jpg")
        val orientation = (assertIs<MetadataResult.Read>(runBlocking { ExifMetadataReader(cpu).read(bytes) })).details.orientation
        assertEquals(Orientation.fromExifCode(code), orientation)

        val store = RecordingStore()
        val maker = PreviewMaker(PictureDecoder(RealHeif.decoder, cpu), store, cpu)
        val source = PreviewSource(PhotoId(1), LocationKey("k"), Fingerprint(bytes.size.toLong(), 0), bytes, orientation)
        assertEquals(ThumbResult.Made, runBlocking { maker.make(source) })

        val preview = Image.makeFromEncoded(checkNotNull(store.last).jpeg).use { SkiaPictures.toRgba(it) }
        assertEquals(240, preview.width)
        assertEquals(240, preview.height)
        assertPixelNear(preview, 60, 60, 255, 0, 0, "top-left")
        assertPixelNear(preview, 180, 60, 0, 255, 0, "top-right")
        assertPixelNear(preview, 60, 180, 0, 0, 255, "bottom-left")
        assertPixelNear(preview, 180, 180, 255, 255, 0, "bottom-right")
    }
}
