package photopher.app

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.album.Album
import photopher.core.files.FileResult
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.place.TrackedFolderId
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.tracking.AddCheck
import photopher.core.tracking.PickedFolder
import photopher.core.tracking.StopImpact
import photopher.core.work.LockState
import photopher.services.review.Mark
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Stopping to use folders, end to end: the wired app root, real stores and Windows file ports over temp folders. Each run starts
 * the app again, whose check of the folders would bring back what should have gone, or lose what should have stayed.
 *
 * `Pictures`, tracked through Welcome, holds `a.jpg`, `b.jpg`, two small icons that are left out, `Holidays` with `h.jpg`, `i.jpg`
 * and a third icon, `Holidays\Day\d.jpg`, and `w.jpg` in `Wedding`, inside the hidden `Private`. The others are tracked by the tests.
 */
class StopFolderEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private val dispatchers = ProductionDispatchers.create()
    private val lib by lazy { temp.resolve("lib") }
    private val pictures get() = lib.resolve("Pictures")
    private val holidays get() = pictures.resolve("Holidays")
    private val day get() = holidays.resolve("Day")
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

    private fun makeTree() {
        put(pictures, "orientation/orientation-1.jpg", "a.jpg")
        put(pictures, "orientation/orientation-2.jpg", "b.jpg")
        put(pictures, "filter/clear/icon-128.png", "icon.png")
        put(pictures, "filter/clear/Screenshot (12).png", "Screenshot (12).png")
        put(holidays, "orientation/orientation-3.jpg", "h.jpg")
        put(holidays, "orientation/orientation-4.jpg", "i.jpg")
        put(holidays, "filter/clear/icon-128.png", "holiday icon.png")
        put(day, "orientation/orientation-5.jpg", "d.jpg")
        put(wedding, "orientation/orientation-6.jpg", "w.jpg")
        Files.setAttribute(pictures.resolve("Private"), "dos:hidden", true)
    }

    private fun StartedApp.check(path: Path): PickedFolder = assertIs<AddCheck.CanAdd>(runBlocking { parts.adding.checkAdd(path) }).picked

    private fun StartedApp.add(path: Path) {
        val picked = check(path)
        assertIs<SaveResult.Ok<*>>(runBlocking { parts.adding.add(picked, path.fileName.toString()) })
        awaitScanEnd()
    }

    private val StartedApp.library: LibrarySnapshot get() = parts.snapshot.value

    private fun StartedApp.idOf(folder: Path): TrackedFolderId = library.trackedFolders.single { it.path == folder.toString() }.id

    private fun StartedApp.impact(folder: Path): StopImpact = assertNotNull(runBlocking { parts.stopping.stopImpact(library, idOf(folder)) })

    /** Stops using [folder], and checks that no lock was on and no file or folder was looked at for it. */
    private fun StartedApp.stop(folder: Path) = runBlocking {
        val id = idOf(folder)
        listOf(files.read, files.listed, files.attributesAsked).forEach { it.clear() }
        assertEquals(SaveResult.Ok(true), parts.stopping.stop(id))
        assertEquals(LockState.Idle, parts.lockState.value)
        withTimeout(10.seconds) { parts.snapshot.first { library -> library.trackedFolders.none { it.id == id } } }
        assertEquals(emptyList(), files.read + files.listed + files.attributesAsked)
    }

    /** The names of the photos shown, from the catalog, as the library doesn't hold them as written. */
    private fun StartedApp.photoNames(photos: Collection<PhotoId> = library.photos.keys): Set<String> = photos.map { id ->
        catalog("SELECT name FROM image_file WHERE id = ${id.value}").single()
    }.toSet()

    private fun catalog(query: String) = sqlOn(temp.resolve("appdata").resolve("catalog.db"), query) { it.getString(1) }

    private fun StartedApp.photo(name: String): PhotoId = PhotoId(catalog("SELECT id FROM image_file WHERE name = '$name'").single().toLong())

    private fun StartedApp.album(name: String, vararg photos: String): Album =
        assertIs<SaveResult.Ok<Album>>(runBlocking { parts.albums.make(name, photos.map { photo(it) }.toSet()) }).value.also { made ->
            runBlocking { withTimeout(10.seconds) { parts.snapshot.first { made.id in it.albums } } }
        }

    /** Says that the left-out image [name] is a photo, and waits until it is shown with its preview, which is made by reading it. */
    private fun StartedApp.sayIsPhoto(name: String) {
        val id = photo(name)
        assertIs<SaveResult.Ok<Mark>>(runBlocking { parts.marks.markPhoto(id) })
        runBlocking { withTimeout(10.seconds) { parts.snapshot.first { id in it.photos } } }
        awaitPreviewsOf(library.photos.keys)
    }

    /** The names of the images she has made a choice about. */
    private fun choices(): Set<String> = catalog("SELECT name FROM image_file WHERE user_verdict IS NOT NULL").toSet()

    /** Previews are stored and deleted in the background: waits until there is one for each of [photos], and for no other. */
    private fun awaitPreviewsOf(photos: Set<PhotoId>) {
        fun stored() = sqlOn(temp.resolve("appdata").resolve("previews.db"), "SELECT photo_id FROM preview") { PhotoId(it.getLong(1)) }.toSet()
        val end = System.nanoTime() + 10.seconds.inWholeNanoseconds
        while (stored() != photos && System.nanoTime() < end) Thread.sleep(20)
        assertEquals(photos, stored(), "the photos with a preview")
    }

    private fun StartedApp.tileNames() = tiles().map { it.name }

    /** All the library says, but for its version, which starts again with the app. */
    private fun StartedApp.said() = library.copy(version = 0)

    /** Starts the app again: after its check of the folders the library says exactly [said]. */
    private fun assertHoldsAfterRestart(said: LibrarySnapshot) = start { app ->
        app.awaitScanEnd()
        assertEquals(said, app.said())
    }

    @Test
    fun `stopping the outer folder leaves the chosen one inside it with its photos, albums, choices and missing photos`() {
        makeTree()
        put(pictures, "orientation/orientation-7.jpg", "lost.jpg")
        start { app ->
            app.completeWelcome()
            app.add(holidays)
            app.album("Best", "a.jpg", "h.jpg", "i.jpg", "lost.jpg")
            app.album("Only pictures", "b.jpg")
            app.album("Only lost", "lost.jpg")
            listOf("icon.png", "holiday icon.png").forEach { app.sayIsPhoto(it) }
        }
        val away = temp.resolve("i.jpg")
        Files.move(holidays.resolve("i.jpg"), away)
        Files.delete(pictures.resolve("lost.jpg"))
        val said = start { app ->
            app.awaitScanEnd()
            val before = survey(lib)
            awaitPreviewsOf(listOf("a.jpg", "b.jpg", "icon.png", "h.jpg", "d.jpg", "holiday icon.png").map { app.photo(it) }.toSet())
            val impact = app.impact(pictures)
            // The missing photo would go too, but she can't see it, so neither it nor the album with only it is spoken of.
            assertEquals("missing", catalog("SELECT presence FROM image_file WHERE name = 'lost.jpg'").single().lowercase())
            assertEquals(listOf(2, true), listOf(impact.photosInAlbums, impact.forgetsChoices))
            assertEquals(setOf("Best", "Only pictures"), impact.albums.map { app.library.albums.getValue(it).name }.toSet())
            assertEquals(listOf("Holidays"), impact.staying.map { it.name })
            app.stop(pictures)

            assertEquals(listOf("Holidays"), app.tileNames())
            assertEquals(setOf("h.jpg", "d.jpg", "holiday icon.png"), app.photoNames())
            assertEquals(setOf(setOf(app.photo("h.jpg")), emptySet()), app.library.albums.values.map { it.photos }.toSet())
            assertEquals(0, app.library.leftOutCount)
            for (gone in listOf(pictures.resolve("a.jpg"), wedding.resolve("w.jpg"))) assertEquals(FileResult.Refused, runBlocking { app.files.read(gone) })
            assertIs<FileResult.Ok<*>>(runBlocking { app.files.read(holidays.resolve("h.jpg")) })
            assertEquals(emptyList(), catalog("SELECT name FROM image_file WHERE name = 'lost.jpg'"))
            assertEquals(setOf("holiday icon.png"), choices())
            awaitPreviewsOf(listOf("h.jpg", "d.jpg", "holiday icon.png").map { app.photo(it) }.toSet())
            assertEquals(before, survey(lib))
            app.said()
        }
        assertHoldsAfterRestart(said)
        // The missing photo of the folder that stayed is still known, with its album.
        Files.move(away, holidays.resolve("i.jpg"))
        start { app ->
            app.awaitScanEnd()
            assertEquals(setOf("h.jpg", "i.jpg"), app.photoNames(app.library.albums.values.single { it.name == "Best" }.photos))
        }
    }

    @Test
    fun `stopping a folder shown inside another changes nothing but its row, also in the middle of three`() {
        makeTree()
        start { app ->
            app.completeWelcome()
            app.add(holidays)
            app.add(day)
            app.album("Best", "a.jpg", "h.jpg", "d.jpg")
            val before = app.said()
            val impact = app.impact(holidays)
            assertEquals(listOf("Pictures", 0, false, 0), listOf(impact.stillInside?.name, impact.photosInAlbums, impact.forgetsChoices, impact.staying.size))
            app.stop(holidays)
            assertEquals(before.copy(trackedFolders = before.trackedFolders.filter { it.path != holidays.toString() }), app.said())
            assertEquals("Pictures", app.impact(day).stillInside?.name)
            assertIs<FileResult.Ok<*>>(runBlocking { app.files.read(holidays.resolve("h.jpg")) })
            app.said()
        }.let(::assertHoldsAfterRestart)
        // And then the outermost, which the innermost is now right inside of.
        start { app ->
            app.awaitScanEnd()
            app.stop(pictures)
            assertEquals(listOf("Day"), app.tileNames())
            assertEquals(setOf("d.jpg"), app.photoNames())
            app.said()
        }.let(::assertHoldsAfterRestart)
    }

    @Test
    fun `stopping the outermost of three keeps the middle one whole`() {
        makeTree()
        start { app ->
            app.completeWelcome()
            app.add(holidays)
            app.add(day)
            app.stop(pictures)
            assertEquals(listOf("Holidays"), app.tileNames())
            assertEquals(setOf("h.jpg", "i.jpg", "d.jpg"), app.photoNames())
            assertNull(app.impact(holidays).stillInside)
            assertEquals("Holidays", app.impact(day).stillInside?.name)
            app.said()
        }.let(::assertHoldsAfterRestart)
    }

    @Test
    fun `stopping the innermost of three changes nothing but its row`() {
        makeTree()
        put(day, "filter/clear/icon-128.png", "day icon.png")
        start { app ->
            app.completeWelcome()
            app.add(holidays)
            app.add(day)
            app.album("Best", "a.jpg", "h.jpg", "d.jpg")
            app.sayIsPhoto("day icon.png")
            val before = app.said()
            assertEquals("Holidays", app.impact(day).stillInside?.name)
            app.stop(day)
            assertEquals(before.copy(trackedFolders = before.trackedFolders.filter { it.path != day.toString() }), app.said())
            assertEquals(setOf("day icon.png"), choices())
            assertIs<FileResult.Ok<*>>(runBlocking { app.files.read(day.resolve("d.jpg")) })
            assertEquals("Pictures", app.impact(holidays).stillInside?.name)
            app.said()
        }.let(::assertHoldsAfterRestart)
    }

    @Test
    fun `a folder and one inside a hidden folder of it leave each other alone, whichever is stopped`() {
        makeTree()
        put(wedding, "filter/clear/icon-128.png", "wedding icon.png")
        start { app ->
            app.completeWelcome()
            app.add(wedding)
            app.album("Best", "a.jpg", "w.jpg")
            listOf("icon.png", "wedding icon.png").forEach { app.sayIsPhoto(it) }
            assertTrue(app.impact(pictures).forgetsChoices && app.impact(wedding).forgetsChoices)
            assertEquals(emptyList(), app.impact(pictures).staying)
            assertEquals(listOf(1, null), app.impact(wedding).let { listOf(it.photosInAlbums, it.stillInside) })
            app.stop(wedding)
            assertEquals(listOf("Pictures"), app.tileNames())
            assertEquals(setOf("a.jpg"), app.photoNames(app.library.albums.values.single().photos))
            assertEquals(setOf("icon.png"), choices())
            assertTrue(app.photo("icon.png") in app.library.photos)
            app.said()
        }.let(::assertHoldsAfterRestart)
        start { app ->
            app.awaitScanEnd()
            app.add(wedding)
            app.sayIsPhoto("wedding icon.png")
            val album = app.library.albums.keys.single()
            assertIs<SaveResult.Ok<*>>(runBlocking { app.parts.albums.add(album, setOf(app.photo("w.jpg"))) })
            runBlocking { withTimeout(10.seconds) { app.parts.snapshot.first { it.albums.getValue(album).photos.size == 2 } } }
            app.stop(pictures)
            assertEquals(listOf("Wedding"), app.tileNames())
            assertEquals(setOf("w.jpg", "wedding icon.png"), app.photoNames())
            assertEquals(setOf("w.jpg"), app.photoNames(app.library.albums.getValue(album).photos))
            assertEquals(setOf("wedding icon.png"), choices())
            app.said()
        }.let(::assertHoldsAfterRestart)
    }

    @Test
    fun `added again it asks for a name, its photos are in no album and every image is judged afresh`() {
        makeTree()
        start { app ->
            app.completeWelcome()
            app.album("Best", "a.jpg")
            assertIs<SaveResult.Ok<Mark>>(runBlocking { app.parts.marks.markPhoto(app.photo("icon.png")) })
            app.awaitScanEnd()
            val leftOut = app.library.leftOutCount
            app.stop(pictures)
            assertEquals(0, app.library.photos.size + app.library.folders.size + app.library.trackedFolders.size + app.library.leftOutCount)
            assertEquals(listOf("0", "0", "0", "0"), listOf("image_file", "folder", "album_photo", "drive").map { catalog("SELECT COUNT(*) FROM $it").single() })
            assertEquals("Pictures", app.check(pictures).filledName)
            app.add(pictures)
            assertEquals(emptySet(), app.library.albums.values.single().photos)
            assertEquals(leftOut + 1, app.library.leftOutCount, "the icon she had said is a photo is one again only when she says so again")
            assertTrue("a.jpg" in app.photoNames())
            app.said()
        }.let(::assertHoldsAfterRestart)
    }

    @Test
    fun `a folder that has gone from the computer can be stopped`() {
        makeTree()
        start { app ->
            app.completeWelcome()
            app.add(holidays)
        }
        pictures.toFile().deleteRecursively()
        start { app ->
            app.awaitScanEnd()
            app.stop(pictures)
            app.stop(holidays)
            assertEquals(0, app.library.trackedFolders.size + app.library.photos.size)
            app.said()
        }.let(::assertHoldsAfterRestart)
    }
}
