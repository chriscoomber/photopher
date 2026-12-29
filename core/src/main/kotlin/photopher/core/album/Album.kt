package photopher.core.album

import photopher.core.photo.PhotoId

/** The ID of an album in the catalog. */
@JvmInline
value class AlbumId(val value: Long)

/**
 * An album: its [name] as she typed it, and the photos in it, in no order (see `Grouping.albumPhotos`). In the library
 * snapshot [photos] are those shown now. As read from the catalog or announced by it they are every photo put in,
 * also one that is missing or is no photo now: it keeps its place, and shows again if it comes back.
 */
data class Album(val id: AlbumId, val name: String, val photos: Set<PhotoId>)

/** What putting photos in an album did: those it [added], and those that were [alreadyIn] it. A photo that is none any more is in neither. */
data class PhotosPut(val added: Set<PhotoId>, val alreadyIn: Set<PhotoId>)

/** One photo's place in one album. */
data class AlbumPlace(val album: AlbumId, val photo: PhotoId)
