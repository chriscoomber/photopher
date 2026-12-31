package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.concurrency.AppDispatchers
import photopher.core.grouping.ShowBy
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.CatalogIdentity
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.TargetSize
import photopher.core.tracking.AddCheck
import photopher.core.ports.SaveResult
import photopher.core.place.TrackedFolderId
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
import photopher.platform.picker.NoFolderPicker
import photopher.ui.app.UiParts
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

/** Closing the window while what the user changed still waits behind other writes, over the real stores in a temp folder. */
@EnabledOnOs(OS.WINDOWS)
class SavesAtCloseWiredTest {
    @TempDir
    lateinit var temp: Path

    private val dispatchers = ProductionDispatchers.create()

    private object NoClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }

    private val openers = object : RootOpeners {
        override fun openCatalog(file: Path): StoreOpenResult<CatalogDb> = CatalogDb.open(file, UpperCaseUtf16PathKeys, dispatchers)
        override fun openPreviews(file: Path, catalogIdentity: CatalogIdentity): StoreOpenResult<ThumbStore> = ThumbStore.open(file, catalogIdentity, dispatchers)
        override fun loadHeif(nativeDir: Path): HeifLoadResult =
            LibheifLoader().load(Path.of(requireNotNull(System.getProperty("photopher.nativeDir"))))
    }

    /** Starts the app, runs [use], then closes it as the launcher does. */
    private fun <T> withApp(use: suspend (UiParts) -> T): T {
        val saves = UserSaves()
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val platform = PlatformParts(
            files = { allowed -> PlatformFiles.forOs(OsFamily.WINDOWS, dispatchers.io, allowed) },
            drives = PlatformPorts.drives(OsFamily.WINDOWS, dispatchers.io),
            knownFolders = FixedKnownFolders(emptyList()),
            clipboard = NoClipboard,
            viewTarget = TargetSize.FitWithin(1920, 1080),
            picker = NoFolderPicker,
        )
        val dirs = AppDirs(Files.createDirectories(temp.resolve("appdata")), temp.resolve("resources"))
        val root = AppRoot(dirs, dispatchers, UpperCaseUtf16PathKeys, openers, platform, saves = saves)
        return runBlocking {
            try {
                use(assertIs<RootOpenResult.Opened>(root.open(appScope)).parts)
            } finally {
                Shutdown.stop(saves, appScope, listOf(root), System.err::println)
            }
        }
    }

    /** Keeps every worker of the contexts that save busy until the returned latch opens. */
    private fun occupy(contexts: AppDispatchers): CountDownLatch {
        val free = CountDownLatch(1)
        val busy = CountDownLatch(WORKERS + 1)
        fun occupyOne() {
            busy.countDown()
            free.await()
        }
        contexts.writer.dispatch(EmptyCoroutineContext) { occupyOne() }
        repeat(WORKERS) { contexts.io.dispatch(EmptyCoroutineContext) { occupyOne() } }
        busy.await()
        return free
    }

    @Test
    fun `changes that still wait to be saved when the window closes are there at the next start`() {
        withApp { parts ->
            val free = occupy(dispatchers)
            val window = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            // Each runs up to its first wait before the next line, as a press does.
            window.launch(start = CoroutineStart.UNDISPATCHED) { parts.welcome.skip() }
            window.launch(start = CoroutineStart.UNDISPATCHED) { parts.albums.make("Holiday") }
            window.launch(start = CoroutineStart.UNDISPATCHED) { parts.prefs.update { it.copy(showBy = ShowBy.CAMERA) } }
            window.cancel()
            free.countDown()
        }
        withApp { parts ->
            assertFalse(parts.startOnWelcome)
            assertEquals(listOf("Holiday"), parts.snapshot.value.albums.values.map { it.name })
            assertEquals(ShowBy.CAMERA, parts.prefs.settings.value.showBy)
        }
    }

    @Test
    fun `a folder she stops using just before the window closes is forgotten at the next start`() {
        val pictures = Files.createDirectories(temp.resolve("Pictures"))
        withApp { parts ->
            val picked = assertIs<AddCheck.CanAdd>(parts.adding.checkAdd(pictures)).picked
            val added = assertIs<SaveResult.Ok<TrackedFolderId>>(parts.adding.add(picked, "Pictures")).value
            withTimeout(60.seconds) { parts.lockState.first { it is LockState.Idle } }
            val free = occupy(dispatchers)
            val window = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            window.launch(start = CoroutineStart.UNDISPATCHED) { parts.stopping.stop(added) }
            window.cancel()
            free.countDown()
        }
        withApp { parts -> assertEquals(emptyList(), parts.snapshot.value.trackedFolders) }
    }

    private companion object {
        val WORKERS = ProductionDispatchers.workerCounts().io
    }
}
