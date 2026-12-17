package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.files.DirEntry
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.grouping.GroupLevel
import photopher.core.grouping.GroupTile
import photopher.core.grouping.Grouping
import photopher.core.grouping.NameOrder
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.FileSystemPort
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.KnownFolders
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.TargetSize
import photopher.core.work.LockState
import photopher.data.AppDirs
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import photopher.platform.files.PlatformFiles
import photopher.services.photo.ImageResult
import photopher.ui.app.UiParts
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.sql.DriverManager
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * The first run, end to end: the wired app root over a temp app-data folder, the shipped natives, production
 * contexts and the real Windows file and drive ports, with known folders that are temp folders filled with the
 * committed fixture pictures. The services are driven through [UiParts]; no window is opened.
 */
class FirstRunEndToEndTest {
    @TempDir
    lateinit var temp: Path

    private val dispatchers = ProductionDispatchers.create()
    private val appData by lazy { temp.resolve("appdata") }
    private val known by lazy { temp.resolve("known") }

    private val pictures get() = known.resolve("Pictures")
    private val desktop get() = known.resolve("Desktop")
    private val downloads get() = known.resolve("Downloads")

    private fun fixture(name: String): ByteArray =
        checkNotNull(FirstRunEndToEndTest::class.java.getResourceAsStream("/fixtures/$name")) { "fixture $name is missing" }.use { it.readAllBytes() }

    private fun put(folder: Path, fixtureName: String, asName: String = fixtureName.substringAfterLast('/')) {
        Files.createDirectories(folder)
        Files.write(folder.resolve(asName), fixture(fixtureName))
    }

    /** Pictures (with nested folders, mixed extension case and a hidden folder), Desktop (one photo and a damaged one); Downloads is never made. */
    private fun makeKnownFolders() {
        for (ext in listOf("jpg", "png", "heic", "webp")) put(pictures, "formats/pattern-lower.$ext")
        for (ext in listOf("JPG", "PNG", "HEIC", "WEBP")) put(pictures.resolve("2020").resolve("trip"), "formats/pattern-upper.$ext")
        put(pictures.resolve("hidden-away"), "formats/pattern-lower.jpg", "secret.jpg")
        Files.setAttribute(pictures.resolve("hidden-away"), "dos:hidden", true)
        put(desktop, "orientation/orientation-1.jpg")
        put(desktop, "problems/truncated.jpg")
        // A folder beside the known ones that nothing tracks: it must never be touched.
        put(known.resolve("Untracked"), "formats/pattern-lower.jpg")
    }

    /** A clipboard that keeps the size of each picture put on it: the tests never touch the computer's clipboard. */
    private class RecordingClipboard : Clipboard {
        val pictures: MutableList<Pair<Int, Int>> = java.util.Collections.synchronizedList(mutableListOf())

        override suspend fun putImage(picture: RgbaPicture): ClipboardResult {
            pictures += picture.width to picture.height
            return ClipboardResult.Put
        }
    }

    private val clipboard = RecordingClipboard()

    /** A file port that records every call that reaches it, in front of the real guarded one. */
    private class Recording(private val inner: FileSystemPort) : FileSystemPort {
        val listed = ConcurrentLinkedQueue<Path>()
        val read = ConcurrentLinkedQueue<Path>()
        val attributesAsked = ConcurrentLinkedQueue<Path>()
        override suspend fun list(dir: Path): ListResult = inner.list(dir).also { listed.add(dir) }
        override suspend fun read(path: Path): FileResult<ByteArray> = inner.read(path).also { read.add(path) }
        override suspend fun attributes(path: Path): FileResult<DirEntry> = inner.attributes(path).also { attributesAsked.add(path) }
    }

    private class FixedKnownFolders(private val folders: List<KnownFolder>) : KnownFolders {
        override suspend fun suggested(): List<KnownFolder> = folders
        override suspend fun syncRoots(): List<Path> = emptyList()
        override suspend fun pictures(): Path? = folders.firstOrNull()?.path
    }

    /** One start of the app, like one run: opened by the root and closed when [body] ends, as closing the window does. */
    private fun <T> start(body: (Started) -> T): T {
        // The launcher's bootstrap makes the app-data folder before the root opens the stores.
        Files.createDirectories(appData)
        val dirs = assertNotNull(AppDirs.of(appData, System::getProperty), "the shipped resources folder is not set")
        NativeLibraryPaths.configure(dirs.nativeDir)
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        lateinit var recording: Recording
        val platform = PlatformParts(
            files = { allowed: AllowedPlaces -> Recording(PlatformFiles.forOs(OsFamily.WINDOWS, dispatchers.io, allowed)).also { recording = it } },
            drives = PlatformPorts.drives(OsFamily.WINDOWS, dispatchers.io),
            knownFolders = FixedKnownFolders(
                listOf(
                    KnownFolder(KnownFolderKind.PICTURES, pictures),
                    KnownFolder(KnownFolderKind.DESKTOP, desktop),
                    KnownFolder(KnownFolderKind.DOWNLOADS, downloads),
                ),
            ),
            clipboard = clipboard,
            viewTarget = TargetSize.FitWithin(1920, 1080),
        )
        val root = AppRoot(dirs, dispatchers, UpperCaseUtf16PathKeys, ProductionOpeners(UpperCaseUtf16PathKeys, dispatchers), platform)
        try {
            val result = runBlocking { root.open(appScope) }
            val opened = assertIs<RootOpenResult.Opened>(result, "the app did not open: $result")
            return body(Started(opened.parts, recording, dirs))
        } finally {
            appScope.cancel()
            root.close()
        }
    }

