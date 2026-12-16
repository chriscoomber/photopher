package photopher.core.scan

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

/** How a scan ended. */
sealed interface ScanResult {
    /** The scan ran to its end. */
    data class Finished(
        /** Probed unreachable at the start: not walked. */
        val unreachable: List<TrackedFolderId>,
        /** Became unreachable part-way: stopped. */
        val goneDuringScan: List<TrackedFolderId>,
        val newPhotos: Int,
        val skippedItems: Int,
    ) : ScanResult

    /** The scan stopped because there was no room to write. */
    data object StoppedDiskFull : ScanResult
}
