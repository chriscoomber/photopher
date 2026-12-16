package photopher.app.skeleton

import androidx.compose.ui.graphics.ImageBitmap
import io.mockk.mockk
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PhotoId
import photopher.core.photo.PixelSize
import photopher.core.photo.Presence
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.RenderResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.StoredFile
import photopher.core.ports.CatalogImage
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.ImageRecord
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import photopher.core.ports.PreviewSource
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredPreview
import photopher.core.ports.ThumbResult
import photopher.core.ports.ThumbnailMaker
import photopher.core.ports.ThumbnailStore
import java.time.LocalDateTime

/** Details used by the fakes. */
val sampleDetails = PhotoDetails(
    takenAt = LocalDateTime.of(2024, 5, 18, 10, 30),
    camera = Camera("Photopher", "Sample JPEG"),
    orientation = Orientation.ROTATE_90_CW,
    pixelSize = PixelSize(1200, 1600),
)

/** A stand-in bitmap: the holders only pass it along, never draw it. */
fun anyBitmap(): ImageBitmap = mockk(relaxed = true)

class FakeMetadata(var result: MetadataResult = MetadataResult.Read(ImageFormat.JPEG, sampleDetails)) : MetadataReader {
    override val detailsVersion = 7
    override suspend fun read(bytes: ByteArray) = result
}

class FakeWriter(var result: SaveResult<PhotoId> = SaveResult.Ok(PhotoId(42))) : CatalogWriter {
    val written = mutableListOf<Pair<ImageLocation, ImageRecord>>()
    override suspend fun putImageAt(location: ImageLocation, record: ImageRecord): SaveResult<PhotoId> {
        written += location to record
        return result
    }

    override suspend fun putImagesAt(items: List<ImageAtLocation>): SaveResult<List<PhotoId>> = error("not used by the skeleton")
}

class FakeThumbs(var result: ThumbResult = ThumbResult.Made) : ThumbnailMaker {
    val sources = mutableListOf<PreviewSource>()
    override suspend fun make(source: PreviewSource): ThumbResult {
        sources += source
        return result
    }

    override suspend fun render(picture: RgbaPicture): RenderResult = error("not used by the skeleton")
}

class FakeReader(var image: CatalogImage? = null) : CatalogReader {
    override suspend fun image(id: PhotoId) = image
    override suspend fun storedFilesIn(drive: DriveIdentity, folderPath: String): List<StoredFile> = emptyList()
}

class FakeStore(var preview: StoredPreview? = null) : ThumbnailStore {
    override suspend fun put(preview: StoredPreview): SaveResult<Unit> = SaveResult.Ok(Unit)
    override suspend fun get(id: PhotoId) = preview
    override suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit> = SaveResult.Ok(Unit)
    override suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint> = emptyMap()
}

fun catalogImage(id: PhotoId, details: PhotoDetails) = CatalogImage(
    id,
    SampleLocation.of(BundledSample.JPEG),
    Presence.PRESENT,
    ImageRecord(ImageFormat.JPEG, Fingerprint(10, 0), details, 1, Verdict.PHOTO),
)
