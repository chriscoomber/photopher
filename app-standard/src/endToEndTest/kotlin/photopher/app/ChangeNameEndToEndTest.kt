package photopher.app

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.grouping.Grouping
import photopher.core.photo.PhotoId
import photopher.core.place.TrackedFolderId
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.tracking.AddCheck
import photopher.core.work.LockState
import photopher.services.review.Mark
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.seconds

/**
 * Changing the names of folders, end to end: the wired app root, real stores and Windows file ports over temp folders.
 *
 * `Pictures`, tracked through Welcome, holds `a.jpg`, two small icons that are left out, `Holidays\h.jpg` (tracked too) and
 * `w.jpg` in `Wedding`, tracked too, inside the hidden `Private`.
 */
class ChangeNameEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private val dispatchers = ProductionDispatchers.create()
    private val pictures by lazy { temp.resolve("lib").resolve("Pictures") }
    private val holidays get() = pictures.resolve("Holidays")
    private val wedding get() = pictures.resolve("Private").resolve("Wedding")

    private object NoClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    private fun <T> start(body: (StartedApp) -> T): T =
        WiredRun(temp.resolve("appdata"), listOf(KnownFolder(KnownFolderKind.PICTURES, pictures)), NoClipboard, dispatchers).start(body)

    private fun put(folder: Path, fixtureName: String, asName: String) {
        Files.createDirectories(folder)
        Files.write(folder.resolve(asName), fixture(fixtureName))
    }

    private fun StartedApp.add(path: Path) {
        val picked = assertIs<AddCheck.CanAdd>(runBlocking { parts.adding.checkAdd(path) }).picked
        assertIs<SaveResult.Ok<*>>(runBlocking { parts.adding.add(picked, path.fileName.toString()) })
        awaitScanEnd()
    }

    private fun StartedApp.rename(id: TrackedFolderId, name: String) = runBlocking {
        assertEquals(SaveResult.Ok(true), parts.naming.rename(id, name))
        assertEquals(LockState.Idle, parts.lockState.value)
        withTimeout(10.seconds) { parts.snapshot.first { library -> library.trackedFolders.any { it.name == name } } }
    }

    private fun StartedApp.leftOutHeadings() = runBlocking { parts.review.leftOut() }.map { it.heading }

    /** Everything a new name must leave as it was. */
    private fun StartedApp.allButNames() = parts.snapshot.value.let { library ->
        listOf(library.photos, library.folders, library.albums, library.leftOutCount, library.trackedFolders.associate { it.id to it.copy(name = "") })
    }

    @Test
    fun `new names show in the tiles and headings and hold after a restart, and everything else and every file stays as it was`() {
        put(pictures, "orientation/orientation-2.jpg", "a.jpg")
        put(pictures, "filter/clear/icon-128.png", "icon.png")
        put(pictures, "filter/clear/Screenshot (12).png", "Screenshot (12).png")
        put(holidays, "orientation/orientation-3.jpg", "h.jpg")
        put(wedding, "orientation/orientation-4.jpg", "w.jpg")
        Files.setAttribute(pictures.resolve("Private"), "dos:hidden", true)
        val before = survey(temp.resolve("lib"))

        val kept = start { app ->
            app.completeWelcome()
            app.add(holidays)
            app.add(wedding)
            val photo: PhotoId = app.parts.snapshot.value.photos.keys.first()
            assertIs<SaveResult.Ok<*>>(runBlocking { app.parts.albums.make("Best", setOf(photo)) })
            // A choice of her own: one of the left-out images is a photo.
            val chosen = runBlocking { app.parts.review.leftOut() }.flatMap { it.images }.first().id
            app.files.read.clear()
            assertIs<SaveResult.Ok<Mark>>(runBlocking { app.parts.marks.markPhoto(chosen) })
            runBlocking { withTimeout(10.seconds) { app.parts.snapshot.first { chosen in it.photos && it.albums.size == 1 } } }
            // Its preview is made in the background: that read is not the renaming's.
            runBlocking { withTimeout(10.seconds) { while (app.files.read.isEmpty()) delay(10) } }

            val same = app.allButNames()
            val ids = app.parts.snapshot.value.trackedFolders.associate { it.name to it.id }
            app.files.read.clear()
            app.files.listed.clear()
            app.rename(ids.getValue("Pictures"), "Zoo")
            app.rename(ids.getValue("Holidays"), "Trips")
            app.rename(ids.getValue("Wedding"), "Big day")
            assertEquals(listOf("Big day", "Zoo"), app.tiles().map { it.name })
            assertEquals(listOf("Zoo"), app.leftOutHeadings())
            assertEquals(same, app.allButNames())
            assertEquals(emptyList(), app.files.read + app.files.listed)
            same
        }
        start { app ->
            app.awaitScanEnd()
            val rows = Grouping(Locale.ENGLISH).chosenFolders(app.parts.snapshot.value)
            assertEquals(listOf("Big day" to null, "Trips" to "Zoo", "Zoo" to null), rows.map { it.folder.name to it.insideOf })
            assertEquals(listOf("Zoo"), app.leftOutHeadings())
            assertEquals(kept, app.allButNames())
            assertNotNull(app.parts.snapshot.value.albums.values.singleOrNull { it.name == "Best" && it.photos.size == 1 })
        }
        assertEquals(before, survey(temp.resolve("lib")))
    }
}
