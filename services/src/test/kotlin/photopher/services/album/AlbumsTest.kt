package photopher.services.album

import kotlinx.coroutines.test.runTest
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.album.PhotosPut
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
        val put = PhotosPut(added = setOf(PhotoId(9)), alreadyIn = setOf(PhotoId(8)))

        private fun <T> save(write: String, value: T): SaveResult<T> {
            if (diskFull) return SaveResult.DiskFull
            writes += write
            return SaveResult.Ok(value)
        }

        override suspend fun makeAlbum(name: String, nameKey: String, photos: Set<PhotoId>, atMillis: Long): SaveResult<Album> =
            save("make $name/$nameKey with ${photos.map { it.value }} at $atMillis", Album(AlbumId(7), name, photos))

        override suspend fun putInAlbum(album: AlbumId, photos: Set<PhotoId>, atMillis: Long): SaveResult<PhotosPut> =
            save("put ${photos.map { it.value }} in ${album.value} at $atMillis", put)

        override suspend fun takeFromAlbum(album: AlbumId, photos: Set<PhotoId>): SaveResult<Boolean> =
            save("take ${photos.map { it.value }} from ${album.value}", answer)

        override suspend fun putBackInAlbum(place: AlbumPlace, atMillis: Long): SaveResult<Boolean> =
            save("put back ${place.photo.value} in ${place.album.value} at $atMillis", answer)

        override suspend fun renameAlbum(id: AlbumId, name: String, nameKey: String): SaveResult<Boolean> = save("rename ${id.value} to $name/$nameKey", answer)

        override suspend fun deleteAlbum(id: AlbumId): SaveResult<Boolean> = save("delete ${id.value}", answer)
    }

    private val writer = Writer()
    private val albums = Albums(writer) { Instant.ofEpochMilli(55) }
    private val place = AlbumPlace(AlbumId(3), PhotoId(9))

    @Test
    fun `making an album stores its name without end spaces, with the key it is compared by`() = runTest {
        assertEquals(SaveResult.Ok(Album(AlbumId(7), "My Holiday", emptySet())), albums.make("  My Holiday "))
        assertEquals(listOf("make My Holiday/my holiday with [] at 55"), writer.writes)
    }

    @Test
    fun `making an album with photos is one write`() = runTest {
        albums.make("Pets", setOf(PhotoId(9), PhotoId(8)))
        assertEquals(listOf("make Pets/pets with [9, 8] at 55"), writer.writes)
    }

    @Test
    fun `renaming stores the name without end spaces, with the key it is compared by`() = runTest {
        assertEquals(SaveResult.Ok(true), albums.rename(AlbumId(3), " My HOLIDAY "))
        assertEquals(listOf("rename 3 to My HOLIDAY/my holiday"), writer.writes)
    }

    @Test
    fun `an empty name is a mistake of the caller, and nothing is written`() = runTest {
        assertFailsWith<IllegalArgumentException> { albums.make("  ") }
        assertFailsWith<IllegalArgumentException> { albums.rename(AlbumId(3), "  ") }
        assertEquals(emptyList(), writer.writes)
    }

    @Test
    fun `adding several photos and undoing it are one write each, and say what changed`() = runTest {
        val photos = setOf(PhotoId(9), PhotoId(8))
        assertEquals(SaveResult.Ok(writer.put), albums.add(AlbumId(3), photos))
        for (changed in listOf(true, false)) {
            writer.answer = changed
            assertEquals(SaveResult.Ok(changed), albums.undoAdd(AlbumId(3), photos))
        }
        assertEquals(listOf("put [9, 8] in 3 at 55", "take [9, 8] from 3"), writer.writes.take(2))
    }

    @Test
    fun `taking out, its undo, renaming and deleting are one write each and say whether anything changed`() = runTest {
        for (changed in listOf(true, false)) {
            writer.answer = changed
            writer.writes.clear()
            val answers = listOf(albums.takeOut(place), albums.undoTakeOut(place), albums.rename(AlbumId(3), "Pets"), albums.delete(AlbumId(3)))
            assertEquals(List(4) { SaveResult.Ok(changed) }, answers)
            assertEquals(listOf("take [9] from 3", "put back 9 in 3 at 55", "rename 3 to Pets/pets", "delete 3"), writer.writes)
        }
    }

    @Test
    fun `a full disk is passed on by every action`() = runTest {
        writer.diskFull = true
        val answers = listOf(
            albums.make("Pets"), albums.add(AlbumId(3), setOf(PhotoId(9))), albums.undoAdd(AlbumId(3), setOf(PhotoId(9))), albums.takeOut(place), albums.undoTakeOut(place),
            albums.rename(AlbumId(3), "Pets"), albums.delete(AlbumId(3)),
        )
        assertEquals(List(7) { SaveResult.DiskFull }, answers)
    }
}
