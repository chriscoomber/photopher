package photopher.services.library

import photopher.core.album.Album
import photopher.core.album.AlbumId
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

    /** The present left-out images: only their number is published, but the IDs keep it right as images come and go. */
    private val leftOut = HashSet(contents.leftOut)

    private val albumNames = HashMap<AlbumId, String>()

    /**
     * Every place in every album, also those of images that are missing or no photo now. They are not published, and
     * so a photo that comes back is in its albums again, whichever kind of change brings it.
     */
    private val albumPhotos = HashMap<AlbumId, HashSet<PhotoId>>()

    /** The photos whose files took them out of the library since [takeWentAway], those that came back included. */
    private val wentAway = LinkedHashMap<PhotoId, PhotoSummary>()

    /** The photos whose files were read again since [takeChanged], those that left the library after that included. */
    private val changedFiles = HashSet<PhotoId>()

    init {
        contents.albums.forEach(::putAlbum)
        contents.photos.forEach { photos[it.id] = it }
        contents.folders.forEach { folders[it.id] = it }
        contents.trackedFolders.forEach { trackedFolders[it.id] = it }
    }

    /**
     * Applies [change]; true when a new snapshot is due: it changed something a snapshot shows, or an image went or is one the user
     * said is no photo. Such an image is in no snapshot, but Images left out may be showing it with its mark, and reads its list again for each new one.
     * Rows that leave (made missing, replaced,
     * removed) go before those that arrive, so a replacement's new row is never dropped by its own change set.
     */
    fun apply(change: ChangeSet): Boolean {
        var movedAny = false
        // By cause, not by what is missing afterwards: what the user takes out, stops using or finds gone herself is no news to her. A shown photo is
        // left out by a check that judged its changed file, or by undoing a mark in Images left out, where no photo or group is open.
        (change.photosMadeMissing + change.photosReplaced + change.imagesLeftOut).forEach { id -> photos[id]?.let { wentAway[id] = it } }
        change.photosChanged.forEach { changedFiles += it.id }
        change.photosGone.forEach {
            photos.remove(it)
            leftOut.remove(it)
        }
        for (photo in change.photosAdded + change.photosChanged + change.photosReturned) {
            photos[photo.id] = photo
            leftOut.remove(photo.id)
        }
        change.imagesLeftOut.forEach { if ((photos.remove(it) != null) or leftOut.add(it)) movedAny = true }
        change.imagesNotPhotos.forEach {
            photos.remove(it)
            leftOut.remove(it)
        }
        // These rows are deleted, and their album places with them; a missing row keeps its places.
        (change.photosReplaced + change.photosRemoved).forEach { gone -> albumPhotos.values.forEach { it.remove(gone) } }
        if (applyAlbums(change)) movedAny = true
        change.foldersRemoved.forEach { folders.remove(it) }
        change.foldersPut.forEach { folders[it.id] = it }
        change.trackedFoldersAdded.forEach { trackedFolders[it.id] = it }
        change.trackedFoldersChanged.forEach { trackedFolders[it.id] = it }
        change.trackedFoldersRemoved.forEach { trackedFolders.remove(it) }
        return movedAny || change.photosGone.isNotEmpty() || change.imagesNotPhotos.isNotEmpty() || change.photosAdded.isNotEmpty() || change.photosChanged.isNotEmpty() ||
            change.photosReturned.isNotEmpty() || change.foldersPut.isNotEmpty() || change.trackedFoldersAdded.isNotEmpty() ||
            change.trackedFoldersChanged.isNotEmpty() || change.trackedFoldersRemoved.isNotEmpty() || change.foldersRemoved.isNotEmpty()
    }

    /** The photos that went away because of their files since the last call and are not back, as they were before they went. */
    fun takeWentAway(): List<PhotoSummary> = wentAway.values.filter { it.id !in photos }.also { wentAway.clear() }

    /** The photos in the library whose files were read again since the last call. */
    fun takeChanged(): Set<PhotoId> = changedFiles.filterTo(HashSet()) { it in photos }.also { changedFiles.clear() }

    /** Applies the albums' part of [change]; true when it changed anything. */
    private fun applyAlbums(change: ChangeSet): Boolean {
        change.albumsAdded.forEach(::putAlbum)
        var changed = change.albumsAdded.isNotEmpty()
        change.albumPlacesAdded.forEach { if (albumPhotos[it.album]?.add(it.photo) == true) changed = true }
        change.albumPlacesRemoved.forEach { if (albumPhotos[it.album]?.remove(it.photo) == true) changed = true }
        change.albumsRenamed.forEach { (id, name) -> if (albumNames.replace(id, name) != null) changed = true }
        change.albumsDeleted.forEach {
            albumPhotos.remove(it)
            if (albumNames.remove(it) != null) changed = true
        }
        return changed
    }

    private fun putAlbum(album: Album) {
        albumNames[album.id] = album.name
        albumPhotos[album.id] = HashSet(album.photos)
    }

    /** A copy of the model as a snapshot of the given [version], tracked folders ordered by ID. */
    fun snapshot(version: Long): LibrarySnapshot = LibrarySnapshot(
        version = version,
        photos = HashMap(photos),
        folders = HashMap(folders),
        trackedFolders = trackedFolders.values.sortedBy { it.id.value },
        leftOutCount = leftOut.size,
        albums = albumNames.mapValues { (id, name) -> Album(id, name, albumPhotos.getValue(id).filterTo(HashSet(), photos::containsKey)) },
    )
}
