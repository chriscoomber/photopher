package photopher.services.album

import photopher.core.album.Album
import photopher.core.album.AlbumPlace
import photopher.core.photo.PhotoId
import photopher.core.ports.AlbumWriter
import photopher.core.ports.Clock
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules

/**
 * Making albums and putting photos in them. Each call is one catalog write, takes effect at once and turns no lock on; no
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
}

/** Keeps the albums in the catalog, through [catalog]; [clock] gives the times stored with them. */
class Albums(private val catalog: AlbumWriter, private val clock: Clock) : AlbumChanges {
    override suspend fun make(name: String, first: PhotoId?): SaveResult<Album> {
        val stored = name.trim()
        require(stored.isNotEmpty()) { "An album must have a name" }
        return catalog.makeAlbum(stored, NameRules.nameKey(stored), first, clock.now().toEpochMilli())
    }

    override suspend fun add(place: AlbumPlace): SaveResult<Boolean> = catalog.putInAlbum(place, clock.now().toEpochMilli())

    override suspend fun undoAdd(place: AlbumPlace): SaveResult<Boolean> = catalog.takeFromAlbum(place)
}
