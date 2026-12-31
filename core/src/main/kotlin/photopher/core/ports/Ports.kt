package photopher.core.ports

import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.album.PhotosPut
import photopher.core.photo.Fingerprint
import photopher.core.photo.IdentityDetails
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.photo.RecordedSigns
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.ImageLocation
import photopher.core.place.LocationKey
import photopher.core.place.PathKey
import photopher.core.place.TrackedFolderId
import photopher.core.library.AppState
import photopher.core.library.ChangeMark
import photopher.core.library.ChangeSet
import photopher.core.library.LibraryContents
import photopher.core.library.TrackedFolder
import photopher.core.scan.SkippedItem
import photopher.core.scan.WalkFindings
import photopher.core.tracking.NewTrackedFolder
import kotlinx.coroutines.flow.SharedFlow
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
    /**
     * The bytes were a known format; [details] holds whatever could be read from them, and [signs] what the
     * classifier needs to tell a photo from other images.
     */
    data class Read(val format: ImageFormat, val details: PhotoDetails, val signs: RecordedSigns = RecordedSigns.NONE) : MetadataResult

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

/** One image file as the catalog holds it. [choice] is the user's own about whether it is a photo, or null. */
data class CatalogImage(
    val id: PhotoId,
    val location: ImageLocation,
    val presence: Presence,
    val record: ImageRecord,
    val choice: Verdict? = null,
) {
    /** What the image counts as: the user's choice, or the app's verdict when there is none. */
    val verdict: Verdict get() = choice ?: record.autoVerdict
}

/** A choice the user made about image [id]: what her choice was [before] (null: none) and is [now]. Enough to undo it. */
data class ChoiceMade(val id: PhotoId, val before: Verdict?, val now: Verdict)

/**
 * A record to write at a location (one item of a batch write). [replacing] is the ID of the row a different file
 * is taking the place of: that row is deleted and a new one made in the same transaction.
 */
data class ImageAtLocation(val location: ImageLocation, val record: ImageRecord, val replacing: PhotoId? = null)

/**
 * What the catalog holds for one file of a folder, for the walker's comparison and the identity rule. [verdict] is
 * the effective one: the user's [choice], or the app's when there is none.
 */
data class StoredFile(
    val id: PhotoId,
    val nameKey: PathKey,
    val fingerprint: Fingerprint,
    val presence: Presence,
    val identity: IdentityDetails,
    val verdict: Verdict,
    val choice: Verdict? = null,
)

/** How many present images some folders hold: [photos], and [leftOut] of the photos. */
data class ImageCounts(val photos: Int, val leftOut: Int)

/** One image of the left-out list, with the row of the [folder] that holds it. */
data class LeftOutImage(val id: PhotoId, val folder: FolderId, val location: ImageLocation)

/** Puts marks among the catalog's change sets. */
fun interface ChangeMarks {
    /** Announces a change set with nothing but [mark], after those of every write that has returned. Writes nothing. */
    suspend fun announce(mark: ChangeMark)
}

/** The catalog's write side. The single writer: every call runs on the writer context. */
interface CatalogWriter {
    /**
     * Every committed transaction's change set, emitted on the writer context after the commit, in
     * commit order; buffer 64, suspends the writing call when full; never dropped while collected.
     */
    val changes: SharedFlow<ChangeSet>

    /**
     * One transaction: for each item, its folder chain from [chainFrom] (the tracked folder's path, same
     * drive) down to the item's folder, with parent links, then the row: inserted; updated in place keeping
     * ID and choice (and made present again if it was missing); or, when the item names a row it is
     * [ImageAtLocation.replacing], that row deleted and a new one inserted. Photo IDs in the items' order.
     * The change set says which photos were added, changed, returned and replaced, and which rows are now left out.
     * DiskFull changes nothing.
     * @throws IllegalArgumentException when an item's folder is not [chainFrom] or inside it
     */
    suspend fun putImagesAt(chainFrom: String, items: List<ImageAtLocation>): SaveResult<List<PhotoId>>

