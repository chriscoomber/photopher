package photopher.app

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.PhotoId
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.work.LockKind
import photopher.core.work.LockState
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The startup check, end to end: a first run over temp known folders, changes made to the files while Photopher
 * is closed, and the next start finding them. The wired app root, real natives, stores and Windows file ports.
 */
class StartupCheckEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private val dispatchers = ProductionDispatchers.create()
    private val appData by lazy { temp.resolve("appdata") }
    private val known by lazy { temp.resolve("known") }
    private val pictures get() = known.resolve("Pictures")
    private val desktop get() = known.resolve("Desktop")
    private val untracked get() = known.resolve("Untracked")

    private object NoClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    private fun <T> start(body: (StartedApp) -> T): T = WiredRun(
        appData,
        listOf(KnownFolder(KnownFolderKind.PICTURES, pictures), KnownFolder(KnownFolderKind.DESKTOP, desktop)),
        NoClipboard,
        dispatchers,
    ).start(body)

    private fun put(folder: Path, fixtureName: String, asName: String) {
        Files.createDirectories(folder)
        Files.write(folder.resolve(asName), fixture(fixtureName))
    }

    /** Pictures: four photos and a sub-folder with two; Desktop: one. All dated 2021-06-15 14:30 by one camera. */
    private fun makeKnownFolders() {
        put(pictures, "formats/pattern-lower.jpg", "a.jpg")
        put(pictures, "formats/pattern-lower.png", "b.png")
        put(pictures, "formats/pattern-lower.heic", "c.heic")
        put(pictures, "orientation/orientation-3.jpg", "g.jpg")
        put(pictures.resolve("sub"), "orientation/orientation-1.jpg", "d.jpg")
        put(pictures.resolve("sub"), "orientation/orientation-2.jpg", "e.jpg")
        put(desktop, "orientation/orientation-4.jpg", "f.jpg")
        Files.createDirectories(untracked)
    }

    private fun catalog(query: String) = sqlOn(appData.resolve("catalog.db"), query) { it.getString(1) }

    /** The ID of the row for [name] in the folder [folder], or null when there is none. */
    private fun idOf(folder: Path, name: String): Long? = sqlOn(
        appData.resolve("catalog.db"),
        "SELECT image_file.id FROM image_file JOIN folder ON folder.id = image_file.folder_id " +
            "WHERE folder.path_key = '${folder.toString().uppercase()}' AND image_file.name_key = '${name.uppercase()}'",
    ) { it.getLong(1) }.singleOrNull()

    private fun presenceOf(id: Long): String? = catalog("SELECT presence FROM image_file WHERE id = $id").singleOrNull()

    /** The file size the stored preview of [id] was made for, or null when it has none. */
    private fun previewSizeOf(id: Long): Long? =
        sqlOn(appData.resolve("previews.db"), "SELECT size_bytes FROM preview WHERE photo_id = $id") { it.getLong(1) }.singleOrNull()

    private fun firstRun() = start { app -> app.completeWelcome() }

    @Test
    fun `the next start finds what was added, deleted, changed and moved while Photopher was closed`() {
        makeKnownFolders()
        firstRun()
        val a = idOf(pictures, "a.jpg")!!
        val b = idOf(pictures, "b.png")!!
        val c = idOf(pictures, "c.heic")!!
        val d = idOf(pictures.resolve("sub"), "d.jpg")!!
        val e = idOf(pictures.resolve("sub"), "e.jpg")!!

        // While closed: one added, one deleted, one changed with the same date and camera (bytes after the
        // picture's end), one replaced by a picture with another date, one moved to another folder, one moved out.
        put(pictures, "orientation/orientation-5.jpg", "new.jpg")
        Files.delete(pictures.resolve("sub").resolve("e.jpg"))
        Files.write(pictures.resolve("a.jpg"), ByteArray(100) { 0 }, StandardOpenOption.APPEND)
        put(pictures, "heic/with-thumbnail.heic", "c.heic")
        Files.move(pictures.resolve("sub").resolve("d.jpg"), pictures.resolve("d.jpg"))
        Files.move(pictures.resolve("b.png"), untracked.resolve("b.png"))

        start { app ->
            val lock = assertIs<LockState.Locked>(app.parts.lockState.value, "the startup check's lock was not on at start")
            assertEquals(LockKind.STARTUP_CHECK, lock.kind)
            app.awaitScanEnd()
            val photos = app.parts.snapshot.value.photos

            val added = idOf(pictures, "new.jpg")
            assertTrue(added != null && PhotoId(added) in photos, "the added photo is not shown")

            assertEquals("MISSING", presenceOf(e), "the deleted photo is not missing")
            assertTrue(PhotoId(e) !in photos, "the deleted photo is still shown")
            assertEquals(null, previewSizeOf(e), "the deleted photo's preview was kept")

            assertEquals(a, idOf(pictures, "a.jpg"), "the photo changed with the same date and camera got a new ID")
            assertEquals(Files.size(pictures.resolve("a.jpg")), previewSizeOf(a), "its preview was not remade")

            val newC = idOf(pictures, "c.heic")!!
            assertNotEquals(c, newC, "the photo with another date kept its ID")
            assertEquals(null, presenceOf(c), "the replaced photo's row is still there")
            assertTrue(PhotoId(newC) in photos && PhotoId(c) !in photos)

            val movedD = idOf(pictures, "d.jpg")!!
            assertNotEquals(d, movedD)
            assertEquals("MISSING", presenceOf(d), "the moved photo's old row is not missing")
            assertTrue(PhotoId(movedD) in photos)

            assertEquals("MISSING", presenceOf(b), "the photo moved out is not missing")
            assertTrue(PhotoId(b) !in photos)

            // Pictures: a, c, g, new.jpg, d (moved up); its sub-folder now holds nothing shown.
            val tile = app.tiles().single { it.name == "Pictures" }
            assertEquals(5, tile.photoCount)
            assertTrue(PhotoId(e) !in tile.collage && PhotoId(b) !in tile.collage, "a gone photo is still in the collage")
            assertEquals(emptyList(), app.files.read.filter { it.startsWith(untracked) }, "a file outside the tracked folders was read")
        }
    }

    @Test
    fun `startup checks after files are added, changed, replaced, deleted, put back and moved leave every file as it was`() {
        makeKnownFolders()
        firstRun()
        fun everything() = survey(pictures, desktop, untracked, temp.resolve("kept"))
        Files.createDirectories(temp.resolve("kept"))

        // Added, changed in place, replaced by another picture, deleted (kept aside to put back), moved, moved out.
        put(pictures, "orientation/orientation-5.jpg", "new.jpg")
        Files.write(pictures.resolve("a.jpg"), ByteArray(100) { 0 }, StandardOpenOption.APPEND)
        put(pictures, "heic/with-thumbnail.heic", "c.heic")
        Files.move(pictures.resolve("g.jpg"), temp.resolve("kept").resolve("g.jpg"))
        Files.move(pictures.resolve("sub").resolve("d.jpg"), pictures.resolve("d.jpg"))
        Files.move(pictures.resolve("b.png"), untracked.resolve("b.png"))
        val afterChanges = everything()
        start { app -> app.awaitScanEnd() }
        assertEquals(afterChanges, everything(), "the startup check changed, added or removed a file")

        // Put back.
        Files.move(temp.resolve("kept").resolve("g.jpg"), pictures.resolve("g.jpg"))
        val afterPuttingBack = everything()
        start { app -> app.awaitScanEnd() }
        assertEquals(afterPuttingBack, everything(), "the startup check changed, added or removed a file")
        assertTrue(afterPuttingBack.size >= 12, "the survey saw too little: ${afterPuttingBack.keys}")
    }

    @Test
    fun `a photo put back where it was comes back with its old ID`() {
        makeKnownFolders()
        firstRun()
        val g = idOf(pictures, "g.jpg")!!
        val kept = temp.resolve("kept.jpg")
        Files.move(pictures.resolve("g.jpg"), kept)
        start { app -> app.awaitScanEnd() }
        assertEquals("MISSING", presenceOf(g))

        Files.move(kept, pictures.resolve("g.jpg"))
        start { app ->
            app.awaitScanEnd()
            assertEquals("PRESENT", presenceOf(g))
            assertTrue(PhotoId(g) in app.parts.snapshot.value.photos)
            assertEquals(Files.size(pictures.resolve("g.jpg")), previewSizeOf(g), "its preview was not made again")
        }
    }

    @Test
    fun `closing during the first scan, the next start finishes it with each photo once`() {
        makeKnownFolders()
        start { app ->
            val suggestions = runBlocking { app.parts.tracking.suggestions() }
            assertIs<SaveResult.Ok<Unit>>(runBlocking { app.parts.welcome.complete(suggestions) })
            // Closed at once, while the first scan is under way.
        }
        start { app ->
            app.awaitScanEnd()
            assertEquals(7, app.parts.snapshot.value.photos.size)
        }
        assertEquals(listOf("7"), catalog("SELECT COUNT(*) FROM image_file"))
        assertEquals(listOf("7"), sqlOn(appData.resolve("previews.db"), "SELECT COUNT(*) FROM preview") { it.getString(1) })
    }

    @Test
    fun `with nothing changed the next start reads no photo and leaves the library as it was`() {
        makeKnownFolders()
        val before = start { app ->
            app.completeWelcome()
            app.parts.snapshot.value.photos
        }
        start { app ->
            app.awaitScanEnd()
            assertEquals(before, app.parts.snapshot.value.photos)
            assertEquals(emptyList(), app.files.read.toList())
        }
    }
}
