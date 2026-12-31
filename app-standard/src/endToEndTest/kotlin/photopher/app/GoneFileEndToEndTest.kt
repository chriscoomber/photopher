package photopher.app

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.PhotoId
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import photopher.services.gone.GoneResult
import photopher.services.photo.CopyResult
import photopher.services.photo.ImageResult
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Photos and images left out whose files have gone, opened, shown and copied, end to end: the wired app root, real natives, stores and
 * Windows file ports, over temp folders. No file is ever changed by it.
 */
class GoneFileEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private val dispatchers = ProductionDispatchers.create()
    private val pictures get() = temp.resolve("known").resolve("Pictures")
    private val kept get() = temp.resolve("kept")
    private val copied = CopyOnWriteArrayList<RgbaPicture>()

    private fun put(folder: Path, fixtureName: String, asName: String) {
        Files.createDirectories(folder)
        Files.write(folder.resolve(asName), fixture(fixtureName))
    }

    private fun <T> run(body: (StartedApp) -> T): T {
        val clipboard = object : Clipboard {
            override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put.also { copied += picture }
        }
        return WiredRun(temp.resolve("appdata"), listOf(KnownFolder(KnownFolderKind.PICTURES, pictures)), clipboard, dispatchers).start(body)
    }

    /** The app after its first look in Pictures: a, b, c and d are photos, icon.png is left out, and the album Best holds a and b. */
    private fun opened(body: (StartedApp) -> Unit) {
        put(pictures, "formats/pattern-lower.jpg", "a.jpg")
        put(pictures, "formats/pattern-lower.png", "b.png")
        put(pictures, "orientation/orientation-1.jpg", "c.jpg")
        put(pictures, "formats/pattern-lower.heic", "d.heic")
        put(pictures, "filter/clear/icon-128.png", "icon.png")
        Files.createDirectories(kept)
        run { app ->
            app.completeWelcome()
            runBlocking { assertIs<SaveResult.Ok<*>>(app.parts.albums.make("Best", setOf(app.idOf("a.jpg"), app.idOf("b.png")))) }
            body(app)
        }
    }

    private fun StartedApp.idOf(name: String): PhotoId = parts.snapshot.value.photos.values.single { it.fileName == name }.id

    private fun StartedApp.album(): Set<PhotoId> = parts.snapshot.value.albums.values.single().photos

    private fun StartedApp.load(id: PhotoId): ImageResult = runBlocking { parts.pictures.load(id, parts.viewTarget) }

    private fun StartedApp.markGone(id: PhotoId): SaveResult<GoneResult> = runBlocking { parts.gone.markGone(id) }

    private fun StartedApp.awaitPhotos(ids: Set<PhotoId>) = runBlocking {
        withTimeout(20.seconds) { parts.snapshot.first { it.photos.keys == ids } }
    }

    private fun StartedApp.look() = runBlocking {
        val outcome = async(start = CoroutineStart.UNDISPATCHED) { parts.outcomes.first() }
        parts.lockJobs.send(LockJob.LookForNewPhotos)
        assertIs<LockOutcome.Finished>(withTimeout(60.seconds) { outcome.await() })
    }

    @Test
    fun `photos found gone on opening and copying, and an image on showing, leave the library, and are back after a look or a restart when their files are`() {
        lateinit var ids: List<PhotoId>
        opened { app ->
            ids = listOf("a.jpg", "b.png", "c.jpg", "d.heic").map { app.idOf(it) }
            val (a, b, c, d) = ids
            val icon = runBlocking { app.parts.review.leftOut(emptySet()) }.single().images.single().id
            assertIs<ImageResult.Loaded>(app.load(a))
            for (name in listOf("a.jpg", "b.png", "icon.png")) Files.move(pictures.resolve(name), kept.resolve(name))
            Files.write(pictures.resolve("c.jpg"), fixture("problems/random-bytes.jpg"))
            val before = survey(pictures, kept)
            app.files.attributesAsked.clear()

            assertEquals(ImageResult.NotThere, app.load(a))
            assertEquals(SaveResult.Ok(GoneResult.MarkedMissing("a.jpg")), app.markGone(a))
            assertEquals(CopyResult.NotThere, runBlocking { app.parts.sharing.copy(b) })
            assertEquals(SaveResult.Ok(GoneResult.MarkedMissing("b.png")), app.markGone(b))
            assertEquals(SaveResult.Ok(GoneResult.AlreadyGone), app.markGone(b), "only one says so")
            assertEquals(ImageResult.NotThere, runBlocking { app.parts.review.show(icon, app.parts.viewTarget) })
            assertEquals(SaveResult.Ok(GoneResult.MarkedMissing("icon.png")), app.markGone(icon))
            assertEquals(ImageResult.Damaged, app.load(c))
            assertEquals(SaveResult.Ok(GoneResult.StillThere), app.markGone(c), "a damaged file is there")

            assertEquals(emptyList(), copied.toList())
            app.awaitPhotos(setOf(c, d))
            assertEquals(emptySet(), app.album())
            assertEquals(0, app.parts.snapshot.value.leftOutCount)
            assertTrue(app.files.attributesAsked.none { it == pictures.resolve("d.heic") }, "another photo was checked")
            assertEquals(before, survey(pictures, kept), "a file was changed, added or removed")

            Files.move(kept.resolve("a.jpg"), pictures.resolve("a.jpg"))
            val outcome = app.look()
            assertEquals(0, outcome.result.newPhotos, "a photo put back is not new")
            app.awaitPhotos(setOf(a, c, d))
            assertEquals(setOf(a), app.album())
        }
        val (a, b, c, d) = ids
        for (name in listOf("b.png", "icon.png")) Files.move(kept.resolve(name), pictures.resolve(name))
        val before = survey(pictures, kept)
        run { app ->
            app.awaitScanEnd()
            app.awaitPhotos(setOf(a, b, c, d))
            assertEquals(setOf(a, b), app.album())
            assertEquals(1, app.parts.snapshot.value.leftOutCount)
        }
        assertEquals(before, survey(pictures, kept))
    }

    @Test
    fun `with the whole folder under another name nothing is taken out`() {
        opened { app ->
            val all = app.parts.snapshot.value.photos.keys
            Files.move(pictures, pictures.resolveSibling("Old pictures"))
            for (id in all) {
                assertEquals(ImageResult.NotThere, app.load(id))
                assertEquals(SaveResult.Ok(GoneResult.FolderUnreachable), app.markGone(id))
            }
            assertEquals(all, app.parts.snapshot.value.photos.keys)
        }
    }
}
