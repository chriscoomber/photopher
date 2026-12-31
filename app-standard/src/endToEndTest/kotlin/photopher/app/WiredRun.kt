package photopher.app

import kotlinx.coroutines.CoroutineScope
import photopher.platform.picker.NoFolderPicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import photopher.core.concurrency.AppDispatchers
import photopher.core.files.DirEntry
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.grouping.GroupLevel
import photopher.core.grouping.GroupTile
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.Clipboard
import photopher.core.ports.FileSystemPort
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolders
import photopher.core.ports.SaveResult
import photopher.core.ports.TargetSize
import photopher.core.work.LockState
import photopher.data.AppDirs
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import photopher.platform.files.PlatformFiles
import photopher.ui.app.UiParts
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.sql.DriverManager
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.seconds

/** A file port that records every call that reaches it, in front of the real guarded one. */
class RecordingFiles(private val inner: FileSystemPort) : FileSystemPort {
    val listed = ConcurrentLinkedQueue<Path>()
    val read = ConcurrentLinkedQueue<Path>()
    val attributesAsked = ConcurrentLinkedQueue<Path>()
    override suspend fun list(dir: Path): ListResult = inner.list(dir).also { listed.add(dir) }
    override suspend fun read(path: Path): FileResult<ByteArray> = inner.read(path).also { read.add(path) }
    override suspend fun attributes(path: Path): FileResult<DirEntry> = inner.attributes(path).also { attributesAsked.add(path) }
}

/** Known folders that are whatever the test says: temp folders, never the computer's own. */
class FixedKnownFolders(private val folders: List<KnownFolder>) : KnownFolders {
    override suspend fun suggested(): List<KnownFolder> = folders
    override suspend fun syncRoots(): List<Path> = emptyList()
    override suspend fun pictures(): Path? = folders.firstOrNull()?.path
}

/**
 * The wired app root over the temp [appData] folder, the shipped natives, production contexts and the real
 * Windows file and drive ports, with [knownFolders] as the suggestions. No window is opened.
 */
class WiredRun(
    private val appData: Path,
    private val knownFolders: List<KnownFolder>,
    private val clipboard: Clipboard,
    private val dispatchers: AppDispatchers,
) {
    /** One start of the app, like one run: opened by the root and closed when [body] ends, as closing the window does. */
    fun <T> start(body: (StartedApp) -> T): T {
        // The launcher's bootstrap makes the app-data folder before the root opens the stores.
        Files.createDirectories(appData)
        val dirs = assertNotNull(AppDirs.of(appData, System::getProperty), "the shipped resources folder is not set")
        NativeLibraryPaths.configure(dirs.nativeDir)
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        lateinit var recording: RecordingFiles
        val platform = PlatformParts(
            files = { allowed: AllowedPlaces -> RecordingFiles(PlatformFiles.forOs(OsFamily.WINDOWS, dispatchers.io, allowed)).also { recording = it } },
            drives = PlatformPorts.drives(OsFamily.WINDOWS, dispatchers.io),
            knownFolders = FixedKnownFolders(knownFolders),
            clipboard = clipboard,
            viewTarget = TargetSize.FitWithin(1920, 1080),
            picker = NoFolderPicker,
        )
        val root = AppRoot(dirs, dispatchers, UpperCaseUtf16PathKeys, ProductionOpeners(UpperCaseUtf16PathKeys, dispatchers), platform)
        try {
            val result = runBlocking { root.open(appScope) }
            val opened = assertIs<RootOpenResult.Opened>(result, "the app did not open: $result")
            return body(StartedApp(opened.parts, recording, dirs))
        } finally {
            stopWork(appScope)
            root.close()
        }
    }

    /**
     * Cancels the app's work and waits for it to end, as the launcher does. A catalog read that has begun can't be
     * cancelled: until it returns, its connection keeps the database files open and the temp folder can't be deleted.
     * Past the limit it only says so, so that a test's own failure is never hidden.
     */
    private fun stopWork(appScope: CoroutineScope) = runBlocking {
        withTimeoutOrNull(STOP_LIMIT) { appScope.coroutineContext.job.cancelAndJoin() }
            ?: System.err.println("The app's work was still running $STOP_LIMIT after it was cancelled")
    }

    private companion object {
        /** Longer than the app's own limit: a busy computer must not fail a test. */
        val STOP_LIMIT = 30.seconds
    }
}

/** A started app: its parts as the window would get them, and every call that reached the file port. */
class StartedApp(val parts: UiParts, val files: RecordingFiles, val dirs: AppDirs) {
    /** Completes Welcome with every suggestion and waits for the first scan to end. */
    fun completeWelcome() = runBlocking {
        val suggestions = parts.tracking.suggestions()
        assertIs<SaveResult.Ok<Unit>>(parts.welcome.complete(suggestions))
        awaitScanEnd()
    }

    /** The lock is on before the call that sent the job returns (and before open returns), so Idle means the scan is over. */
    fun awaitScanEnd() = runBlocking {
        withTimeout(60.seconds) { parts.lockState.first { it is LockState.Idle } }
        // The library publishes its last change a moment after the lock ends; wait for it to settle.
        delay(600)
    }

    private val grouping = Grouping(Locale.US)

    fun tiles(): List<GroupTile> = grouping.topLevel(parts.snapshot.value, ShowBy.FOLDER).tiles

    /** The level a tile opens, from the current snapshot. */
    fun inside(tile: GroupTile): GroupLevel = assertNotNull(grouping.level(parts.snapshot.value, tile.key), "${tile.name} opens no level")
}

/** Reads the SQLite file [db] with plain SQL, so a check does not depend on the classes under test. */
fun <T> sqlOn(db: Path, query: String, read: (java.sql.ResultSet) -> T): List<T> =
    DriverManager.getConnection("jdbc:sqlite:$db").use { connection ->
        connection.createStatement().use { statement ->
            statement.executeQuery(query).use { rows -> buildList { while (rows.next()) add(read(rows)) } }
        }
    }

/** The bytes of the committed fixture picture [name] (a path under `fixtures/`). */
fun fixture(name: String): ByteArray =
    checkNotNull(WiredRun::class.java.getResourceAsStream("/fixtures/$name")) { "fixture $name is missing" }.use { it.readAllBytes() }

/**
 * Every file and folder under [folders]: for each, by its path relative to the folder's parent, whether it is a
 * file and, for a file, its SHA-256, size and modified time. Two equal surveys mean nothing was changed, added,
 * moved or deleted there.
 */
fun survey(vararg folders: Path): Map<String, List<Any>> = folders.flatMap { folder ->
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
