package photopher.services.album

import kotlinx.coroutines.test.runTest
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.photo.PhotoId
import photopher.core.ports.AlbumWriter
import photopher.core.ports.SaveResult
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Making albums, putting photos in them and taking that back: what is asked of the catalog, and what comes back. */
class AlbumsTest {
    /** Records each write; [answer] is what a put or a take-back finds, and [diskFull] refuses every write. */
    private class Writer : AlbumWriter {
        val writes = mutableListOf<String>()
        var diskFull = false
        var answer = true

        private fun <T> save(write: String, value: T): SaveResult<T> {
            if (diskFull) return SaveResult.DiskFull
            writes += write
            return SaveResult.Ok(value)
        }

        override suspend fun makeAlbum(name: String, nameKey: String, first: PhotoId?, atMillis: Long): SaveResult<Album> =
            save("make $name/$nameKey with ${first?.value} at $atMillis", Album(AlbumId(7), name, setOfNotNull(first)))

        override suspend fun putInAlbum(place: AlbumPlace, atMillis: Long): SaveResult<Boolean> =
            save("put ${place.photo.value} in ${place.album.value} at $atMillis", answer)

        override suspend fun takeFromAlbum(place: AlbumPlace): SaveResult<Boolean> = save("take ${place.photo.value} from ${place.album.value}", answer)
    }

    private val writer = Writer()
    private val albums = Albums(writer) { Instant.ofEpochMilli(55) }
    private val place = AlbumPlace(AlbumId(3), PhotoId(9))

    @Test
    fun `making an album stores its name without end spaces, with the key it is compared by`() = runTest {
        assertEquals(SaveResult.Ok(Album(AlbumId(7), "My Holiday", emptySet())), albums.make("  My Holiday "))
        assertEquals(listOf("make My Holiday/my holiday with null at 55"), writer.writes)
    }

    @Test
    fun `making an album with its first photo is one write`() = runTest {
        albums.make("Pets", PhotoId(9))
        assertEquals(listOf("make Pets/pets with 9 at 55"), writer.writes)
    }

    @Test
    fun `an empty name is a mistake of the caller, and nothing is written`() = runTest {
        assertFailsWith<IllegalArgumentException> { albums.make("  ") }
        assertEquals(emptyList(), writer.writes)
    }

    @Test
    fun `adding and undoing say whether anything changed`() = runTest {
        for (changed in listOf(true, false)) {
            writer.answer = changed
            assertEquals(SaveResult.Ok(changed), albums.add(place))
            assertEquals(SaveResult.Ok(changed), albums.undoAdd(place))
        }
        assertEquals(listOf("put 9 in 3 at 55", "take 9 from 3"), writer.writes.take(2))
    }

    @Test
    fun `a full disk is passed on by every action`() = runTest {
        writer.diskFull = true
        assertEquals(List(3) { SaveResult.DiskFull }, listOf(albums.make("Pets"), albums.add(place), albums.undoAdd(place)))
    }
}
