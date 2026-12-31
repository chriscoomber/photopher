package photopher.app

import io.mockk.coEvery
import photopher.platform.picker.NoFolderPicker
import io.mockk.spyk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.concurrency.AppDispatchers
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.CatalogIdentity
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.TargetSize
import photopher.core.work.LockState
import photopher.data.AppDirs
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.previews.ThumbStore
import photopher.media.heif.HeifLoadResult
import photopher.media.heif.LibheifLoader
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import photopher.platform.files.PlatformFiles
import photopher.ui.app.UiParts
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** [AppRoot.open] over a temp app-data folder with the real stores, drives and guarded files, and known folders that are temp folders. */
@EnabledOnOs(OS.WINDOWS)
class AppRootStartupOrderTest {
    @TempDir
    lateinit var temp: Path

    private val appDataDir by lazy { temp.resolve("appdata") }
    private val known by lazy { Files.createDirectories(temp.resolve("known")) }
    private val pictures by lazy { known.resolve("Pictures").also { writePicture(it.resolve("a.jpg")); writePicture(it.resolve("sub").resolve("b.jpg")) } }
    private val desktop by lazy { known.resolve("Desktop").also { writePicture(it.resolve("c.jpg")) } }

    /** Notes the moment a context is first given work, so the order of start-up steps can be read off. */
    private class NotingDispatcher(private val name: String, private val delegate: CoroutineDispatcher, private val log: MutableList<String>, private val onFirst: () -> Unit = {}) : CoroutineDispatcher() {
        private val first = java.util.concurrent.atomic.AtomicBoolean(true)

