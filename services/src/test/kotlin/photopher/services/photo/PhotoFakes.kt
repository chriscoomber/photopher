package photopher.services.photo

import kotlinx.coroutines.CompletableDeferred
import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.library.AppState
import photopher.core.library.LibraryContents
import photopher.core.library.TrackedFolder
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.ports.CatalogImage
import photopher.core.ports.CatalogReader
import photopher.core.ports.DecodeResult
import photopher.core.ports.DecodeRoute
import photopher.core.ports.FileSystemPort
import photopher.core.ports.ImageCounts
import photopher.core.ports.ImageDecoder
import photopher.core.ports.ImageRecord
import photopher.core.ports.LeftOutImage
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.StoredFile
import photopher.core.ports.TargetSize
import java.nio.file.Path
import java.time.LocalDateTime

const val PHOTO_FOLDER = "C:\\Photos\\Holiday"

fun photoPath(fileName: String): Path = Path.of(PHOTO_FOLDER, fileName)

/** A catalog that knows only the rows put in [rows] and the images put in [leftOut]; [failWith] makes every read throw. */
class FakePhotoCatalog : CatalogReader {
    val rows = HashMap<PhotoId, CatalogImage>()
    val leftOut = mutableListOf<LeftOutImage>()
    var failWith: Exception? = null

    fun add(
        id: Long,
        fileName: String,
        takenAt: LocalDateTime? = null,
        camera: Camera = Camera.NOT_RECORDED,
        folder: String = PHOTO_FOLDER,
        verdict: Verdict = Verdict.PHOTO,
        choice: Verdict? = null,
    ) {
        val details = PhotoDetails(takenAt, camera, Orientation.NORMAL, null)
        val record = ImageRecord(ImageFormat.JPEG, Fingerprint(1, 1), details, 1, verdict)
        rows[PhotoId(id)] = CatalogImage(PhotoId(id), ImageLocation(DriveIdentity("D"), folder, fileName), Presence.PRESENT, record, choice)
    }

    override suspend fun image(id: PhotoId): CatalogImage? {
        failWith?.let { throw it }
        return rows[id]
    }

    override suspend fun storedFilesIn(drive: DriveIdentity, folderPath: String): List<StoredFile> = error("unused")
    override suspend fun loadLibrary(): LibraryContents = error("unused")
    override suspend fun trackedFolders(): List<TrackedFolder> = error("unused")
    override suspend fun appState(): AppState = error("unused")
    override suspend fun imageCountsUnder(drive: DriveIdentity, root: String, except: List<String>): ImageCounts = error("unused")
    override suspend fun anyChoiceUnder(drive: DriveIdentity, root: String, except: List<String>): Boolean = error("unused")
    /** The images [leftOutImages] was asked for besides the waiting ones, at each call. */
    val alsoAsked = mutableListOf<Set<PhotoId>>()

    /** Known images that no longer wait: listed only when asked for. */
    val marked = mutableListOf<LeftOutImage>()

    override suspend fun leftOutImages(also: Set<PhotoId>): List<LeftOutImage> {
        failWith?.let { throw it }
        alsoAsked += also
        return leftOut + marked.filter { it.id in also }
    }
}

/** Files held in memory: each path's bytes and fingerprint, or a read problem. Counts reads per path. */
class FakePhotoFiles : FileSystemPort {
    private class Stored(val bytes: ByteArray, val fingerprint: Fingerprint)

    private val files = HashMap<Path, Stored>()
    private val problems = HashMap<Path, FileResult<Nothing>>()
    val reads = HashMap<Path, Int>()

    /** Files stored only online: listed as such, and never read. */
    val onlineOnly = mutableSetOf<Path>()

    /** Files with a link in their place, which has their size and time here: listed as such, and never read. */
    val links = mutableSetOf<Path>()

    fun put(path: Path, bytes: ByteArray, modifiedAt: Long = 1) {
        problems.remove(path)
        files[path] = Stored(bytes, Fingerprint(bytes.size.toLong(), modifiedAt))
    }

    fun fail(path: Path, problem: FileResult<Nothing>) {
        files.remove(path)
        problems[path] = problem
    }

    fun readsOf(path: Path): Int = reads[path] ?: 0

    override suspend fun list(dir: Path): ListResult = error("the photo view never lists folders")

    override suspend fun attributes(path: Path): FileResult<DirEntry> {
        problems[path]?.let { return it }
        val stored = files[path] ?: return FileResult.Absent
        return FileResult.Ok(
            DirEntry(
                path.fileName.toString(), if (path in links) EntryKind.LINK else EntryKind.FILE, stored.fingerprint.sizeBytes, stored.fingerprint.modifiedAtMillis,
                false, false, path in onlineOnly,
            ),
        )
    }

    override suspend fun read(path: Path): FileResult<ByteArray> {
        reads[path] = readsOf(path) + 1
        problems[path]?.let { return it }
        if (path in onlineOnly || path in links) return FileResult.Absent
        return files[path]?.let { FileResult.Ok(it.bytes) } ?: FileResult.Absent
    }
}

/** Details read from bytes: the orientation is the first byte's EXIF code; bytes starting with 0 are unreadable. */
class FakePhotoMetadata : MetadataReader {
    override val detailsVersion: Int = 1

    override suspend fun read(bytes: ByteArray): MetadataResult {
        val code = bytes.firstOrNull()?.toInt() ?: 0
        if (code == 0) return MetadataResult.Damaged
        return MetadataResult.Read(ImageFormat.JPEG, PhotoDetails(null, Camera.NOT_RECORDED, Orientation.fromExifCode(code), null))
    }
}

/** What one decode was asked for. */
data class DecodeCall(val bytes: List<Byte>, val orientation: Orientation, val target: TargetSize)

/**
 * A decoder whose picture is 1 x 1 with the bytes' last byte as its red value, so a test can tell which bytes made
 * it. Bytes ending in 0 are damaged. [gate], when set, holds every decode until it completes.
 */
class FakePhotoDecoder : ImageDecoder {
    val calls = mutableListOf<DecodeCall>()
    var gate: CompletableDeferred<Unit>? = null
    var cancelled = 0

    override suspend fun decode(bytes: ByteArray, orientation: Orientation, target: TargetSize): DecodeResult {
        calls += DecodeCall(bytes.toList(), orientation, target)
        try {
            gate?.await()
        } catch (e: kotlinx.coroutines.CancellationException) {
            cancelled++
            throw e
        }
        val marker = bytes.last()
        if (marker == 0.toByte()) return DecodeResult.Damaged
        return DecodeResult.Decoded(pictureMarked(marker), DecodeRoute.JPEG_FULL)
    }
}

/** The 1 x 1 picture [FakePhotoDecoder] makes from bytes ending in [marker]. */
fun pictureMarked(marker: Byte) = RgbaPicture(1, 1, byteArrayOf(marker, 0, 0, -1))

/** Photo bytes: [orientationCode] first (0 for unreadable details), [marker] last (0 for a picture that can't be decoded). */
fun photoBytes(orientationCode: Int, marker: Int) = byteArrayOf(orientationCode.toByte(), 7, 7, marker.toByte())
