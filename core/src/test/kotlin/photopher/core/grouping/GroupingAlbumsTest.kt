package photopher.core.grouping

import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The albums' order in every list, and the order of the photos in one. */
class GroupingAlbumsTest {
    private val grouping = Grouping(Locale.ENGLISH)

    private fun album(id: Long, name: String, vararg photos: Long) = Album(AlbumId(id), name, photos.map(::PhotoId).toSet())

    private fun library(vararg albums: Album): LibrarySnapshot = TestLibrary().apply {
        tracked(1, testPath("Pictures"), "Pictures")
        folder(10, testPath("Pictures"))
        folder(11, testPath("Pictures", "Trip"))
        photo(1, 10, "b.jpg")
        photo(2, 11, "old.jpg", takenOn(1))
        photo(3, 10, "new.jpg", takenOn(9))
        photo(4, 10, "a.jpg")
        photo(5, 11, "middle.jpg", takenOn(5))
    }.snapshot().copy(albums = albums.associateBy { it.id })

    @Test
    fun `albums are listed A to Z, ignoring capitals and with numbers by their value`() {
        val library = library(album(1, "Trip 10"), album(2, "pets"), album(3, "Trip 2"), album(4, "Élise"), album(5, "Garden"))
        assertEquals(listOf("Élise", "Garden", "pets", "Trip 2", "Trip 10"), grouping.albums(library).map { it.name })
    }

    @Test
    fun `albums whose names compare equal keep one order whatever order they come in`() {
        val plain = album(1, "Elise")
        val accented = album(2, "Élise")
        assertEquals(grouping.albums(library(plain, accented)), grouping.albums(library(accented, plain)))
    }

    @Test
    fun `an album's photos come newest taken first, then the undated ones by where they are`() {
        val library = library(album(1, "Holiday", 1, 2, 3, 4, 5))
        assertEquals(listOf(3L, 5L, 2L, 4L, 1L).map(::PhotoId), grouping.albumPhotos(library, AlbumId(1)))
    }

    @Test
    fun `an album shows only its own photos, and an empty one shows none`() {
        val library = library(album(1, "Holiday", 1, 3), album(2, "Pets"))
        assertEquals(listOf(3L, 1L).map(::PhotoId), grouping.albumPhotos(library, AlbumId(1)))
        assertEquals(emptyList(), grouping.albumPhotos(library, AlbumId(2)))
    }

    @Test
    fun `an album that does not exist has no photos to give`() {
        assertNull(grouping.albumPhotos(library(), AlbumId(9)))
    }
}
