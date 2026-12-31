package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.scan.AddedFolderSummary
import photopher.core.tracking.AddCheck
import photopher.core.tracking.PickedFolder
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Adding a folder at any time, end to end: the wired app root, real stores, natives and Windows file ports over
 * temp folders. The steps the add-a-folder screens take (check the picked folder, then add it under a name) are
 * called directly; the picker itself is the one part left out.
 *
 * The tree: `lib\Photos` holds `top.jpg` and `Pictures`, which is tracked through Welcome. `Pictures` holds
 * `a.jpg`, `Holidays\h.jpg` and the hidden `Private\Wedding\w.jpg`. `lib\Elsewhere` holds `e.jpg`.
 */
class AddFolderEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private val dispatchers = ProductionDispatchers.create()
    private val appData by lazy { temp.resolve("appdata") }
    private val lib by lazy { temp.resolve("lib") }
    private val photos get() = lib.resolve("Photos")
    private val pictures get() = photos.resolve("Pictures")
    private val holidays get() = pictures.resolve("Holidays")
    private val private get() = pictures.resolve("Private")
    private val wedding get() = private.resolve("Wedding")
    private val elsewhere get() = lib.resolve("Elsewhere")

    private object NoClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    private fun <T> start(body: (StartedApp) -> T): T =
        WiredRun(appData, listOf(KnownFolder(KnownFolderKind.PICTURES, pictures)), NoClipboard, dispatchers).start(body)

    private fun put(folder: Path, fixtureName: String, asName: String) {
        Files.createDirectories(folder)
        Files.write(folder.resolve(asName), fixture(fixtureName))
    }

    private fun makeTree() {
        put(photos, "orientation/orientation-1.jpg", "top.jpg")
        put(pictures, "orientation/orientation-2.jpg", "a.jpg")
        put(holidays, "orientation/orientation-3.jpg", "h.jpg")
        put(wedding, "orientation/orientation-4.jpg", "w.jpg")
        Files.setAttribute(private, "dos:hidden", true)
        put(elsewhere, "formats/pattern-lower.jpg", "e.jpg")
    }

    private fun catalog(query: String) = sqlOn(appData.resolve("catalog.db"), query) { it.getString(1) }

    /** Checks [path] as a picked folder: it must be one that can be added. */
    private fun StartedApp.picked(path: Path): PickedFolder =
        assertIs<AddCheck.CanAdd>(runBlocking { parts.adding.checkAdd(path) }, "$path can't be added").picked

    /**
     * Adds [path] under [name] and waits for its look to end; gives the summary the message after it is made from.
     * The outcome is listened for before the add, because the work queue keeps no outcome for later listeners.
     */
    private fun StartedApp.add(path: Path, name: String): AddedFolderSummary {
        val picked = picked(path)
        val scope = CoroutineScope(Dispatchers.IO)
        try {
            val outcome = scope.launchOutcome(this)
            assertIs<SaveResult.Ok<*>>(runBlocking { parts.adding.add(picked, name) })
            val finished = assertIs<LockOutcome.Finished>(runBlocking { withTimeout(60.seconds) { outcome.await() } })
            awaitScanEnd()
            return checkNotNull(finished.result.addedFolder) { "no summary for the added folder" }
        } finally {
            scope.cancel()
        }
    }

    private fun CoroutineScope.launchOutcome(app: StartedApp) = kotlinx.coroutines.CompletableDeferred<LockOutcome>().also { result ->
        launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            result.complete(app.parts.outcomes.first { it.job is LockJob.FolderAdded })
        }
    }

    private fun StartedApp.tileNames(): List<String> = tiles().map { it.name }.sorted()

    private fun StartedApp.tileCount(name: String): Int = tiles().single { it.name == name }.photoCount

    @Test
    fun `an added folder is tracked under its name with its drive, and its look finds its photos`() {
        makeTree()
        start { app ->
            app.completeWelcome()
            val summary = app.add(elsewhere, "Summer")
            assertEquals(AddedFolderSummary(photos = 1, alreadyInsideOf = null), summary)
            assertEquals(listOf("Pictures", "Summer"), app.tileNames())
        }
        val row = sqlOn(
            appData.resolve("catalog.db"),
            "SELECT tracked_folder.name, drive.identity, drive.label FROM tracked_folder JOIN drive ON drive.id = tracked_folder.drive_id " +
                "WHERE tracked_folder.path = '${elsewhere.toString().replace("'", "''")}'",
        ) { listOf(it.getString(1), it.getString(2), it.getString(3)) }.single()
        assertEquals("Summer", row[0])
        assertTrue(row[1].isNotBlank(), "no drive identity was recorded")
    }

    @Test
    fun `adding a folder opens and lists nothing outside the tracked folders, and reads only attributes on the way to it`() {
        makeTree()
        start { app ->
            app.completeWelcome()
            app.files.listed.clear()
            app.files.read.clear()
            app.files.attributesAsked.clear()
            app.add(elsewhere, "Elsewhere")
            app.add(holidays, "Holidays")
            val tracked = listOf(pictures, elsewhere)
            fun insideTracked(path: Path) = tracked.any { path.startsWith(it) }
            assertTrue(app.files.listed.isNotEmpty(), "nothing was listed")
            assertEquals(emptyList(), app.files.listed.filterNot(::insideTracked), "listed outside the tracked folders")
            assertEquals(emptyList(), app.files.read.filterNot(::insideTracked), "read outside the tracked folders")
            assertEquals(emptyList(), app.files.attributesAsked.filterNot(::insideTracked), "attributes asked outside the tracked folders")
            assertEquals(emptyList(), app.files.listed.filter { it.startsWith(photos) && !it.startsWith(pictures) })
        }
    }

    @Test
    fun `a folder inside a tracked folder whose walk reaches it shares its photos and changes no group`() {
        makeTree()
        start { app ->
            app.completeWelcome()
            val before = app.parts.snapshot.value.photos.keys
            val summary = app.add(holidays, "Holiday snaps")
            assertEquals("Pictures", summary.alreadyInsideOf?.name)
            assertEquals(listOf("Pictures"), app.tileNames())
            assertEquals(before, app.parts.snapshot.value.photos.keys, "the photos changed")
        }
        assertEquals(listOf("1"), catalog("SELECT reached_by_outer FROM tracked_folder WHERE name = 'Holiday snaps'"))
    }

    @Test
    fun `a folder inside a hidden folder of a tracked folder is a top-level group of its own, and the outer check keeps its rows`() {
        makeTree()
        start { app ->
            app.completeWelcome()
            assertEquals(2, app.tileCount("Pictures"))
            val summary = app.add(wedding, "Wedding")
            assertEquals(AddedFolderSummary(photos = 1, alreadyInsideOf = null), summary)
            assertEquals(listOf("Pictures", "Wedding"), app.tileNames())
            assertEquals(2, app.tileCount("Pictures"))
            assertEquals(1, app.tileCount("Wedding"))
        }
        // The next start checks Pictures, whose walk never enters the hidden folder.
        start { app -> app.awaitScanEnd() }
        assertEquals(listOf("present"), catalog("SELECT presence FROM image_file WHERE name_key = 'W.JPG'").map { it.lowercase() })
    }

    @Test
    fun `a folder around a tracked folder becomes the top-level group, with each photo once`() {
        makeTree()
        start { app ->
            app.completeWelcome()
            val summary = app.add(photos, "All photos")
            // top.jpg, a.jpg and h.jpg: the photos of Pictures, already known, count as the new folder's too.
            assertEquals(AddedFolderSummary(photos = 3, alreadyInsideOf = null), summary)
            assertEquals(listOf("All photos"), app.tileNames())
            assertEquals(3, app.tileCount("All photos"))
            assertEquals(3, app.parts.snapshot.value.photos.size)
        }
        assertEquals(listOf("1"), catalog("SELECT reached_by_outer FROM tracked_folder WHERE name = 'Pictures'"))
        assertEquals(listOf("3"), catalog("SELECT COUNT(*) FROM image_file"))
    }

    @Test
    fun `an outer walk marks an inner folder unreached when a folder between them becomes hidden, and reached again when it is visible`() {
        makeTree()
        start { app ->
            app.completeWelcome()
            app.add(holidays, "Holiday snaps")
        }
        Files.setAttribute(holidays, "dos:hidden", true)
        start { app -> app.awaitScanEnd() }
        assertEquals(listOf("0"), catalog("SELECT reached_by_outer FROM tracked_folder WHERE name = 'Holiday snaps'"))
        Files.setAttribute(holidays, "dos:hidden", false)
        start { app -> app.awaitScanEnd() }
        assertEquals(listOf("1"), catalog("SELECT reached_by_outer FROM tracked_folder WHERE name = 'Holiday snaps'"))
    }

    @Test
    fun `closing during an added folder's look leaves it tracked, and the next start finishes looking in it`() {
        makeTree()
        start { app -> app.completeWelcome() }
        start { app ->
            app.awaitScanEnd()
            val picked = app.picked(elsewhere)
            assertIs<SaveResult.Ok<*>>(runBlocking { app.parts.adding.add(picked, "Elsewhere") })
            // Closed at once, while the look is under way.
        }
        start { app ->
            app.awaitScanEnd()
            assertEquals(listOf("Elsewhere", "Pictures"), app.tileNames())
            assertEquals(1, app.tileCount("Elsewhere"))
        }
        assertEquals(listOf("1"), catalog("SELECT COUNT(*) FROM image_file WHERE name_key = 'E.JPG'"))
    }

    @Test
    fun `adding folders inside, around and inside a hidden folder, then a startup check, leave every file as it was`() {
        makeTree()
        val before = survey(lib)
        start { app ->
            app.completeWelcome()
            app.add(holidays, "Holiday snaps")
            app.add(wedding, "Wedding")
            app.add(photos, "All photos")
            app.add(elsewhere, "Elsewhere")
        }
        start { app -> app.awaitScanEnd() }
        val after = survey(lib)
        assertTrue(before.size >= 10, "the survey saw too little: ${before.keys}")
        assertEquals(before, after)
    }
}