        @OptIn(ExperimentalCoroutinesApi::class)
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            if (first.compareAndSet(true, false)) {
                onFirst()
                log += name
            }
            delegate.dispatch(context, block)
        }
    }

    private class Opened(val root: AppRoot, val parts: UiParts, val appScope: CoroutineScope, val files: RecordingFiles, val log: List<String>, val allowedAtFirstLibraryWork: Boolean?) {
        /**
         * Waits for the cancelled work before closing, as the launcher does: a catalog read that has begun keeps the
         * database file open, and then the temp folder can't be deleted. Past the limit it only says so, so that a
         * test's own failure is never hidden.
         */
        fun close() {
            runBlocking {
                withTimeoutOrNull(STOP_LIMIT) { appScope.coroutineContext.job.cancelAndJoin() }
                    ?: System.err.println("The app's work was still running $STOP_LIMIT after it was cancelled")
            }
            root.close()
        }
    }

    private val nativeDir = Path.of(requireNotNull(System.getProperty("photopher.nativeDir")))

    /** When set, the catalog's check of whether Welcome is completed writes "welcome" to this log as it is asked. */
    private var readLog: MutableList<String>? = null

    /** The real catalog, watched: every call still reaches it. */
    private fun noteWelcomeRead(catalog: CatalogDb, log: MutableList<String>): CatalogDb =
        spyk(catalog).also { watched -> coEvery { watched.appState() } coAnswers { log += "welcome"; callOriginal() } }

    private val openers = object : RootOpeners {
        private val dispatchers = ProductionDispatchers.create()
        override fun openCatalog(file: Path): StoreOpenResult<CatalogDb> {
            val result = CatalogDb.open(file, UpperCaseUtf16PathKeys, dispatchers)
            val log = readLog
            if (log == null || result !is StoreOpenResult.Opened) return result
            return StoreOpenResult.Opened(noteWelcomeRead(result.store, log), result.replacement)
        }
        override fun openPreviews(file: Path, catalogIdentity: CatalogIdentity): StoreOpenResult<ThumbStore> = ThumbStore.open(file, catalogIdentity, dispatchers)
        override fun loadHeif(nativeDir: Path): HeifLoadResult = LibheifLoader().load(this@AppRootStartupOrderTest.nativeDir)
    }

    /**
     * Opens the app root once. [watchedFolder], when given, is asked of the guard at the moment the library first gets work:
     * the answer says whether the allowed places were loaded by then.
     */
    private fun open(watchedFolder: Path? = null, knownFolders: List<KnownFolder> = emptyList()): Opened {
        val base = ProductionDispatchers.create()
        val log = CopyOnWriteArrayList<String>()
        readLog = log
        var allowedRef: AllowedPlaces? = null
        var allowedAtLibrary: Boolean? = null
        val dispatchers = base.copy(
            library = NotingDispatcher("library", base.library, log) {
                if (watchedFolder != null) allowedAtLibrary = allowedRef?.allows(watchedFolder)
            },
        )
        val appScope = CoroutineScope(SupervisorJob() + NotingDispatcher("queue", Dispatchers.IO, log))
        lateinit var recording: RecordingFiles
        val platform = PlatformParts(
            files = { allowed ->
                allowedRef = allowed
                RecordingFiles(PlatformFiles.forOs(OsFamily.WINDOWS, dispatchers.io, allowed)).also { recording = it }
            },
            drives = PlatformPorts.drives(OsFamily.WINDOWS, dispatchers.io),
            knownFolders = FixedKnownFolders(knownFolders),
            clipboard = TakingClipboard,
            viewTarget = TargetSize.FitWithin(1920, 1080),
            picker = NoFolderPicker,
        )
        Files.createDirectories(appDataDir)
        val dirs = AppDirs(appDataDir, temp.resolve("resources"))
        val root = AppRoot(dirs, dispatchers, UpperCaseUtf16PathKeys, openers, platform)
        val result = runBlocking { root.open(appScope) }
        return Opened(root, assertIs<RootOpenResult.Opened>(result).parts, appScope, recording, log.toList(), allowedAtLibrary)
    }

    private val standardKnown get() = listOf(KnownFolder(KnownFolderKind.PICTURES, pictures), KnownFolder(KnownFolderKind.DESKTOP, desktop))

    /** Completes Welcome with every suggestion and waits for the first scan's lock to end. */
    private fun completeWelcomeAndScan(opened: Opened) = runBlocking {
        val suggestions = opened.parts.tracking.suggestions()
        assertIs<SaveResult.Ok<Unit>>(opened.parts.welcome.complete(suggestions))
        // The lock is on before complete returns, so waiting for Idle waits for the whole scan.
        withTimeout(60.seconds) { opened.parts.lockState.first { it is LockState.Idle } }
    }

    @Test
    fun `the allowed places are loaded before the library starts`() {
        val first = open(knownFolders = standardKnown)
        completeWelcomeAndScan(first)
        first.close()

        val second = open(watchedFolder = pictures)
        try {
            assertEquals(true, second.allowedAtFirstLibraryWork, "the tracked folder was not yet allowed when the library first did work")
        } finally {
            second.close()
        }
    }

    @Test
    fun `the library starts before the work queue starts`() {
        val opened = open()
        try {
            val library = opened.log.indexOf("library")
            val queue = opened.log.indexOf("queue")
            assertTrue(library >= 0, "the library never did any work: ${opened.log}")
            assertTrue(queue >= 0, "the work queue never started: ${opened.log}")
            assertTrue(library < queue, "the work queue started first: ${opened.log}")
        } finally {
            opened.close()
        }
    }

    @Test
    fun `whether Welcome is completed is read before the library starts`() {
        val opened = open()
        try {
            val welcome = opened.log.indexOf("welcome")
            val library = opened.log.indexOf("library")
            assertTrue(welcome >= 0, "whether Welcome is completed was never read: ${opened.log}")
            assertTrue(library >= 0, "the library never did any work: ${opened.log}")
            assertTrue(welcome < library, "the library started before Welcome's state was read: ${opened.log}")
        } finally {
            opened.close()
        }
    }

    @Test
    fun `the library has its first snapshot when open returns`() {
        val opened = open()
        try {
            assertTrue(opened.parts.snapshot.value.version >= 1)
        } finally {
            opened.close()
        }
    }

    @Test
    fun `opens on Welcome when the catalog says Welcome is not completed`() {
        val opened = open()
        try {
            assertTrue(opened.parts.startOnWelcome)
        } finally {
            opened.close()
        }
    }

    @Test
    fun `opens on My photos when the catalog says Welcome is completed`() {
        val first = open()
        runBlocking { assertIs<SaveResult.Ok<Unit>>(first.parts.welcome.skip()) }
        first.close()

        val second = open()
        try {
            assertFalse(second.parts.startOnWelcome)
        } finally {
            second.close()
        }
    }

    @Test
    fun `a scan started straight after opening reads files in tracked folders without a refusal`() {
        val opened = open(knownFolders = standardKnown)
        try {
            completeWelcomeAndScan(opened)
            assertEquals(0, opened.files.refused)
            assertTrue(opened.files.read.isNotEmpty(), "the scan read no file at all")
            runBlocking {
                withTimeout(30.seconds) { while (opened.parts.snapshot.value.photos.size < 3) delay(25) }
            }
            assertEquals(3, opened.parts.snapshot.value.photos.size)
            assertEquals(2, opened.parts.snapshot.value.trackedFolders.size)
        } finally {
            opened.close()
        }
    }

    @Test
    fun `nothing is read before Welcome is completed`() {
        val opened = open(knownFolders = standardKnown)
        try {
            runBlocking { opened.parts.tracking.suggestions() }
            assertTrue(opened.files.read.isEmpty())
            assertTrue(opened.files.listed.isEmpty())
        } finally {
            opened.close()
        }
    }

    /** A clipboard that only says it took each picture: tests never touch the computer's clipboard. */
    private object TakingClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    private companion object {
        /** Longer than the app's own limit: a busy computer must not fail a test. */
        val STOP_LIMIT = 30.seconds
    }
}
