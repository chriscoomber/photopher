package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.album.Album
import photopher.core.album.AlbumPlace
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.Clock
import photopher.core.ports.SaveResult
import photopher.core.work.LockState
import photopher.services.album.Albums
import photopher.services.library.Library
import photopher.services.review.Marks
import photopher.services.review.PhotoPreviews
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Albums over real files, the catalog and the wired scan. However a photo leaves My photos and comes back, by a mark or by a
 * check, it is in its albums again exactly while it is shown, and the running library always equals a fresh load.
 */
@EnabledOnOs(OS.WINDOWS)
class AlbumsWiredTest {
    @TempDir
    lateinit var temp: Path

    private val pictures get() = temp.resolve("Pictures")
    private val taken = "2024:01:02 10:15:30"

    /** The library, the marks and the albums as the app wires them, over [rig]. A new one is what a restart gives. */
    private inner class Running(val rig: ScanRig) : AutoCloseable {
        private val scope = CoroutineScope(Job())
        private val live = Library(rig.catalog, rig.catalog.changes, rig.catalog, MutableStateFlow(LockState.Idle), rig.dispatchers.library)
        val marks = Marks(
            rig.catalog, PhotoPreviews(rig.catalog, rig.files, rig.assembly.metadata, rig.assembly.previewMaker, rig.previews, UpperCaseUtf16PathKeys, scope),
        )
        val albums = Albums(rig.catalog, Clock { Instant.EPOCH })

        init {
            runBlocking { live.start(scope) }
        }

        /** Every change set has been taken in, and the snapshot then equals what a fresh load gives. */
        fun settled(): LibrarySnapshot = runBlocking {
            val fresh = CoroutineScope(Job())
            try {
                val loaded = Library(rig.catalog, rig.catalog.changes, rig.catalog, MutableStateFlow(LockState.Idle), rig.dispatchers.library)
                loaded.start(fresh)
                val expected = loaded.snapshot.value.copy(version = 0)
                val end = System.nanoTime() + 20_000_000_000
                while (live.snapshot.value.copy(version = 0) != expected && System.nanoTime() < end) delay(20)
                assertEquals(expected, live.snapshot.value.copy(version = 0))
            } finally {
                fresh.cancel()
            }
            live.snapshot.value
        }

        /** The names of the albums [photo] is shown in, once settled. */
        fun albumsOf(photo: PhotoId): Set<String> = settled().albums.values.filter { photo in it.photos }.map { it.name }.toSet()

        fun make(name: String, first: PhotoId? = null): Album = saved { albums.make(name, setOfNotNull(first)) }

        fun <T : Any> saved(save: suspend () -> SaveResult<T>): T = runBlocking { assertIs<SaveResult.Ok<T>>(save()).value }

        override fun close() = scope.cancel()
    }

    private fun idOf(rig: ScanRig, name: String, folder: Path = pictures): PhotoId = runBlocking {
        val drive = checkNotNull(rig.drives.driveAt(pictures)).identity
        rig.catalog.storedFilesIn(drive, folder.toString()).first { it.nameKey.value == name.uppercase() && it.presence == Presence.PRESENT }.id
    }

    private val both = setOf("Holiday", "Pets")

    /** Pictures with [names], dated photos, the first of them in two albums; then [body] with that photo's id. */
    private fun withPhotoInTwoAlbums(vararg names: String, body: Running.(PhotoId) -> Unit) {
        for ((i, name) in names.withIndex()) writeDatedPicture(pictures.resolve(name), taken, 320 + i, 240)
        ScanRig(temp.resolve("appdata"), listOf(temp)).use { rig ->
            rig.firstScan(rig.track(pictures))
            Running(rig).use { app ->
                val photo = idOf(rig, names[0])
                app.make("Holiday", photo)
                val pets = app.make("Pets")
                assertEquals(setOf(photo), app.saved { app.albums.add(pets.id, setOf(photo)) }.added)
                assertEquals(both, app.albumsOf(photo))
                app.body(photo)
                // And all of it holds after a restart.
                val before = app.settled().copy(version = 0)
                Running(rig).use { assertEquals(before, it.settled().copy(version = 0)) }
            }
        }
    }

    @Test
    fun `a photo taken out leaves its albums, and undo brings it back to them`(): Unit = withPhotoInTwoAlbums("a.jpg", "b.jpg") { photo ->
        val mark = saved { marks.takeOut(photo) }
        assertEquals(emptySet(), albumsOf(photo))
        assertEquals(both, settled().albums.values.map { it.name }.toSet(), "the albums stay")
        saved { marks.undo(mark) }
        assertEquals(both, albumsOf(photo))
    }

    @Test
    fun `a photo taken out and later marked as a photo, also after a restart, is in its albums again`(): Unit = withPhotoInTwoAlbums("a.jpg") { photo ->
        saved { marks.takeOut(photo) }
        Running(rig).use { restarted ->
            assertEquals(emptySet(), restarted.albumsOf(photo))
            restarted.saved { restarted.marks.markPhoto(photo) }
            assertEquals(both, restarted.albumsOf(photo))
        }
        assertEquals(both, albumsOf(photo))
    }

    @Test
    fun `a photo deleted and put back at the same place is in its albums again`(): Unit = withPhotoInTwoAlbums("a.jpg", "b.jpg") { photo ->
        val file = pictures.resolve("a.jpg")
        val kept = Files.move(file, Files.createDirectories(temp.resolve("Kept")).resolve("a.jpg"))
        rig.startupCheck()
        assertEquals(emptySet(), albumsOf(photo))
        Files.move(kept, file)
        rig.startupCheck()
        assertEquals(both, albumsOf(photo))
    }

