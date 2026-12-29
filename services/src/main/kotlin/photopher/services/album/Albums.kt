package photopher.services.album

import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.album.PhotosPut
import photopher.core.photo.PhotoId
import photopher.core.ports.AlbumWriter
import photopher.core.ports.Clock
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules

/**
 * Making, renaming and deleting albums, putting photos in them and taking photos out. Each call is one catalog write, takes effect at once and turns no lock on; no
 * file is touched. A full disk changes nothing and is returned; any other failure is thrown, with nothing changed.
 */
interface AlbumChanges {
    /**
     * Makes an album called [name], which must have passed [NameRules.checkAlbumName], with [photos] in it. Gives the
     * album, without any that are no photos any more.
     */
    suspend fun make(name: String, photos: Set<PhotoId> = emptySet()): SaveResult<Album>

    /** Puts [photos] in [album]. Those in it already, and those that are no photos any more, change nothing. */
    suspend fun add(album: AlbumId, photos: Set<PhotoId>): SaveResult<PhotosPut>

    /**
     * Takes back an [add], given the [photos] it added, or those of a [make]: they leave [album] only, and the album stays.
     * False when nothing changed.
     */
    suspend fun undoAdd(album: AlbumId, photos: Set<PhotoId>): SaveResult<Boolean>

    /** Takes a photo out of one album. It stays in My photos and in its other albums. False when it was not in it. */
    suspend fun takeOut(place: AlbumPlace): SaveResult<Boolean>

    /**
     * Takes back a [takeOut]. A photo that has gone missing since, or is no photo now, gets its place back too, and shows
     * in the album if it comes back. False when nothing changed: it is in it again already, or it or the album was deleted.
     */
    suspend fun undoTakeOut(place: AlbumPlace): SaveResult<Boolean>

    /**
     * Calls the album [id] by another [name], which must have passed [NameRules.checkAlbumName] against the other albums'
     * names; its own in other capitals is fine. Its photos stay in it. False when the album was deleted.
     */
    suspend fun rename(id: AlbumId, name: String): SaveResult<Boolean>

    /** Deletes the album [id] for good, with its list of photos. No photo is deleted. False when it was deleted already. */
    suspend fun delete(id: AlbumId): SaveResult<Boolean>
}

/** Keeps the albums in the catalog, through [catalog]; [clock] gives the times stored with them. */
class Albums(private val catalog: AlbumWriter, private val clock: Clock) : AlbumChanges {
    override suspend fun make(name: String, photos: Set<PhotoId>): SaveResult<Album> {
        val stored = storedName(name)
        return catalog.makeAlbum(stored, NameRules.nameKey(stored), photos, clock.now().toEpochMilli())
    }

    override suspend fun add(album: AlbumId, photos: Set<PhotoId>): SaveResult<PhotosPut> =
        catalog.putInAlbum(album, photos, clock.now().toEpochMilli())

    override suspend fun undoAdd(album: AlbumId, photos: Set<PhotoId>): SaveResult<Boolean> = catalog.takeFromAlbum(album, photos)

    override suspend fun takeOut(place: AlbumPlace): SaveResult<Boolean> =
        catalog.takeFromAlbum(place.album, setOf(place.photo))

    override suspend fun undoTakeOut(place: AlbumPlace): SaveResult<Boolean> = catalog.putBackInAlbum(place, clock.now().toEpochMilli())

    override suspend fun rename(id: AlbumId, name: String): SaveResult<Boolean> {
        val stored = storedName(name)
        return catalog.renameAlbum(id, stored, NameRules.nameKey(stored))
    }

    override suspend fun delete(id: AlbumId): SaveResult<Boolean> = catalog.deleteAlbum(id)

    private fun storedName(name: String): String = name.trim().also { require(it.isNotEmpty()) { "An album must have a name" } }
}
