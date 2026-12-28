package photopher.services.album

import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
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
     * Makes an album called [name], which must have passed [NameRules.checkAlbumName], with the photo [first] in it
     * when given. Gives the album, without [first] if that is no photo any more.
     */
    suspend fun make(name: String, first: PhotoId? = null): SaveResult<Album>

    /** Puts a photo in an album. False when nothing changed: it was in it already, or is no photo any more. */
    suspend fun add(place: AlbumPlace): SaveResult<Boolean>

    /** Takes back an [add], or the first photo of a [make]: the photo leaves that album only, and the album stays. */
    suspend fun undoAdd(place: AlbumPlace): SaveResult<Boolean>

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
    override suspend fun make(name: String, first: PhotoId?): SaveResult<Album> {
        val stored = storedName(name)
        return catalog.makeAlbum(stored, NameRules.nameKey(stored), first, clock.now().toEpochMilli())
    }

    override suspend fun add(place: AlbumPlace): SaveResult<Boolean> = catalog.putInAlbum(place, clock.now().toEpochMilli())

    override suspend fun undoAdd(place: AlbumPlace): SaveResult<Boolean> = catalog.takeFromAlbum(place)

    override suspend fun takeOut(place: AlbumPlace): SaveResult<Boolean> = catalog.takeFromAlbum(place)

    override suspend fun undoTakeOut(place: AlbumPlace): SaveResult<Boolean> = catalog.putBackInAlbum(place, clock.now().toEpochMilli())

    override suspend fun rename(id: AlbumId, name: String): SaveResult<Boolean> {
        val stored = storedName(name)
        return catalog.renameAlbum(id, stored, NameRules.nameKey(stored))
    }

    override suspend fun delete(id: AlbumId): SaveResult<Boolean> = catalog.deleteAlbum(id)

    private fun storedName(name: String): String = name.trim().also { require(it.isNotEmpty()) { "An album must have a name" } }
}
