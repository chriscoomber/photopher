package photopher.core.library

import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.PathKey
import photopher.core.place.TrackedFolderId
import java.time.LocalDateTime

/**
 * What the browse screens need of a photo. [fileName] is its file's name, kept here because the catalog no longer has it
 * once a different file has taken the photo's place, and the user is told which photo went. [nameKey] is that name's path key; with the folder's path key it gives
 * the full path key used by the photo order. [takenAt] and [camera] are as recorded in the photo.
 */
data class PhotoSummary(
    val id: PhotoId,
    val folder: FolderId,
    val fileName: String,
    val nameKey: PathKey,
    val takenAt: LocalDateTime?,
    val camera: Camera,
)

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

/**
 * What the catalog holds for the snapshot: present photos whose effective verdict is photo, which present images are
 * left out, and the albums with every photo ever put in them that still has a row, shown now or not.
 */
data class LibraryContents(
    val photos: List<PhotoSummary>,
    val folders: List<FolderNode>,
    val trackedFolders: List<TrackedFolder>,
    val leftOut: Set<PhotoId> = emptySet(),
    val albums: List<Album> = emptyList(),
)

/**
 * One committed catalog transaction's changes, with the values the snapshot needs. Later
 * features add fields with empty defaults.
 *
 * Kinds the snapshot only drops carry IDs. A different file found at a known place gives the old row's ID in
 * [photosReplaced] and the new row in [photosAdded].
 *
 * An image that becomes a photo again is listed without its albums: whoever follows the change sets keeps every album
 * place until it is in [albumPlacesRemoved], its row is deleted ([photosReplaced], [photosRemoved]) or its album is ([albumsDeleted]).
 */
data class ChangeSet(
    /** New rows, and images that have just become photos by the user's choice or its undo. */
    val photosAdded: List<PhotoSummary> = emptyList(),
    val photosChanged: List<PhotoSummary> = emptyList(),
    /** Rows that were missing and are present again, with their IDs kept. */
    val photosReturned: List<PhotoSummary> = emptyList(),
    /** Rows now missing: kept in the catalog, out of the snapshot, their previews deleted. */
    val photosMadeMissing: List<PhotoId> = emptyList(),
    /**
     * As [photosMadeMissing], but found by something the user did with the image rather than by a check. She is told, or not, there
     * and then, so the end of a check never tells of these, whenever this comes: exactly one of the two takes a photo away.
     */
    val photosFoundGone: List<PhotoId> = emptyList(),
    /** Rows deleted because a different file took their place. */
    val photosReplaced: List<PhotoId> = emptyList(),
    /** Rows deleted with nothing in their place: all that was known of a folder no longer used, missing images included. */
    val photosRemoved: List<PhotoId> = emptyList(),
    /** Rows this transaction leaves present and left out of the photos, whether new or known, and photos before or not. */
    val imagesLeftOut: List<PhotoId> = emptyList(),
    /**
     * Rows the user has just said are no photos, and those she said so of before that were missing and are present again: out of the
     * snapshot altogether, neither photos nor left out.
     */
    val imagesNotPhotos: List<PhotoId> = emptyList(),
    /** New rows and rows whose parent link changed. */
    val foldersPut: List<FolderNode> = emptyList(),
    /** Folder rows deleted. A row that stays and was linked under one of them is in [foldersPut], linked to none. */
    val foldersRemoved: List<FolderId> = emptyList(),
    val trackedFoldersAdded: List<TrackedFolder> = emptyList(),
    /** Tracked folders whose row changed (their name, or their reached-by-outer flag), as they are now. */
    val trackedFoldersChanged: List<TrackedFolder> = emptyList(),
    /** Folders no longer used. */
    val trackedFoldersRemoved: List<TrackedFolderId> = emptyList(),
    /** New albums, each with the photo put in as it was made, if there was one. */
    val albumsAdded: List<Album> = emptyList(),
    val albumPlacesAdded: List<AlbumPlace> = emptyList(),
    val albumPlacesRemoved: List<AlbumPlace> = emptyList(),
    /** Albums with another name, each with the name it has now. */
    val albumsRenamed: Map<AlbumId, String> = emptyMap(),
    /** Albums that are gone, and every place in them. The photos stay. */
    val albumsDeleted: List<AlbumId> = emptyList(),
    val skippedItemsReplaced: Boolean = false,
    /** Set when the transaction changed it. */
    val appState: AppState? = null,
    /** Set only on a change set that changes nothing and marks a place in their order (see [ChangeMark]). */
    val mark: ChangeMark? = null,
) {
    /** Every row this change takes out of the snapshot, as a photo or as a left-out image: made missing, replaced or removed. */
    val photosGone: List<PhotoId> get() = photosMadeMissing + photosFoundGone + photosReplaced + photosRemoved

    /** Every row that must have no stored preview after this change: those gone, and those that are not photos. */
    val previewsGone: List<PhotoId> get() = photosGone + imagesLeftOut + imagesNotPhotos
}

/**
 * One place in the order of the change sets: whoever follows them and meets this mark has met every change set of the
 * writes that had returned when it was announced. Each is only equal to itself.
 */
class ChangeMark

/**
 * The library at a moment it was asked to be up to date: [snapshot] has every change written before that moment. [wentAway] are the photos that
 * left it since the moment asked for before, and are not in it now, because of their files: gone, a different file in their
 * place, or changed so that they no longer look like photos. Photos the user took out herself, that belonged to a folder she stopped using, or that she
 * found gone herself ([ChangeSet.photosFoundGone]), are never among them.
 * [changed] are the photos in it whose files were read again since then: they may look different, though nothing about them in the snapshot need differ.
 */
data class UpToDateLibrary(val snapshot: LibrarySnapshot, val wentAway: List<PhotoSummary>, val changed: Set<PhotoId> = emptySet())

/** An immutable view of the library. [version] 0 is the empty snapshot before loading; each publication adds 1. */
data class LibrarySnapshot(
    val version: Long,
    val photos: Map<PhotoId, PhotoSummary>,
    val folders: Map<FolderId, FolderNode>,
    /** Ordered by ID. */
    val trackedFolders: List<TrackedFolder>,
    /** How many present images are left out of the photos, each once. They are nowhere else in the snapshot. */
    val leftOutCount: Int = 0,
    /** Every album, with those of its photos that are in [photos]. */
    val albums: Map<AlbumId, Album> = emptyMap(),
) {
    companion object {
        /** The snapshot before anything is loaded. */
        val EMPTY = LibrarySnapshot(0, emptyMap(), emptyMap(), emptyList())
    }
}