    private class Started(val parts: UiParts, val files: Recording, val dirs: AppDirs) {
        /** Completes Welcome with every suggestion and waits for the first scan to end. */
        fun completeWelcome() = runBlocking {
            val suggestions = parts.tracking.suggestions()
            assertIs<SaveResult.Ok<Unit>>(parts.welcome.complete(suggestions))
            awaitScanEnd()
        }

        /** The lock is on before the call that sent the job returns, so Idle means the scan is over. */
        fun awaitScanEnd() = runBlocking {
            withTimeout(60.seconds) { parts.lockState.first { it is LockState.Idle } }
            // The library publishes its last change a moment after the lock ends; wait for it to settle.
            delay(600)
        }

        private val grouping = Grouping(NameOrder.forLocale(Locale.US))

        fun tiles(): List<GroupTile> = grouping.topLevel(parts.snapshot.value).tiles

        /** The level a tile opens, from the current snapshot. */
        fun inside(tile: GroupTile): GroupLevel = assertNotNull(grouping.level(parts.snapshot.value, tile.key), "${tile.name} opens no level")
    }

    /** Reads the catalog file with plain SQL, so the check does not depend on the classes under test. */
    private fun <T> sql(query: String, read: (java.sql.ResultSet) -> T): List<T> =
        DriverManager.getConnection("jdbc:sqlite:${appData.resolve("catalog.db")}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery(query).use { rows -> buildList { while (rows.next()) add(read(rows)) } }
            }
        }

    @Test
    fun `a first start shows Welcome with the existing suggested folders`() {
        makeKnownFolders()
        start { app ->
            assertTrue(app.parts.startOnWelcome)
            val suggestions = runBlocking { app.parts.tracking.suggestions() }
            // Downloads does not exist on this temp "computer", so it is left out.
            assertEquals(listOf(pictures, desktop), suggestions.map { it.path })
            assertEquals(listOf("Pictures", "Desktop"), suggestions.map { it.name })
            assertEquals(1, suggestions.map { it.drive.identity }.toSet().size)
        }
    }

    @Test
    fun `completing Welcome tracks the folders and the first scan finds their photos`() {
        makeKnownFolders()
        start { app ->
            app.completeWelcome()

            // Eight in Pictures (the hidden folder's photo is not found) and one in Desktop (its truncated one is skipped).
            val tiles = app.tiles()
            assertEquals(listOf("Desktop", "Pictures"), tiles.map { it.name })
            assertEquals(listOf(1, 8), tiles.map { it.photoCount })
            assertEquals(listOf(desktop.toString(), pictures.toString()), tiles.map { it.place })
            assertEquals(9, app.parts.snapshot.value.photos.size)
            assertEquals(listOf(Triple(desktop.resolve("truncated.jpg").toString(), "FILE", "DAMAGED")), sql("SELECT path, kind, reason FROM skipped_item ORDER BY path") { Triple(it.getString(1), it.getString(2), it.getString(3)) })
            assertEquals(2, sql("SELECT COUNT(*) FROM tracked_folder") { it.getInt(1) }.single())
            assertEquals(9, sql("SELECT COUNT(*) FROM image_file") { it.getInt(1) }.single())
        }
        // Every photo has its small preview.
        assertEquals(9, DriverManager.getConnection("jdbc:sqlite:${appData.resolve("previews.db")}").use { c ->
            c.createStatement().use { s -> s.executeQuery("SELECT COUNT(*) FROM preview").use { it.next(); it.getInt(1) } }
        })
    }

    @Test
    fun `the folders found can be browsed into, with a folder holding only one sub-folder combined with it`() {
        makeKnownFolders()
        val levels = { app: Started ->
            val inPictures = app.inside(app.tiles().single { it.name == "Pictures" })
            // Pictures holds four photos and 2020, which holds nothing but trip: one tile for the two.
            assertEquals(listOf("2020 › trip"), inPictures.tiles.map { it.name })
            assertEquals(4, inPictures.photos.size)
            assertEquals(listOf("Pictures"), inPictures.path.map { it.name })
            val inTrip = app.inside(inPictures.tiles.single())
            assertEquals(listOf("Pictures", "2020 › trip"), inTrip.path.map { it.name })
            assertEquals(pictures.resolve("2020").resolve("trip").toString(), inTrip.place)
            assertEquals(4, inTrip.photos.size)
        }
        start { app ->
            app.completeWelcome()
            levels(app)
        }
        // The same levels come from the catalog's folder rows after a restart.
        start(levels)
    }

    @Test
    fun `after a restart Welcome is not shown and the same tiles come from the catalog`() {
        makeKnownFolders()
        val firstTiles = start { app ->
            app.completeWelcome()
            app.tiles()
        }
        assertEquals(2, firstTiles.size)

        start { app ->
            assertFalse(app.parts.startOnWelcome)
            assertEquals(firstTiles, app.tiles())
            assertTrue(app.files.read.isEmpty(), "a restart read files by itself")
            assertTrue(app.files.listed.isEmpty(), "a restart listed folders by itself")
        }
    }

    @Test
    fun `not now is remembered across a restart with nothing tracked`() {
        makeKnownFolders()
        start { app ->
            assertTrue(app.parts.startOnWelcome)
            assertIs<SaveResult.Ok<Unit>>(runBlocking { app.parts.welcome.skip() })
        }
        start { app ->
            assertFalse(app.parts.startOnWelcome)
            assertEquals(emptyList(), app.tiles())
            assertEquals(0, app.parts.snapshot.value.trackedFolders.size)
        }
        assertEquals(0, sql("SELECT COUNT(*) FROM tracked_folder") { it.getInt(1) }.single())
    }

    @Test
    fun `closing on Welcome tracks nothing and Welcome shows again`() {
        makeKnownFolders()
        start { app ->
            assertTrue(app.parts.startOnWelcome)
            runBlocking { app.parts.tracking.suggestions() }
        }
        start { app -> assertTrue(app.parts.startOnWelcome) }
        assertEquals(0, sql("SELECT COUNT(*) FROM tracked_folder") { it.getInt(1) }.single())
        assertEquals(0, sql("SELECT welcome_completed FROM app_state") { it.getInt(1) }.single())
    }

    @Test
    fun `no file outside the tracked folders is opened, apart from existence checks of the suggested folders`() {
        makeKnownFolders()
        start { app ->
            app.completeWelcome()
            val tracked = listOf(pictures, desktop)
            fun insideTracked(path: Path) = tracked.any { path.startsWith(it) }

            assertTrue(app.files.listed.isNotEmpty() && app.files.read.isNotEmpty(), "the scan did nothing")
            assertEquals(emptyList(), app.files.listed.filterNot(::insideTracked), "listed outside the tracked folders")
            assertEquals(emptyList(), app.files.read.filterNot(::insideTracked), "read outside the tracked folders")
            val suggested = listOf(pictures, desktop, downloads)
            assertEquals(
                emptyList(),
                app.files.attributesAsked.filterNot { it in suggested || insideTracked(it) },
                "attributes asked for places that are neither suggested folders nor inside a tracked folder",
            )
            assertEquals(emptyList(), app.files.listed.filter { it.startsWith(known.resolve("Untracked")) })
            assertEquals(emptyList(), app.files.read.filter { it.startsWith(known.resolve("Untracked")) })
        }
    }

    @Test
    fun `a first scan, then opening and copying every photo, leaves every original unchanged and adds no file`() {
        makeKnownFolders()
        fun survey(): Map<String, List<Any>> = listOf(pictures, desktop, known.resolve("Untracked")).flatMap { folder ->
            Files.walk(folder).use { stream ->
                stream.toList().map { path ->
                    val isFile = Files.isRegularFile(path)
                    folder.parent.relativize(path).toString() to listOf<Any>(
                        isFile,
                        if (isFile) MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)).joinToString("") { "%02x".format(it) } else "",
                        if (isFile) Files.size(path) else -1L,
                        Files.getLastModifiedTime(path).toMillis().takeIf { isFile } ?: -1L,
                    )
                }
            }
        }.toMap()

        val before = survey()
        var shown = 0
        start { app ->
            app.completeWelcome()
            val ids = app.parts.snapshot.value.photos.keys.sortedBy { it.value }
            runBlocking {
                app.parts.pictures.prefetch(ids, app.parts.viewTarget)
                for (id in ids) {
                    if (app.parts.pictures.load(id, app.parts.viewTarget) is ImageResult.Loaded) shown++
                    assertNotNull(app.parts.facts.facts(id), "no details for $id")
                    app.parts.sharing.copy(id)
                }
            }
        }
        val after = survey()

        assertTrue(before.size >= 15, "the survey saw too little: ${before.keys}")
        assertEquals(before, after)
        // Every photo but the cut-off one opens, and each that opens is copied.
        assertTrue(shown >= 8, "only $shown photos opened")
        assertEquals(shown, clipboard.pictures.size, "copied pictures")
    }
}
