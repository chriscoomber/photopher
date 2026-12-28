package photopher.app

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.album.AlbumPlace
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Albums, end to end: the wired app root over temp folders. No window is opened. */
@EnabledOnOs(OS.WINDOWS)
class AlbumsEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private val appData by lazy { temp.resolve("appdata") }
    private val pictures by lazy { temp.resolve("Pictures") }

    private object NoClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    private fun <T> start(body: (StartedApp) -> T): T =
        WiredRun(appData, listOf(KnownFolder(KnownFolderKind.PICTURES, pictures)), NoClipboard, ProductionDispatchers.create()).start(body)

    private fun <T : Any> saved(save: suspend () -> SaveResult<T>): T = runBlocking { assertIs<SaveResult.Ok<T>>(save()).value }

    @Test
    fun `making albums, adding photos and undoing leave every original unchanged, and the albums are there after a restart`() {
        Files.createDirectories(pictures)
        for (name in listOf("orientation/orientation-1.jpg", "orientation/orientation-6.jpg", "formats/pattern-lower.heic")) {
            Files.write(pictures.resolve(name.substringAfterLast('/')), fixture(name))
        }
        val before = survey(pictures)
        val (first, second) = start { app ->
            app.completeWelcome()
            val albums = app.parts.albums
            val photos = app.parts.snapshot.value.photos.keys.sortedBy { it.value }
            assertEquals(3, photos.size)
            val empty = saved { albums.make("Pets") }
            val holiday = saved { albums.make("Holiday", photos[0]) }
            assertEquals(true, saved { albums.add(AlbumPlace(holiday.id, photos[1])) })
            assertEquals(true, saved { albums.add(AlbumPlace(empty.id, photos[2])) })
            assertEquals(true, saved { albums.undoAdd(AlbumPlace(empty.id, photos[2])) })
            photos[0] to photos[1]
        }
        assertEquals(before, survey(pictures))
        start { app ->
            app.awaitScanEnd()
            assertEquals(emptyList(), app.files.read.toList(), "the startup check opened a file")
            val albums = app.parts.snapshot.value.albums.values.associate { it.name to it.photos }
            assertEquals(mapOf("Pets" to emptySet(), "Holiday" to setOf(first, second)), albums)
        }
        assertEquals(before, survey(pictures))
    }

    @Test
    fun `taking photos out, renaming and deleting albums leave every original unchanged, and hold after a restart`() {
        Files.createDirectories(pictures)
        for (name in listOf("orientation/orientation-1.jpg", "orientation/orientation-6.jpg", "formats/pattern-lower.heic")) {
            Files.write(pictures.resolve(name.substringAfterLast('/')), fixture(name))
        }
        val before = survey(pictures)
        val expected = start { app ->
            app.completeWelcome()
            val albums = app.parts.albums
            val photos = app.parts.snapshot.value.photos.keys.sortedBy { it.value }
            assertEquals(3, photos.size)
            val holiday = saved { albums.make("Holiday", photos[0]) }
            val pets = saved { albums.make("Pets", photos[0]) }
            for (photo in photos.drop(1)) saved { albums.add(AlbumPlace(holiday.id, photo)) }
            assertEquals(true, saved { albums.takeOut(AlbumPlace(holiday.id, photos[0])) })
            assertEquals(true, saved { albums.takeOut(AlbumPlace(holiday.id, photos[1])) })
            assertEquals(true, saved { albums.undoTakeOut(AlbumPlace(holiday.id, photos[1])) })
            assertEquals(true, saved { albums.rename(holiday.id, "Summer") })
            assertEquals(true, saved { albums.delete(pets.id) })
            // A new album with a name that is free again holds nothing of the old one.
            saved { albums.make("Pets") }
            mapOf("Summer" to photos.drop(1).toSet(), "Pets" to emptySet())
        }
        assertEquals(before, survey(pictures))
        start { app ->
            app.awaitScanEnd()
            assertEquals(emptyList(), app.files.read.toList(), "the startup check opened a file")
            assertEquals(3, app.parts.snapshot.value.photos.size)
            assertEquals(expected, app.parts.snapshot.value.albums.values.associate { it.name to it.photos })
        }
        assertEquals(before, survey(pictures))
    }
}