    /**
     * One transaction: drive rows (insert, or refresh the label), tracked-folder rows, the reached-by-outer flags of
     * existing tracked folders in [reachedByOuterChanges], and when [completingWelcome] the app state's Welcome flag
     * set and started-again cleared. IDs in order. DiskFull changes nothing.
     */
    suspend fun addTrackedFolders(
        folders: List<NewTrackedFolder>,
        completingWelcome: Boolean,
        reachedByOuterChanges: Map<TrackedFolderId, Boolean> = emptyMap(),
    ): SaveResult<List<TrackedFolderId>>

    /**
     * One transaction: sets each named tracked folder's reached-by-outer flag; the change set lists the folders whose
     * flag actually changed (none: no change set). An ID with no row is ignored. DiskFull changes nothing.
     */
    suspend fun setReachedByOuter(changes: Map<TrackedFolderId, Boolean>): SaveResult<Unit>

    /**
     * Gives a tracked folder another [name] in Photopher, and changes nothing else about it. [nameKey] is the key names are
     * compared by, and may be the folder's own; one that another tracked folder has is a mistake of the caller, and thrown.
     * False when there is no such folder. The change set lists the folder as it now is. DiskFull changes nothing.
     */
    suspend fun renameTrackedFolder(id: TrackedFolderId, name: String, nameKey: String): SaveResult<Boolean>

    /**
     * One transaction: stops tracking [id] and deletes all that is known below it that no other tracked folder keeps (see
     * [photopher.core.tracking.StopPlan]): image rows, present or missing, with the user's choices and their places in albums,
     * folder rows, skipped items, and the drive's row when nothing uses it any more. Folder rows that stay no longer hang under
     * one that goes, and the reached-by-outer flags of the folders right inside are brought up to date. Albums stay, even
     * empty. No file is read. False when it is not tracked. The change set names every row that went. DiskFull changes nothing.
     */
    suspend fun forgetTrackedFolder(id: TrackedFolderId): SaveResult<Boolean>

    /**
     * One transaction: links each folder in [inners] (tracked folders the walk of [outer] reaches) into the folder
     * tree under [outer] on [drive], writing any missing folder rows between them and correcting parent links, so
     * the outer folder's group holds the inner folders' photos. Rows already linked are left alone; the change set
     * lists the rows put (none: no change set). DiskFull changes nothing.
     */
    suspend fun linkInnerFolders(drive: DriveIdentity, outer: String, inners: List<String>): SaveResult<Unit>

    /**
     * One transaction: marks `MISSING` every present row on [drive] covered by the findings' root that is under
     * none of its kept places and either sits in a folder the walk did not list or is one of its not-found rows.
     * Returns the IDs made missing (in no particular order); the change set names them. DiskFull changes nothing.
     */
    suspend fun markMissing(drive: DriveIdentity, findings: WalkFindings): SaveResult<List<PhotoId>>

    /**
     * One transaction: marks `MISSING` the one row [id], whose file something the user did has found gone. It keeps its choice and
     * its albums. False when it is not present any more: a check has taken it away, or it was deleted with its folder; then nothing changes. The change set
     * names it as found gone. DiskFull changes nothing.
     */
    suspend fun markFoundGone(id: PhotoId): SaveResult<Boolean>

    /**
     * One transaction: stores [choice] as the user's choice for each of [ids] that is present and now counts as
     * [from]; the others are left alone. Returns the choices made, in the order of [ids], for [undoChoices]. The
     * change set lists the images by what they now are (none changed: no change set). DiskFull changes nothing.
     */
    suspend fun chooseImages(ids: List<PhotoId>, from: Verdict, choice: Verdict): SaveResult<List<ChoiceMade>>

    /**
     * One transaction: gives each image of [choices] back the choice it had before. An image that has gone, or whose
     * choice is no longer the one that was made, is left alone. Returns whether any was changed. The change set is as
     * for [chooseImages]. DiskFull changes nothing.
     */
    suspend fun undoChoices(choices: List<ChoiceMade>): SaveResult<Boolean>

    /** Sets Welcome completed and clears started-again, alone. */
    suspend fun completeWelcome(): SaveResult<Unit>

    /**
     * One transaction: deletes the skipped items on [drive] whose path key [under] covers, except those
     * covered by any of [except], then inserts [items] with [foundAtMillis].
     */
    suspend fun replaceSkippedItems(
        drive: DriveIdentity,
        under: String,
        except: List<String>,
        items: List<SkippedItem>,
        foundAtMillis: Long,
    ): SaveResult<Unit>
}

