package photopher.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.grouping.GroupKey
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.JobRunner
import photopher.core.ports.LockProgress
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.SystemClock
import photopher.core.ports.TargetSize
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import photopher.data.settings.SettingsJsonFile
import photopher.services.album.Albums
import photopher.services.gone.GoneFile
import photopher.services.gone.GoneFiles
import photopher.services.gone.GoneResult
import photopher.services.library.Library
import photopher.services.photo.CatalogPhotoFacts
import photopher.services.photo.PhotoAccess
import photopher.services.photo.PictureReader
import photopher.services.photo.Share
import photopher.services.review.Marks
import photopher.services.review.PhotoPreviews
import photopher.services.scan.Reachability
import photopher.services.settings.Prefs
import photopher.services.work.WorkQueue
import photopher.ui.browse.ShowByChoice
import photopher.ui.nav.NavState
import photopher.ui.photo.PhotoViewState
import photopher.ui.photo.PictureView
import photopher.ui.photo.SkiaPictureConverter
import photopher.ui.shell.AfterChange
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.GoneOnUse
import photopher.ui.shell.GroupEmptiedNotice
import photopher.ui.shell.MessagesState
import photopher.ui.shell.Notice
import photopher.ui.shell.OpenPhotoRemovedNotice
import photopher.ui.shell.PhotoFileGoneNotice
import photopher.ui.shell.PhotoUse
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * A photo whose file has gone, used just as a look for new photos starts or ends: over real files, catalog, library, scanner and work
 * queue, with the window's own state holders. Each photo gets one explanation, whichever of the two finds it first.
 */
@EnabledOnOs(OS.WINDOWS)
class GoneOnUseWiredTest {
    @TempDir
    lateinit var temp: Path

    private val pictures: Path get() = temp.resolve("Pictures")

    /** The only photo of the folder Party, the year 2024 and the month January 2024. */
    private val party: Path get() = pictures.resolve("Party").resolve("party.jpg")

    /** The two photos of Beach. */
    private val beach: List<Path> get() = listOf(1, 2).map { pictures.resolve("Beach").resolve("beach$it.jpg") }

    /** The real service. [before] runs when it is asked, [after] once it has answered. */
    private class Around(private val inner: GoneFiles) : GoneFiles {
        var before: suspend () -> Unit = {}
        var after: suspend () -> Unit = {}
        val answers = CopyOnWriteArrayList<SaveResult<GoneResult>>()
        override suspend fun markGone(id: PhotoId): SaveResult<GoneResult> {
            before()
            return inner.markGone(id).also { answers += it }.also { after() }
        }
    }

    private class KeepingClipboard : Clipboard {
        val put = CopyOnWriteArrayList<RgbaPicture>()
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put.also { put += picture }
    }

    private class App(
        val rig: ScanRig, val library: Library, val queue: WorkQueue, val scope: CoroutineScope, val nav: NavState, val view: PhotoViewState,
        val messages: MessagesState, val gone: Around, val clipboard: KeepingClipboard,
    ) {
        /** Every notice that was ever shown, in order; each was OK'd as soon as it was seen when [pressOk]. */
        val said = CopyOnWriteArrayList<Notice>()

        /** What the scan does in a look, or something around it. */
        var scanning: suspend (suspend () -> JobResult) -> JobResult = { it() }

        /** Runs [what] on the thread the state holders belong to. */
        fun <T> onMain(what: suspend () -> T): T = runBlocking { withContext(scope.coroutineContext.minusKey(Job)) { what() } }

        fun idOf(path: Path): PhotoId = library.snapshot.value.photos.values.single { it.fileName == path.fileName.toString() }.id

        /** Goes into the folder of [path], from the top. */
        fun goToFolderOf(path: Path) {
            val snapshot = library.snapshot.value
            val folder = snapshot.photos.getValue(idOf(path)).folder
            val top = snapshot.folders.getValue(folder).parent ?: folder
            onMain { nav.showTopLevelFolder(GroupKey.Folder(top)) }
            await("the folder") { nav.shown.value?.level?.key == GroupKey.Folder(top) }
            onMain { nav.open(GroupKey.Folder(folder)) }
            await("the folder's own level") { nav.shown.value?.level?.key == GroupKey.Folder(folder) }
        }

        fun open(path: Path) = idOf(path).let { id -> onMain { nav.openPhoto(id) } }

        /** Waits for what other threads bring about. */
        fun await(what: String, isSo: () -> Boolean) = runBlocking {
            assertNotNull(withTimeoutOrNull(20.seconds) { while (!onMainNow(isSo)) delay(5) }, "it never came to this: $what")
        }

        private suspend fun onMainNow(isSo: () -> Boolean) = withContext(scope.coroutineContext.minusKey(Job)) { isSo() }

        fun look(meanwhile: suspend () -> Unit = {}): LockOutcome = runBlocking {
            val outcome = async(start = CoroutineStart.UNDISPATCHED) { queue.outcomes.first() }
            queue.send(LockJob.LookForNewPhotos)
            meanwhile()
            withTimeout(60.seconds) { outcome.await() }
        }

        /** The kinds of news told so far, once nothing more is on its way; the end of a look is left out. */
        fun settled(): List<Notice> {
            runBlocking { delay(SETTLE) }
            return onMain { said.filter { it is OpenPhotoRemovedNotice || it is PhotoFileGoneNotice || it is GroupEmptiedNotice } }
        }

        fun presenceOf(id: PhotoId): Presence? = runBlocking { rig.catalog.image(id)?.presence }
    }

