package photopher.services.library

import photopher.core.library.ChangeSet
import photopher.core.library.FolderNode
import photopher.core.library.LibraryContents
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.place.TrackedFolderId

/** The mutable copy of the library that change sets are applied to. Touched from one context only. */
internal class WorkingModel(contents: LibraryContents) {
    private val photos = HashMap<PhotoId, PhotoSummary>(contents.photos.size * 2)
    private val folders = HashMap<FolderId, FolderNode>()
    private val trackedFolders = HashMap<TrackedFolderId, TrackedFolder>()

    init {
        contents.photos.forEach { photos[it.id] = it }
        contents.folders.forEach { folders[it.id] = it }
        contents.trackedFolders.forEach { trackedFolders[it.id] = it }
    }

    /**
     * Applies [change]; true when it changed anything a snapshot shows. Photos that leave (made missing, replaced,
     * removed) go before those that arrive, so a replacement's new row is never dropped by its own change set.
     */
    fun apply(change: ChangeSet): Boolean {
        var removedAny = false
        change.photosGone.forEach { if (photos.remove(it) != null) removedAny = true }
        change.photosAdded.forEach { photos[it.id] = it }
        change.photosChanged.forEach { photos[it.id] = it }
        change.photosReturned.forEach { photos[it.id] = it }
        change.foldersPut.forEach { folders[it.id] = it }
        change.trackedFoldersAdded.forEach { trackedFolders[it.id] = it }
        change.trackedFoldersChanged.forEach { trackedFolders[it.id] = it }
        return removedAny || change.photosAdded.isNotEmpty() || change.photosChanged.isNotEmpty() ||
            change.photosReturned.isNotEmpty() || change.foldersPut.isNotEmpty() || change.trackedFoldersAdded.isNotEmpty() ||
            change.trackedFoldersChanged.isNotEmpty()
    }

    /** A copy of the model as a snapshot of the given [version], tracked folders ordered by ID. */
    fun snapshot(version: Long): LibrarySnapshot = LibrarySnapshot(
        version = version,
        photos = HashMap(photos),
        folders = HashMap(folders),
        trackedFolders = trackedFolders.values.sortedBy { it.id.value },
    )
}
