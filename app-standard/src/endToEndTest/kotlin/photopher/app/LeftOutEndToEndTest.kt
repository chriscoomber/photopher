package photopher.app

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.grouping.ShowBy
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.services.photo.ImageResult
import photopher.services.review.Mark
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Images that aren't photos, end to end: the wired app root over temp folders. No window is opened. */
@EnabledOnOs(OS.WINDOWS)
class LeftOutEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private val appData by lazy { temp.resolve("appdata") }
    private val pictures by lazy { temp.resolve("Pictures") }

    private object NoClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    private fun <T> start(body: (StartedApp) -> T): T =
        WiredRun(appData, listOf(KnownFolder(KnownFolderKind.PICTURES, pictures)), NoClipboard, ProductionDispatchers.create()).start(body)

    private fun put(fixtureName: String, folder: Path = pictures) {
        Files.createDirectories(folder)
        Files.write(folder.resolve(fixtureName.substringAfterLast('/')), fixture(fixtureName))
    }

    /** Two photos, and three images that aren't: a screenshot, an icon and, in a folder of its own, a sticker. */
    private fun mixedFolder() {
        put("orientation/orientation-1.jpg")
        put("formats/pattern-lower.heic")
        put("filter/clear/Screenshot (12).png")
        put("filter/clear/icon-128.png")
        put("filter/clear/STK-20240102-WA0003.webp", pictures.resolve("Stickers"))
    }

    @Test
    fun `opening the left-out images and showing every one leaves every original unchanged and stores no preview`() {
        mixedFolder()
        val before = survey(pictures)
        start { app ->
            app.completeWelcome()
            assertEquals(3, app.parts.snapshot.value.leftOutCount)
            val images = runBlocking { app.parts.review.leftOut() }.flatMap { it.images }
            assertEquals(3, images.size)
            for (image in images) {
                assertIs<ImageResult.Loaded>(runBlocking { app.parts.review.show(image.id, app.parts.viewTarget) }, image.fileName)
            }
        }
        start { app ->
            app.awaitScanEnd()
            assertEquals(3, app.parts.snapshot.value.leftOutCount)
            assertEquals(emptyList(), app.files.read.toList(), "the startup check opened a file")
        }
        assertEquals(before, survey(pictures))
        assertEquals(2, sqlOn(appData.resolve("previews.db"), "SELECT COUNT(*) FROM preview") { it.getInt(1) }.single())
    }

    @Test
    fun `every kind of mark and undo leaves every original unchanged, and the marks hold after a restart`() {
        mixedFolder()
        val before = survey(pictures)
        val kept = start { app ->
            app.completeWelcome()
            val marks = app.parts.marks
            val images = runBlocking { app.parts.review.leftOut() }.flatMap { it.images }.associate { it.fileName to it.id }
            val icon = images.getValue("icon-128.png")
            val screenshot = images.getValue("Screenshot (12).png")
            val sticker = images.getValue("STK-20240102-WA0003.webp")
            val photo = app.parts.snapshot.value.photos.keys.first()
            fun marked(mark: suspend () -> SaveResult<Mark>): Mark = runBlocking { assertIs<SaveResult.Ok<Mark>>(mark()).value }
            fun undone(mark: Mark) = assertEquals(SaveResult.Ok(true), runBlocking { marks.undo(mark) })
            // Each kind of mark, undone and then made for good.
            undone(marked { marks.markPhoto(icon) })
            undone(marked { marks.markNotPhotos(listOf(icon, screenshot)) })
            undone(marked { marks.takeOut(photo) })
            marked { marks.markPhoto(sticker) }
            marked { marks.markNotPhotos(listOf(icon, screenshot)) }
            marked { marks.takeOut(photo) }
            runBlocking {
                withTimeout(20.seconds) {
                    while (app.parts.previews.get(sticker) == null || app.parts.previews.get(photo) != null) delay(20)
                }
            }
            sticker to photo
        }
        val (sticker, photo) = kept
        start { app ->
            app.awaitScanEnd()
            assertEquals(emptyList(), app.files.read.toList(), "the startup check opened a file")
            val library = app.parts.snapshot.value
            assertEquals(2, library.photos.size)
            assertTrue(sticker in library.photos && photo !in library.photos)
            assertEquals(1, library.leftOutCount)
            assertEquals(listOf(photo), runBlocking { app.parts.review.leftOut() }.flatMap { it.images }.map { it.id })
        }
        assertEquals(before, survey(pictures))
        assertEquals(2, sqlOn(appData.resolve("previews.db"), "SELECT COUNT(*) FROM preview") { it.getInt(1) }.single())
    }

    @Test
    fun `a library of the previous build is started afresh once, its images judged, and Show by kept`() {
        mixedFolder()
        start { app ->
            app.completeWelcome()
            assertIs<SaveResult.Ok<Unit>>(runBlocking { app.parts.prefs.update { it.copy(showBy = ShowBy.CAMERA) } })
        }
        // As the previous build left it: its generation, and nothing else that this build would keep.
        val catalog = appData.resolve("catalog.db")
        DriverManager.getConnection("jdbc:sqlite:$catalog").use { connection ->
            connection.createStatement().use { it.executeUpdate("UPDATE store_meta SET generation = 3") }
        }
        start { app ->
            assertTrue(app.parts.startOnWelcome, "Welcome shows again")
            assertEquals(0, app.parts.snapshot.value.photos.size)
            assertEquals(ShowBy.CAMERA, app.parts.prefs.settings.value.showBy)
            app.completeWelcome()
            assertEquals(2, app.parts.snapshot.value.photos.size)
            assertEquals(3, app.parts.snapshot.value.leftOutCount)
        }
        start { app ->
            assertFalse(app.parts.startOnWelcome, "only once")
            assertEquals(3, app.parts.snapshot.value.leftOutCount)
        }
    }
}