    private fun running(body: App.() -> Unit) {
        writeDatedPicture(party, "2024:01:02 10:15:30", 320, 240)
        beach.forEachIndexed { index, path -> writeDatedPicture(path, "2023:05:0${index + 1} 10:15:30", 320, 240 + index) }
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            // Stands in for the main thread: one at a time.
            val scope = CoroutineScope(Job() + rig.dispatchers.cpu.limitedParallelism(1))
            lateinit var app: App
            val scanner = object : JobRunner {
                override val kinds = rig.assembly.scanner.kinds
                override suspend fun run(job: LockJob, progress: LockProgress) = app.scanning { rig.assembly.scanner.run(job, progress) }
            }
            val queue = WorkQueue(listOf(scanner), SystemClock)
            val library = Library(rig.catalog, rig.catalog.changes, rig.catalog, queue.lockState, rig.dispatchers.library)
            try {
                runBlocking {
                    library.start(scope)
                    rig.previews.followCatalog(rig.catalog.changes, scope)
                }
                queue.start(scope, library)
                app = appOver(rig, library, queue, scope)
                app.await("the top level") { app.nav.shown.value != null }
                app.body()
            } finally {
                scope.cancel()
            }
        }
    }

    /** The window's state holders, wired as the window does. */
    private fun appOver(rig: ScanRig, library: Library, queue: WorkQueue, scope: CoroutineScope): App {
        val cpu = rig.dispatchers.cpu
        val grouping = Grouping(Locale.US)
        val reader = PictureReader(rig.catalog, rig.files, rig.assembly.metadata, rig.assembly.decoder)
        val pictures = PhotoAccess(reader, rig.files, scope)
        val clipboard = KeepingClipboard()
        val gone = Around(GoneFile(rig.catalog, rig.catalog, rig.files, Reachability(rig.files, rig.drives), UpperCaseUtf16PathKeys))
        val marks = Marks(rig.catalog, PhotoPreviews(rig.catalog, rig.files, rig.assembly.metadata, rig.assembly.previewMaker, rig.previews, UpperCaseUtf16PathKeys, scope))
        val messages = MessagesState()
        val prefs = runBlocking { Prefs.load(SettingsJsonFile(temp.resolve("settings.json"), rig.dispatchers.io)) }
        return runBlocking {
            withContext(scope.coroutineContext.minusKey(Job)) {
                val nav = NavState(library.snapshot, grouping, cpu, scope, ShowBy.FOLDER)
                val doublePress = DoublePressGuard(scope)
                val onUse = GoneOnUse(gone, nav, library.snapshot, grouping, messages, doublePress, cpu, scope)
                val view = PhotoViewState(
                    nav, library.snapshot, grouping, pictures, CatalogPhotoFacts(rig.catalog), Share(pictures, clipboard), onUse, marks,
                    Albums(rig.catalog, SystemClock), SkiaPictureConverter(cpu), messages, doublePress, TargetSize.FitWithin(800, 600), cpu, scope,
                )
                AfterChange(queue.outcomes, messages, nav, library.snapshot, grouping, ShowByChoice(prefs, nav, queue.lockState, scope), cpu, scope, view::filesChanged)
                App(rig, library, queue, scope, nav, view, messages, gone, clipboard).also { app -> app.scope.collectSaid(messages.notices, app) }
            }
        }
    }

    /** Notes each notice as it shows and presses its **OK** at once, so a second one of the same would show, and be noted, again. */
    private fun CoroutineScope.collectSaid(notices: Flow<List<Notice>>, app: App) {
        async {
            notices.collect { shown ->
                shown.forEach {
                    app.said += it
                    app.messages.dismiss(it)
                }
            }
        }
    }

    private fun gone(use: PhotoUse, path: Path) = PhotoFileGoneNotice(path.fileName.toString(), use, album = null)

    // ---- Without a lock ----

    @Test
    fun `opening a photo whose file has gone takes only that photo out, says so once, and a look afterwards says nothing more of it`() {
        running {
            goToFolderOf(beach[0])
            val (first, second) = beach.map(::idOf)
            beach.forEach(Files::delete)
            open(beach[0])
            assertEquals(listOf<Notice>(gone(PhotoUse.OPEN, beach[0])), settled())
            assertNull(nav.photo.value)
            assertEquals(Presence.MISSING to Presence.PRESENT, presenceOf(first) to presenceOf(second), "the next photo was read ahead, but she never went to it")
            assertTrue(first !in library.snapshot.value.photos && second in library.snapshot.value.photos)
            assertNull(runBlocking { rig.previews.get(first) }, "its preview was kept")

            // The look finds the other one gone: she isn't on it, but her group is empty now.
            look()
            assertEquals(listOf(gone(PhotoUse.OPEN, beach[0]), GroupEmptiedNotice), settled())
        }
    }

    @Test
    fun `stepping to a photo whose file has gone says it can't be shown, and she is back in the folder`() {
        running {
            goToFolderOf(beach[0])
            // Newest first.
            open(beach[1])
            await("its picture") { view.screen.value?.picture is PictureView.Shown }
            Files.delete(beach[0])
            assertEquals(emptyList(), settled(), "being beside it says nothing")
            onMain { view.next() }
            assertEquals(listOf<Notice>(gone(PhotoUse.SHOW, beach[0])), settled())
            assertNull(nav.photo.value)
        }
    }

    @Test
    fun `copying a photo whose file has gone copies nothing and says so, and she stays on the photo she has stepped to`() {
        running {
            goToFolderOf(beach[0])
            open(beach[1])
            await("its picture") { view.screen.value?.picture is PictureView.Shown }
            val copied = idOf(beach[1])
            Files.delete(beach[1])
            val held = CompletableDeferred<Unit>()
            gone.before = { held.await() }
            onMain { view.copy() }
            onMain { view.next() }
            held.complete(Unit)
            assertEquals(listOf<Notice>(gone(PhotoUse.COPY, beach[1])), settled())
            assertEquals(idOf(beach[0]), nav.photo.value?.photo)
            assertEquals(Presence.MISSING, presenceOf(copied))
            assertEquals(emptyList(), clipboard.put.toList())
        }
    }

    @Test
    fun `a file put back unchanged is the same photo again after a look, with nothing said`() {
        running {
            goToFolderOf(party)
            val id = idOf(party)
            val aside = temp.resolve("aside.jpg")
            Files.move(party, aside)
            open(party)
            assertEquals(listOf(gone(PhotoUse.OPEN, party), GroupEmptiedNotice), settled())
            Files.move(aside, party)
            look()
            assertEquals(id, idOf(party))
            assertEquals(2, settled().size)
            assertNotNull(runBlocking { rig.previews.get(id) }, "its preview was not made again")
        }
    }

    // ---- As a look starts, runs or ends ----

    @Test
    fun `a photo found gone after the look has started but before it gets there is told by the opening alone`() {
        running {
            goToFolderOf(party)
            Files.delete(party)
            val started = CompletableDeferred<Unit>()
            val marked = CompletableDeferred<Unit>()
            gone.before = { started.await() }
            gone.after = { marked.complete(Unit) }
            scanning = { scan ->
                // The library has been cleared for this look by now.
                started.complete(Unit)
                marked.await()
                scan()
            }
            open(party)
            look()
            assertEquals(listOf(gone(PhotoUse.OPEN, party), GroupEmptiedNotice), settled())
        }
    }

    @Test
    fun `a photo the look finds gone before the opening does is told by the look alone`() {
        running {
            goToFolderOf(party)
            Files.delete(party)
            val scanned = CompletableDeferred<Unit>()
            val asked = CompletableDeferred<Unit>()
            gone.before = {
                asked.complete(Unit)
                scanned.await()
            }
            scanning = { scan -> scan().also { scanned.complete(Unit) } }
            open(party)
            runBlocking { asked.await() }
            look()
            assertEquals(listOf(OpenPhotoRemovedNotice("party.jpg", null), GroupEmptiedNotice), settled())
            assertEquals(listOf<SaveResult<GoneResult>>(SaveResult.Ok(GoneResult.AlreadyGone)), gone.answers.toList())
        }
    }

    @Test
    fun `a photo that opening finds gone only as the look ends is told by the opening alone`() {
        running {
            goToFolderOf(party)
            val asked = CompletableDeferred<Unit>()
            val scanned = CompletableDeferred<Unit>()
            val marked = CompletableDeferred<Unit>()
            val aside = temp.resolve("aside.jpg")
            Files.move(party, aside)
            gone.before = {
                asked.complete(Unit)
                scanned.await()
            }
            gone.after = { marked.complete(Unit) }
            open(party)
            runBlocking { asked.await() }
            // There again while the look looks, and gone again before it has ended.
            Files.move(aside, party)
            scanning = { scan ->
                scan().also {
                    Files.delete(party)
                    scanned.complete(Unit)
                    marked.await()
                }
            }
            look()
            assertEquals(listOf(gone(PhotoUse.OPEN, party), GroupEmptiedNotice), settled())
        }
    }

    @Test
    fun `a photo whose file goes just after the look saw it changed is told by the reading after it alone`() {
        running {
            goToFolderOf(party)
            open(party)
            await("its picture") { view.screen.value?.picture is PictureView.Shown }
            writeDatedPicture(party, "2024:01:02 10:15:30", 240, 320)
            scanning = { scan -> scan().also { Files.delete(party) } }
            look()
            assertEquals(listOf(gone(PhotoUse.SHOW, party), GroupEmptiedNotice), settled())
            assertNull(nav.photo.value)
        }
    }

    @Test
    fun `opening or copying a photo at any moment around the start of a look brings one explanation`() {
        // Hardly any wait to well past a whole look, which takes some tens of milliseconds here.
        for (wait in listOf(0, 1, 2, 4, 7, 11, 16, 25, 40, 80)) {
            for (copying in listOf(false, true)) {
                deleteLibrary()
                running {
                    goToFolderOf(party)
                    if (copying) {
                        open(party)
                        await("its picture") { view.screen.value?.picture is PictureView.Shown }
                    }
                    Files.delete(party)
                    look(meanwhile = {
                        delay(wait.milliseconds)
                        if (copying) onMain { view.copy() } else library.snapshot.value.photos.values.find { it.fileName == "party.jpg" }?.let { onMain { nav.openPhoto(it.id) } }
                    })
                    val said = settled()
                    val which = "waiting $wait ms, ${if (copying) "copying" else "opening"}: $said"
                    // When the look was over before she could open it, there was nothing to open: only her group is gone.
                    val explanations = said.count { it is OpenPhotoRemovedNotice || it is PhotoFileGoneNotice }
                    assertTrue(explanations == 1 || !copying && explanations == 0 && gone.answers.isEmpty(), which)
                    assertEquals(1, said.count { it is GroupEmptiedNotice }, which)
                    assertNull(nav.photo.value, which)
                }
            }
        }
    }

    // ---- What is not gone ----

    @Test
    fun `with the whole chosen folder gone nothing is marked missing, and the photo is shown as damaged and copies nothing`() {
        running {
            goToFolderOf(party)
            val ids = library.snapshot.value.photos.keys
            Files.move(pictures, temp.resolve("Elsewhere"))
            open(party)
            await("the answer") { view.screen.value?.picture is PictureView.Damaged }
            assertEquals(listOf<SaveResult<GoneResult>>(SaveResult.Ok(GoneResult.FolderUnreachable)), gone.answers.toList())
            assertEquals(emptyList(), settled())
            assertTrue(ids.all { presenceOf(it) == Presence.PRESENT })
            Files.move(temp.resolve("Elsewhere"), pictures)
            onMain { view.back() }
            open(party)
            await("its picture") { view.screen.value?.picture is PictureView.Shown }
        }
    }

    @Test
    fun `a file another program holds, one that may not be read and a damaged one are not gone`() {
        running {
            goToFolderOf(beach[0])
            java.io.RandomAccessFile(beach[0].toFile(), "rw").use { file ->
                file.channel.lock().use {
                    open(beach[0])
                    await("the answer") { view.screen.value?.picture is PictureView.Damaged }
                }
            }
            withDenied(beach[1], "R") {
                onMain { view.previous() }
                await("the answer") { view.screen.value?.let { it.photo == idOf(beach[1]) && it.picture is PictureView.Damaged } == true }
            }
            onMain { view.back() }
            Files.write(beach[0], ByteArray(100))
            open(beach[0])
            await("the answer") { view.screen.value?.picture is PictureView.Damaged }
            assertEquals(emptyList(), settled())
            assertEquals(3, library.snapshot.value.photos.size)
        }
    }

    @Test
    fun `a file now stored only online has gone, and is never opened`() {
        running {
            goToFolderOf(party)
            rig.onlineOnly.add(party)
            open(party)
            // The guarded port is asked to read, and answers that nothing is there without opening it: the file is there and whole, so opening it would show it.
            assertEquals(listOf(gone(PhotoUse.OPEN, party), GroupEmptiedNotice), settled())
            assertTrue(Files.exists(party))
        }
    }

    private fun deleteLibrary() {
        for (folder in listOf(pictures, temp.resolve("appdata"))) assertTrue(!Files.exists(folder) || folder.toFile().deleteRecursively(), "could not clear $folder")
    }

    private companion object {
        /** Well past a publication and the regrouping after it. */
        val SETTLE = 400.milliseconds
    }
}
