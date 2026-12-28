package photopher.app

import kotlinx.coroutines.runBlocking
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
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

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
    fun `a library of the previous build is started afresh once, its images judged, and Show by kept`() {
        mixedFolder()
        start { app ->
            app.completeWelcome()
            assertIs<SaveResult.Ok<Unit>>(runBlocking { app.parts.prefs.update { it.copy(showBy = ShowBy.CAMERA) } })
        }
        // As the previous build left it: its generation, and every image a photo.
        val catalog = appData.resolve("catalog.db")
        DriverManager.getConnection("jdbc:sqlite:$catalog").use { connection ->
            connection.createStatement().use {
                it.executeUpdate("UPDATE image_file SET auto_verdict = 'PHOTO'")
                it.executeUpdate("UPDATE store_meta SET generation = 2")
            }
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
