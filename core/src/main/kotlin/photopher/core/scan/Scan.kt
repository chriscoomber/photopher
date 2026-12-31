package photopher.core.scan

import photopher.core.library.TrackedFolder
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId

/** Whether a tracked folder can be reached right now. */
enum class RootState { REACHABLE, UNREACHABLE }

/** Whether a skipped item is a file or a folder. */
enum class SkippedKind { FILE, FOLDER }

/** Why an item was skipped. */
enum class SkipReason { DAMAGED, NOT_ALLOWED }

/** Something a scan could not read. [path] is the full path as the OS gave it. */
data class SkippedItem(val drive: DriveIdentity, val path: String, val kind: SkippedKind, val reason: SkipReason)

/**
 * What one tracked folder's walk found, for marking missing the rows it did not find. Paths are as the OS gave
 * them; the catalog keys them with its own policy.
 *
 * @property root the tracked folder walked
 * @property listedFolders every folder the walk listed
 * @property notFound present rows of listed folders whose file the walk did not find (gone, stored only online,
 *   or absent when read)
 * @property keep places whose rows stay as they are: folders the walk could not list, and tracked folders inside
 *   the root that its walk does not reach
 */
data class WalkFindings(
    val root: String,
    val listedFolders: Set<String>,
    val notFound: Set<PhotoId>,
    val keep: List<String>,
)

/**
 * What the first look in an added folder found, for the message after it: [photos] is the number of present photos
 * the folder covers (the number its tile shows) and [leftOut] the number of present left-out images among the same
 * folders, both counting what Photopher already knew; [alreadyInsideOf] is the tracked folder whose
 * walk already reaches it, or null when none does.
 */
data class AddedFolderSummary(val photos: Int, val alreadyInsideOf: TrackedFolder?, val leftOut: Int = 0)

/** How a scan ended. */
sealed interface ScanResult {
    /** The scan ran to its end. */
    data class Finished(
        /** Probed unreachable at the start: not walked. */
        val unreachable: List<TrackedFolderId>,
        /** Became unreachable part-way: stopped. */
        val goneDuringScan: List<TrackedFolderId>,
        /** New rows judged photos, a different file at a known place included; one that came back is not new. */
        val newPhotos: Int,
        val skippedItems: Int,
        /** Present rows marked missing. */
        val madeMissing: Int = 0,
        /** Rows deleted because a different file took their place. */
        val replaced: Int = 0,
        /** For the first look in an added folder, what it found; null for every other job. */
        val addedFolder: AddedFolderSummary? = null,
        /** New rows judged no photos, counted as [newPhotos] is. */
        val newLeftOut: Int = 0,
        /**
         * For a look the user asked for, every tracked folder it couldn't look in: unreachable, gone part-way, or inside one of those, or no
         * longer there inside one that was walked. Empty for every other job.
         */
        val notReached: Set<TrackedFolderId> = emptySet(),
    ) : ScanResult

    /** The scan stopped because there was no room to write. */
    data object StoppedDiskFull : ScanResult
}