    @Test
    fun `an edited photo with the same date taken stays in its albums`(): Unit = withPhotoInTwoAlbums("a.jpg") { photo ->
        writeDatedPicture(pictures.resolve("a.jpg"), taken, 500, 300)
        rig.startupCheck()
        assertTrue(photo in settled().photos)
        assertEquals(both, albumsOf(photo))
    }

    @Test
    fun `a photo that a check judges not a photo leaves its albums, and is in them again when judged a photo`(): Unit = withPhotoInTwoAlbums("a.jpg") { photo ->
        val file = pictures.resolve("a.jpg")
        // As small as an icon, but still the same image by its date.
        writeDatedPicture(file, taken, 48, 48)
        rig.startupCheck()
        assertFalse(photo in settled().photos, "judged not a photo")
        assertEquals(emptySet(), albumsOf(photo))
        writeDatedPicture(file, taken, 500, 300)
        rig.startupCheck()
        assertTrue(photo in settled().photos)
        assertEquals(both, albumsOf(photo))
    }

    @Test
    fun `a different photo put at the same place is in none of the albums`(): Unit = withPhotoInTwoAlbums("a.jpg") { photo ->
        writeDatedPicture(pictures.resolve("a.jpg"), "2020:05:06 07:08:09", 500, 300)
        rig.startupCheck()
        val new = settled().photos.keys.single()
        assertEquals(emptySet(), albumsOf(new))
        assertEquals(listOf(0, 0), settled().albums.values.map { it.photos.size })
    }

    @Test
    fun `a photo moved to another folder is a new photo there, in none of the albums`(): Unit = withPhotoInTwoAlbums("a.jpg", "b.jpg") { photo ->
        val inside = Files.createDirectories(pictures.resolve("Inside"))
        Files.move(pictures.resolve("a.jpg"), inside.resolve("a.jpg"))
        rig.startupCheck()
        val moved = idOf(rig, "a.jpg", inside)
        assertTrue(moved in settled().photos && photo !in settled().photos)
        assertEquals(emptySet(), albumsOf(moved))
        assertEquals(listOf(0, 0), settled().albums.values.map { it.photos.size })
    }

    @Test
    fun `taking a photo back out of one album by undo leaves it in the other, whatever happened since`(): Unit = withPhotoInTwoAlbums("a.jpg") { photo ->
        val pets = settled().albums.values.first { it.name == "Pets" }.id
        val mark = saved { marks.takeOut(photo) }
        assertEquals(true, saved { albums.undoAdd(pets, setOf(photo)) })
        saved { marks.undo(mark) }
        assertEquals(setOf("Holiday"), albumsOf(photo))
    }

    @Test
    fun `taking out, its undo, renaming and deleting are each followed by the library`(): Unit = withPhotoInTwoAlbums("a.jpg", "b.jpg") { photo ->
        val holiday = settled().albums.values.first { it.name == "Holiday" }.id
        val place = AlbumPlace(holiday, photo)
        assertEquals(true, saved { albums.takeOut(place) })
        assertEquals(setOf("Pets"), albumsOf(photo))
        assertEquals(true, saved { albums.undoTakeOut(place) })
        assertEquals(both, albumsOf(photo))
        assertEquals(true, saved { albums.rename(holiday, "Summer") })
        assertEquals(setOf("Summer", "Pets"), albumsOf(photo))
        assertEquals(true, saved { albums.delete(holiday) })
        assertEquals(setOf("Pets"), albumsOf(photo))
        assertEquals(2, settled().photos.size)
        assertEquals(emptySet(), make("Summer").photos)
        assertEquals(setOf("Pets"), albumsOf(photo))
    }

    @Test
    fun `undoing a take-out after the file has gone brings the photo back to the album with the file`(): Unit = withPhotoInTwoAlbums("a.jpg", "b.jpg") { photo ->
        val place = AlbumPlace(settled().albums.values.first { it.name == "Holiday" }.id, photo)
        saved { albums.takeOut(place) }
        val file = pictures.resolve("a.jpg")
        val kept = Files.move(file, Files.createDirectories(temp.resolve("Kept")).resolve("a.jpg"))
        rig.startupCheck()
        assertEquals(true, saved { albums.undoTakeOut(place) })
        assertEquals(emptySet(), albumsOf(photo))
        Files.move(kept, file)
        rig.startupCheck()
        assertEquals(both, albumsOf(photo))
    }

    @Test
    fun `a missing photo does not come back to an album deleted meanwhile`(): Unit = withPhotoInTwoAlbums("a.jpg", "b.jpg") { photo ->
        val file = pictures.resolve("a.jpg")
        val kept = Files.move(file, Files.createDirectories(temp.resolve("Kept")).resolve("a.jpg"))
        rig.startupCheck()
        saved { albums.delete(settled().albums.values.first { it.name == "Holiday" }.id) }
        Files.move(kept, file)
        rig.startupCheck()
        assertEquals(setOf("Pets"), albumsOf(photo))
    }

    @Test
    fun `changing albums reads and writes no original`(): Unit = withPhotoInTwoAlbums("a.jpg", "b.jpg") { photo ->
        rig.files.read.clear()
        val made = make("Garden", photo)
        saved { albums.undoAdd(made.id, setOf(photo)) }
        val pets = settled().albums.values.first { it.name == "Pets" }.id
        saved { albums.takeOut(AlbumPlace(pets, photo)) }
        saved { albums.undoTakeOut(AlbumPlace(pets, photo)) }
        saved { albums.rename(pets, "Cats") }
        saved { albums.delete(made.id) }
        settled()
        assertEquals(emptyList(), rig.files.read.toList())
    }
}
