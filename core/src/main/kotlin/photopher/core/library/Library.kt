package photopher.core.library

import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.PathKey
import photopher.core.place.TrackedFolderId
import java.time.LocalDateTime

/**
 * What the browse screens need of a photo. [nameKey] is the file name's path key; with the folder's path key it gives
 * the full path key used by the photo order. [takenAt] and [camera] are as recorded in the photo.
 */
data class PhotoSummary(val id: PhotoId, val folder: FolderId, val nameKey: PathKey, val takenAt: LocalDateTime?, val camera: Camera)

/** A folder row of the catalog. */
data class FolderNode(val id: FolderId, val drive: DriveIdentity, val path: String, val pathKey: PathKey, val parent: FolderId?)

/** A folder the user asked Photopher to track. */
data class TrackedFolder(
    val id: TrackedFolderId,
    val drive: DriveIdentity,
    val path: String,
    val pathKey: PathKey,
    val name: String,
    val reachedByOuter: Boolean,
)

/** The app-wide flags the catalog keeps. */
data class AppState(val welcomeCompleted: Boolean, val startedAgain: Boolean)

/** What the catalog holds for the snapshot: present photos whose effective verdict is photo. */
data class LibraryContents(val photos: List<PhotoSummary>, val folders: List<FolderNode>, val trackedFolders: List<TrackedFolder>)

/**
 * One committed catalog transaction's changes, with the values the snapshot needs. Later
 * features add fields with empty defaults.
 *
 * Kinds the snapshot only drops carry IDs. A different file found at a known place gives the old row's ID in
 * [photosReplaced] and the new row in [photosAdded].
 */
data class ChangeSet(
    val photosAdded: List<PhotoSummary> = emptyList(),
    val photosChanged: List<PhotoSummary> = emptyList(),
    /** Rows that were missing and are present again, with their IDs kept. */
    val photosReturned: List<PhotoSummary> = emptyList(),
    /** Rows now missing: kept in the catalog, out of the snapshot, their previews deleted. */
    val photosMadeMissing: List<PhotoId> = emptyList(),
    /** Rows deleted because a different file took their place. */
    val photosReplaced: List<PhotoId> = emptyList(),
    /** Rows deleted with nothing in their place. */
    val photosRemoved: List<PhotoId> = emptyList(),
    /** New rows and rows whose parent link changed. */
    val foldersPut: List<FolderNode> = emptyList(),
    val trackedFoldersAdded: List<TrackedFolder> = emptyList(),
    /** Tracked folders whose row changed (for now, only their reached-by-outer flag), as they are now. */
    val trackedFoldersChanged: List<TrackedFolder> = emptyList(),
    val skippedItemsReplaced: Boolean = false,
    /** Set when the transaction changed it. */
    val appState: AppState? = null,
) {
    /** Every photo this change takes out of the snapshot (and whose preview goes): made missing, replaced or removed. */
    val photosGone: List<PhotoId> get() = photosMadeMissing + photosReplaced + photosRemoved
}

/** An immutable view of the library. [version] 0 is the empty snapshot before loading; each publication adds 1. */
data class LibrarySnapshot(
    val version: Long,
    val photos: Map<PhotoId, PhotoSummary>,
    val folders: Map<FolderId, FolderNode>,
    /** Ordered by ID. */
    val trackedFolders: List<TrackedFolder>,
) {
    companion object {
        /** The snapshot before anything is loaded. */
        val EMPTY = LibrarySnapshot(0, emptyMap(), emptyMap(), emptyList())
    }
}