/**
 * The writes about albums, one transaction each on the catalog's one writer. Each announces its change on
 * [CatalogReader.changes] once committed. A full disk changes nothing; anything else that fails is thrown, with nothing
 * changed. No file is touched.
 */
interface AlbumWriter {
    /**
     * Makes an album called [name], with [photos] in it. [nameKey] is the key names are compared by; one
     * that another album has is a mistake of the caller, and thrown. Any of [photos] that is no present photo by now is
     * left out, and the album is still made. Gives the album with what is in it.
     */
    suspend fun makeAlbum(name: String, nameKey: String, photos: Set<PhotoId>, atMillis: Long): SaveResult<Album>

    /** Puts those of [photos] that are present photos and not in it yet in [album]. Nothing is put in an album that is not there. */
    suspend fun putInAlbum(album: AlbumId, photos: Set<PhotoId>, atMillis: Long): SaveResult<PhotosPut>

    /** Takes [photos] out of [album], whether or not they are shown now. False when none was in it. */
    suspend fun takeFromAlbum(album: AlbumId, photos: Set<PhotoId>): SaveResult<Boolean>

    /**
     * Takes back a [takeFromAlbum] of one photo. Unlike [putInAlbum] it also puts back an image that is missing or no photo by now, which
     * then has its place again as if it had never been taken out. False when nothing changed: it is in the album already, or
     * the image or the album has been deleted.
     */
    suspend fun putBackInAlbum(place: AlbumPlace, atMillis: Long): SaveResult<Boolean>

    /**
     * Gives an album another name; [nameKey] is as for [makeAlbum], and may be the album's own. Its photos stay in it. False
     * when there is no such album.
     */
    suspend fun renameAlbum(id: AlbumId, name: String, nameKey: String): SaveResult<Boolean>

    /** Deletes an album and every place in it, shown now or not; no image row is touched. False when there is no such album. */
    suspend fun deleteAlbum(id: AlbumId): SaveResult<Boolean>
}

/** The catalog's read side. Reads run on the IO context, on their own connections. */
interface CatalogReader {
    /** The stored image with [id], or null when there is none. */
    suspend fun image(id: PhotoId): CatalogImage?

    /**
     * Every row of the folder at [folderPath] on [drive], whatever its presence, with its presence and identity
     * details; empty when the folder is unknown. [folderPath] is the raw path; the catalog derives its path key
     * with its own policy.
     */
    suspend fun storedFilesIn(drive: DriveIdentity, folderPath: String): List<StoredFile>

    /** What the library snapshot is built from. */
    suspend fun loadLibrary(): LibraryContents

    /** Every tracked folder, ordered by ID. */
    suspend fun trackedFolders(): List<TrackedFolder>

    /**
     * How many present photos and left-out images (by effective verdict) on [drive] are in folders covered by [root]
     * and by none of [except] (raw paths; the catalog keys them with its own policy).
     */
    suspend fun imageCountsUnder(drive: DriveIdentity, root: String, except: List<String>): ImageCounts

    /**
     * Whether the user has said of any present image that it is, or is not, a photo, among those on [drive] in folders
     * covered by [root] and by none of [except] (raw paths, as for [imageCountsUnder]).
     */
    suspend fun anyChoiceUnder(drive: DriveIdentity, root: String, except: List<String>): Boolean

    /**
     * Every present image that is left out and waits for the user to look at it, by her own choice or the app's
     * verdict; and the present ones of the images [also], whatever they are now. Each once, in no
     * particular order.
     */
    suspend fun leftOutImages(also: Set<PhotoId> = emptySet()): List<LeftOutImage>

    /** The app-wide flags. */
    suspend fun appState(): AppState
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

    /** Inserts or replaces every preview in one transaction. DiskFull writes none. */
    suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit>

    /** Deletes the previews of [ids], those that have one, in one transaction. Announces nothing. DiskFull deletes none. */
    suspend fun remove(ids: Collection<PhotoId>): SaveResult<Unit>

    /** The fingerprint each stored preview of [ids] was made for; IDs with no preview are absent. */
    suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint>

