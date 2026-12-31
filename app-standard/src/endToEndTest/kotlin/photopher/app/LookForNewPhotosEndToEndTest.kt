package photopher.app

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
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
import photopher.core.work.LockKind
import photopher.core.work.LockOutcome
import photopher.core.work.LockState

/**
 * A look for new photos while Photopher is open, end to end: the wired app root, real natives, stores and Windows file ports, over temp folders.
 */
class LookForNewPhotosEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private val dispatchers = ProductionDispatchers.create()
    private val pictures get() = temp.resolve("known").resolve("Pictures")
    private val phone get() = temp.resolve("known").resolve("Phone")
    private val kept get() = temp.resolve("kept")

    private object NoClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    /** The app after its first look in Pictures (a, b, c and d in it) and Phone (e). */
    private fun opened(body: (StartedApp) -> Unit) {
        put(pictures, "formats/pattern-lower.jpg", "a.jpg")
        put(pictures, "formats/pattern-lower.png", "b.png")
        put(pictures, "formats/pattern-lower.heic", "c.heic")
        put(pictures.resolve("sub"), "orientation/orientation-1.jpg", "d.jpg")
        put(phone, "orientation/orientation-4.jpg", "e.jpg")
        Files.createDirectories(kept)
        val known = listOf(KnownFolder(KnownFolderKind.PICTURES, pictures), KnownFolder(KnownFolderKind.DESKTOP, phone))
        WiredRun(temp.resolve("appdata"), known, NoClipboard, dispatchers).start { app ->
            app.completeWelcome()
            body(app)
        }
    }

    private fun put(folder: Path, fixtureName: String, asName: String) {
        Files.createDirectories(folder)
        Files.write(folder.resolve(asName), fixture(fixtureName))
    }

    private fun StartedApp.look(): LockOutcome.Finished = runBlocking {
        val outcome = async(start = CoroutineStart.UNDISPATCHED) { parts.outcomes.first() }
        parts.lockJobs.send(LockJob.LookForNewPhotos)
        assertEquals(LockKind.LOOK_FOR_NEW_PHOTOS, assertIs<LockState.Locked>(parts.lockState.value).kind)
        assertIs<LockOutcome.Finished>(withTimeout(60.seconds) { outcome.await() })
    }

    private fun StartedApp.idOf(name: String): PhotoId = parts.snapshot.value.photos.values.single { it.fileName == name }.id

    private fun StartedApp.names(): Set<String> = parts.snapshot.value.photos.values.map { it.fileName }.toSet()

    @Test
    fun `it finds what was copied in, changed, replaced, deleted and put back, says so, and leaves every file as it was`() {
        opened { app ->
            val (a, c, d) = listOf("a.jpg", "c.heic", "d.jpg").map { app.idOf(it) }
            put(pictures, "orientation/orientation-5.jpg", "new.jpg")
            put(pictures, "filter/clear/icon-128.png", "icon.png")
            // The same date and camera, with bytes after the picture's end; then a picture with another date; then one kept aside.
            Files.write(pictures.resolve("a.jpg"), ByteArray(100), StandardOpenOption.APPEND)
            put(pictures, "heic/with-thumbnail.heic", "c.heic")
            Files.move(pictures.resolve("sub").resolve("d.jpg"), kept.resolve("d.jpg"))
            val filesBefore = survey(pictures, phone, kept)

            val first = app.look()
            assertEquals(filesBefore, survey(pictures, phone, kept), "the look changed, added or removed a file")
            assertEquals(2 to 1, first.result.newPhotos to first.result.newLeftOut, "new.jpg and the other picture; the icon")
            assertEquals(emptySet(), first.result.notReached)
            assertEquals(setOf("a.jpg", "b.png", "c.heic", "e.jpg", "new.jpg"), app.names())
            assertEquals(setOf(c, d), first.library.wentAway.map { it.id }.toSet())
            assertEquals(setOf(a), first.library.changed)
            val preview = runBlocking { app.parts.previews.get(a) }
            assertEquals(Files.size(pictures.resolve("a.jpg")), preview?.fingerprint?.sizeBytes, "its preview was not remade")

            Files.move(kept.resolve("d.jpg"), pictures.resolve("sub").resolve("d.jpg"))
            val second = app.look()
            assertEquals(0 to 0, second.result.newPhotos to second.result.newLeftOut, "a photo put back is not new")
            assertEquals(d, app.idOf("d.jpg"))
        }
    }

    @Test
    fun `a folder with another name on the computer now is said not to be reached, and keeps its photos`() {
        opened { app ->
            Files.move(phone, phone.resolveSibling("Old phone"))
            val outcome = app.look()
            val tracked = app.parts.snapshot.value.trackedFolders.single { it.path == phone.toString() }
            assertEquals(setOf(tracked.id), outcome.result.notReached)
            assertTrue("e.jpg" in app.names())
        }
    }

    @Test
    fun `nothing of a folder she has just stopped using comes back`() {
        opened { app ->
            val tracked = app.parts.snapshot.value.trackedFolders.single { it.path == phone.toString() }
            assertEquals(SaveResult.Ok(true), runBlocking { app.parts.stopping.stop(tracked.id) })
            app.files.listed.clear()
            app.look()
            assertEquals(emptyList(), app.files.listed.filter { it.startsWith(phone) })
            assertTrue("e.jpg" !in app.names())
            assertEquals(1, app.parts.snapshot.value.trackedFolders.size)
        }
        }
    }
