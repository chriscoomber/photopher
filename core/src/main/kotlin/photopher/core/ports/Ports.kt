package photopher.core.ports

import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.photo.Verdict
import photopher.core.place.ImageLocation
import photopher.core.place.LocationKey
import java.nio.file.Path

/** The result of a write that can fail only for lack of disk space (anything else is an exception). */
sealed interface SaveResult<out T> {
    /** The write succeeded; [value] is what it produced. */
    data class Ok<out T>(val value: T) : SaveResult<T>

    /** Nothing was changed. */
    data object DiskFull : SaveResult<Nothing>
}

/** Port for reading a photo's details. Reads from bytes only; switches to its own context. */
interface MetadataReader {
    /** Version of the reading rules; stored with each image file's details. */
    val detailsVersion: Int

    /** Reads the format and details from [bytes]; never throws for bad input (that is [MetadataResult.Damaged]). */
    suspend fun read(bytes: ByteArray): MetadataResult
}

/** What reading a photo's bytes gave: its format and details, or damage. */
sealed interface MetadataResult {
    /** The bytes were a known format; [details] holds whatever could be read from them. */
    data class Read(val format: ImageFormat, val details: PhotoDetails) : MetadataResult

    /** Not one of the four formats, empty, or unparseable. */
    data object Damaged : MetadataResult
}

/** What the catalog stores about one image file. [autoVerdict] is PHOTO or LEFT_OUT. */
data class ImageRecord(
    val format: ImageFormat,
    val fingerprint: Fingerprint,
    val details: PhotoDetails,
    val detailsVersion: Int,
    val autoVerdict: Verdict,
) {
    init {
        require(autoVerdict != Verdict.NOT_PHOTO) { "The app never decides that a file is not a photo; only the user does." }
    }
}

/** One image file as the catalog holds it. */
data class CatalogImage(val id: PhotoId, val location: ImageLocation, val presence: Presence, val record: ImageRecord)

/** The catalog's write side. The single writer: every call runs on the writer context. */
interface CatalogWriter {
    /**
     * Inserts a PRESENT row at [location], creating its drive and folder rows if absent (folder
     * with no parent), or updates the existing row's record in place, keeping its ID and the
     * user's choice. It never judges identity: replacing a different file is a separate
     * operation, added with the scanner.
     */
    suspend fun putImageAt(location: ImageLocation, record: ImageRecord): SaveResult<PhotoId>
}

/** The catalog's read side. Reads run on the IO context, on their own connections. */
interface CatalogReader {
    /** The stored image with [id], or null when there is none. */
    suspend fun image(id: PhotoId): CatalogImage?
}

/** One stored preview. equals/hashCode compare [jpeg] by content. */
data class StoredPreview(
    val photoId: PhotoId,
    val locationKey: LocationKey,
    val fingerprint: Fingerprint,
    val jpeg: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        other is StoredPreview && photoId == other.photoId && locationKey == other.locationKey &&
            fingerprint == other.fingerprint && jpeg.contentEquals(other.jpeg)

    override fun hashCode(): Int =
        ((photoId.hashCode() * 31 + locationKey.hashCode()) * 31 + fingerprint.hashCode()) * 31 + jpeg.contentHashCode()
}

/** Port for the preview store. */
interface ThumbnailStore {
    /** Inserts or replaces the photo's preview. */
    suspend fun put(preview: StoredPreview): SaveResult<Unit>

    /** The stored preview of photo [id], or null when there is none. */
    suspend fun get(id: PhotoId): StoredPreview?
}

/** The bytes of one file, already read by the caller, and what the preview is stored under. equals by content. */
data class PreviewSource(
    val id: PhotoId,
    val locationKey: LocationKey,
    val fingerprint: Fingerprint,
    val bytes: ByteArray,
    val orientation: Orientation,
) {
    override fun equals(other: Any?): Boolean =
        other is PreviewSource && id == other.id && locationKey == other.locationKey &&
            fingerprint == other.fingerprint && bytes.contentEquals(other.bytes) && orientation == other.orientation

    override fun hashCode(): Int =
        (((id.hashCode() * 31 + locationKey.hashCode()) * 31 + fingerprint.hashCode()) * 31 + bytes.contentHashCode()) * 31 +
            orientation.hashCode()
}

/** The outcome of making and storing one preview. */
sealed interface ThumbResult {
    /** The preview was made and stored. */
    data object Made : ThumbResult

    /** The photo's bytes could not be decoded; nothing was stored. */
    data object Damaged : ThumbResult

    /** There was no room to store the preview. */
    data object DiskFull : ThumbResult
}

/** Port for making a preview from a photo. */
interface ThumbnailMaker {
    /** Makes the preview of [source] and stores it; never throws for bad input. */
    suspend fun make(source: PreviewSource): ThumbResult
}

/** Upright pixels: 8-bit RGBA, unpremultiplied, rows packed (4 x width bytes). equals/hashCode by content. Library-free. */
data class RgbaPicture(val width: Int, val height: Int, val rgba: ByteArray) {
    override fun equals(other: Any?): Boolean =
        other is RgbaPicture && width == other.width && height == other.height && rgba.contentEquals(other.rgba)

    override fun hashCode(): Int = (width * 31 + height) * 31 + rgba.contentHashCode()
}

/** How big a decoded picture should be. */
sealed interface TargetSize {
    /** Scaled so the short side is exactly [edge] (up or down), aspect kept; for previews. A fit-within size is added with the photo view. */
    data class Cover(val edge: Int) : TargetSize
}

/** What decoding a photo's bytes gave. */
sealed interface DecodeResult {
    /** The decoded, upright, scaled [picture]. */
    data class Decoded(val picture: RgbaPicture) : DecodeResult

    /** The bytes are damaged, cut off or not a supported picture. */
    data object Damaged : DecodeResult
}

/** Port for decoding photos: decodes bytes already read, the right way up, scaled. Never throws for bad input; switches to its own context. */
interface ImageDecoder {
    /** Decodes [bytes], applies [orientation] once and scales to [target]. */
    suspend fun decode(bytes: ByteArray, orientation: Orientation, target: TargetSize): DecodeResult
}

/** A catalog file's random identity, made when the file is created. */
@JvmInline
value class CatalogIdentity(val value: String)

/** An edition's scan stage. Only the preparation step exists so far; the analysis call is added with the first analyzer run. */
interface PhotoAnalyzer : AutoCloseable {
    /** Loads what the analyzer needs (for CLIP: the model). Switches to its own context. */
    suspend fun prepare(): AnalyzerReadiness
}

/** Whether an analyzer is ready to work. */
sealed interface AnalyzerReadiness {
    /** Everything the analyzer needs is loaded. */
    data object Ready : AnalyzerReadiness

    /** The analyzer cannot work; [reason] is for the log, not for the user. */
    data class Unavailable(val reason: String) : AnalyzerReadiness
}

/** The OS-specific place of the app data folder (platform port). */
fun interface AppDataLocation {
    /** Finds the app data folder without creating it. */
    fun root(): AppDataRoot
}

/** Where the app data folder is, or why it could not be found. */
sealed interface AppDataRoot {
    /** The folder is at [path]. */
    data class Found(val path: Path) : AppDataRoot

    /** No folder could be found; [reason] is for the log. */
    data class NotFound(val reason: String) : AppDataRoot
}