    /**
     * The photo IDs each committed preview transaction stored, emitted on the writer context after the
     * commit; buffer 64, suspends when full. Nothing is emitted for DiskFull.
     */
    val stored: SharedFlow<Set<PhotoId>>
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

/** A rendered preview, or damage. [Rendered] compares the JPEG by content. */
sealed interface RenderResult {
    /** The preview's JPEG bytes. */
    data class Rendered(val jpeg: ByteArray) : RenderResult {
        override fun equals(other: Any?): Boolean = other is Rendered && jpeg.contentEquals(other.jpeg)

        override fun hashCode(): Int = jpeg.contentHashCode()
    }

    /** The picture could not be turned into a preview. */
    data object Damaged : RenderResult
}

/** Port for making a preview from a photo. */
interface ThumbnailMaker {
    /** Makes the preview of [source] and stores it; never throws for bad input. */
    suspend fun make(source: PreviewSource): ThumbResult

    /**
     * Crops [picture] to the centre square and encodes the 240 px preview JPEG at the one fixed
     * quality. Stores nothing; switches to its own context.
     */
    suspend fun render(picture: RgbaPicture): RenderResult
}

/** Upright pixels: 8-bit RGBA, unpremultiplied, rows packed (4 x width bytes). equals/hashCode by content. Library-free. */
data class RgbaPicture(val width: Int, val height: Int, val rgba: ByteArray) {
    override fun equals(other: Any?): Boolean =
        other is RgbaPicture && width == other.width && height == other.height && rgba.contentEquals(other.rgba)

    override fun hashCode(): Int = (width * 31 + height) * 31 + rgba.contentHashCode()
}

/** How big a decoded picture should be. */
sealed interface TargetSize {
    /** Scaled so the short side is exactly [edge] (up or down), aspect kept; for previews. */
    data class Cover(val edge: Int) : TargetSize

    /** Scaled down so both sides fit, aspect kept; never scaled up. For views. */
    data class FitWithin(val maxWidth: Int, val maxHeight: Int) : TargetSize

    /** Scaled down so width x height is at most [maxPixels], aspect kept; never scaled up. For the clipboard copy. */
    data class AtMostPixels(val maxPixels: Long) : TargetSize
}

/** Which decoding path made a picture (for the timing report and the tests). */
enum class DecodeRoute { JPEG_SCALED, JPEG_FULL, SKIA_FULL, HEIC_THUMBNAIL, HEIC_PRIMARY }

/** What an image's pixels say about see-through parts. */
enum class SeeThroughLook {
    /** At least one pixel is more see-through than solid. */
    SEE_THROUGH,

    /** Every pixel is solid, or nearly. */
    SOLID,

    /** The bytes are damaged, cut off or not a supported picture. */
    UNREADABLE,
}

/**
 * Port for looking whether an image really has see-through parts, which its header can't tell. It decodes the whole
 * picture, so it is for the small ones the classifier can't settle. Never throws for bad input; switches to its own
 * context.
 */
interface SeeThroughCheck {
    /** Decodes [bytes] at full size and looks at every pixel. For an animated picture, at its first frame. */
    suspend fun look(bytes: ByteArray): SeeThroughLook
}

/** What decoding a photo's bytes gave. */
sealed interface DecodeResult {
    /** The decoded, upright, scaled [picture], and the [route] that made it. */
    data class Decoded(val picture: RgbaPicture, val route: DecodeRoute) : DecodeResult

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

/** The outcome of one analysis. Nothing is kept until a store for it exists. */
sealed interface AnalysisResult {
    /** The analysis ran. */
    data object Done : AnalysisResult

    /** The analysis could not run; [reason] is for a developer. */
    data class Failed(val reason: String) : AnalysisResult
}

/** An edition's scan stage: prepared once, then run on each decoded picture. */
interface PhotoAnalyzer : AutoCloseable {
    /** Loads what the analyzer needs (for CLIP: the model). Switches to its own context. */
    suspend fun prepare(): AnalyzerReadiness

    /**
     * Analyses the processors' decoded [picture]. Switches to its own context. Never throws for bad input.
     * No photo ID is passed: analyzers run before the catalog writer gives IDs.
     */
    suspend fun analyze(picture: RgbaPicture): AnalysisResult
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

