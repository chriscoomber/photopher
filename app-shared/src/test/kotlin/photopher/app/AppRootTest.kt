package photopher.app

import io.mockk.coEvery
import photopher.platform.picker.NoFolderPicker
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import photopher.app.start.StartProblem
import photopher.core.concurrency.AppDispatchers
import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.library.AppState
import photopher.core.library.ChangeSet
import photopher.core.library.LibraryContents
import photopher.core.library.TrackedFolder
import photopher.core.place.PathKey
import photopher.core.place.TrackedFolderId
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.core.place.DriveIdentity
import photopher.core.place.UnchangedPathKeys
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.CatalogIdentity
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.DriveDetails
import photopher.core.ports.DriveInfo
import photopher.core.ports.FileSystemPort
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.KnownFolders
import photopher.core.ports.RgbaPicture
import photopher.core.ports.TargetSize
import photopher.data.AppDirs
import photopher.data.Replacement
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.previews.ThumbStore
import photopher.media.heif.HeicDecoder
import photopher.media.heif.HeifLoadResult
import java.io.IOException
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

class AppRootTest {
    private val dirs = AppDirs(Paths.get("data"), Paths.get("resources"))
    private val dispatchers = AppDispatchers(
        io = Dispatchers.Unconfined,
        cpu = Dispatchers.Unconfined,
        writer = Dispatchers.Unconfined,
        library = Dispatchers.Unconfined,
        ai = Dispatchers.Unconfined,
    )
    private val identity = CatalogIdentity("the-catalog")
    private val catalog = mockk<CatalogDb>(relaxed = true) {
        every { this@mockk.identity } returns this@AppRootTest.identity
        every { changes } returns MutableSharedFlow<ChangeSet>()
        coEvery { loadLibrary() } returns LibraryContents(emptyList(), emptyList(), emptyList())
        coEvery { trackedFolders() } returns emptyList()
        coEvery { appState() } returns AppState(welcomeCompleted = false, startedAgain = false)
    }
    private val previews = mockk<ThumbStore>(relaxed = true) {
        every { stored } returns MutableSharedFlow()
    }
    private val heic = mockk<HeicDecoder>(relaxed = true)
    private val appScope = CoroutineScope(Job())

    /** Openers that record what they were asked and return the configured results. */
    private inner class FakeOpeners(
        var catalogResult: StoreOpenResult<CatalogDb> = StoreOpenResult.Opened(catalog, Replacement.NONE),
        var previewsResult: StoreOpenResult<ThumbStore> = StoreOpenResult.Opened(previews, Replacement.NONE),
        var heifResult: HeifLoadResult = HeifLoadResult.Loaded(heic),
    ) : RootOpeners {
        val calls = mutableListOf<String>()
        var previewsOpenedFor: CatalogIdentity? = null
        override fun openCatalog(file: Path): StoreOpenResult<CatalogDb> {
            calls += "catalog"
            return catalogResult
        }

        override fun openPreviews(file: Path, catalogIdentity: CatalogIdentity): StoreOpenResult<ThumbStore> {
            calls += "previews"
            previewsOpenedFor = catalogIdentity
            return previewsResult
        }

        override fun loadHeif(nativeDir: Path): HeifLoadResult {
            calls += "heif"
            return heifResult
        }
    }

    /** A file port that says every path is a folder, and lists nothing. Nothing real is touched. */
    private class EveryPathIsAFolder : FileSystemPort {
        override suspend fun list(dir: Path): ListResult = ListResult.Listed(emptyList())
        override suspend fun attributes(path: Path): FileResult<DirEntry> =
            FileResult.Ok(DirEntry(path.fileName?.toString() ?: "", EntryKind.DIRECTORY, 0, 0, hidden = false, system = false))
        override suspend fun read(path: Path): FileResult<ByteArray> = FileResult.Absent
    }

    private class OneDrive : DriveInfo {
        override suspend fun driveAt(path: Path): DriveDetails = DriveDetails(DriveIdentity("fake-drive"), "Fake")
        override suspend fun isDriveTop(path: Path): Boolean = false
    }

    private class FixedKnownFolders(private val folders: List<KnownFolder>) : KnownFolders {
        override suspend fun suggested(): List<KnownFolder> = folders
        override suspend fun syncRoots(): List<Path> = emptyList()
        override suspend fun pictures(): Path? = folders.firstOrNull { it.kind == KnownFolderKind.PICTURES }?.path
    }

    private val somewhere: Path = Paths.get("").toAbsolutePath().resolve("fake-known-pictures")

    /** A file port whose every call waits until cancelled, so a scan started on it stays under way. */
    private class NeverAnswers : FileSystemPort {
        override suspend fun list(dir: Path): ListResult = awaitCancellation()
        override suspend fun attributes(path: Path): FileResult<DirEntry> = awaitCancellation()
        override suspend fun read(path: Path): FileResult<ByteArray> = awaitCancellation()
    }

    private fun platform(known: List<KnownFolder> = emptyList(), files: FileSystemPort = EveryPathIsAFolder()) = PlatformParts(
        files = { _: AllowedPlaces -> files },
        drives = OneDrive(),
        knownFolders = FixedKnownFolders(known),
        clipboard = TakingClipboard,
        viewTarget = TargetSize.FitWithin(1920, 1080),
        picker = NoFolderPicker,
    )

    private fun root(openers: RootOpeners, known: List<KnownFolder> = emptyList(), files: FileSystemPort = EveryPathIsAFolder()) =
        AppRoot(dirs, dispatchers, UnchangedPathKeys, openers, platform(known, files))

    private fun trackedPictures() = TrackedFolder(
        TrackedFolderId(1), DriveIdentity("fake-drive"), somewhere.toString(), PathKey(somewhere.toString()), "Pictures", false,
    )

    @Test
    fun `with a folder tracked the startup check's lock is already on when open returns`() = runBlocking<Unit> {
        coEvery { catalog.trackedFolders() } returns listOf(trackedPictures())
        coEvery { catalog.appState() } returns AppState(welcomeCompleted = true, startedAgain = false)
        val opened = assertIs<RootOpenResult.Opened>(root(FakeOpeners(), files = NeverAnswers()).open(appScope))
        val lock = assertIs<LockState.Locked>(opened.parts.lockState.value)
        assertEquals(LockKind.STARTUP_CHECK, lock.kind)
        appScope.cancel()
    }

    @Test
    fun `with no folder tracked there is no lock when open returns`() = runBlocking<Unit> {
        val opened = assertIs<RootOpenResult.Opened>(root(FakeOpeners(), files = NeverAnswers()).open(appScope))
        assertEquals(LockState.Idle, opened.parts.lockState.value)
        appScope.cancel()
    }

    @Test
    fun `the preview store follows the catalog's change sets from start-up`() = runBlocking<Unit> {
        assertIs<RootOpenResult.Opened>(root(FakeOpeners()).open(appScope))
        val changes = catalog.changes
        coVerify(exactly = 1) { previews.followCatalog(changes, appScope, any()) }
        appScope.cancel()
    }

    @Test
    fun `a catalog read that fails while reading the tracked folders starts no check`() = runBlocking<Unit> {
        coEvery { catalog.trackedFolders() } returns listOf(trackedPictures()) andThenThrows IOException("tracked folders unreadable")
        coEvery { catalog.appState() } returns AppState(welcomeCompleted = true, startedAgain = false)
        assertCatalogStartProblem(root(FakeOpeners(), files = NeverAnswers()).open(appScope))
        val running = appScope.coroutineContext[Job]!!.children.filter { it.isActive }.toList()
        assertEquals(emptyList(), running, "work is still running in the app scope")
        appScope.cancel()
    }

    @Test
    fun `opens previews with the catalog's identity`() = runBlocking<Unit> {
        val openers = FakeOpeners()

        assertIs<RootOpenResult.Opened>(root(openers).open(appScope))

        assertEquals(identity, openers.previewsOpenedFor)
        assertEquals(listOf("catalog", "previews", "heif"), openers.calls)
        appScope.cancel()
    }

    @Test
    fun `hands the opened stores to the window through its parts`() = runBlocking<Unit> {
        val root = root(FakeOpeners())

        val opened = assertIs<RootOpenResult.Opened>(root.open(appScope))

        assertSame(previews, opened.parts.previews)
        assertSame(dispatchers, opened.parts.dispatchers)
        appScope.cancel()
        root.close()
        verify(exactly = 1) { previews.close() }
        verify(exactly = 1) { catalog.close() }
    }

    @Test
    fun `suggests the known folders the platform parts report`() = runBlocking<Unit> {
        val known = listOf(KnownFolder(KnownFolderKind.PICTURES, somewhere))
        val root = root(FakeOpeners(), known)

        val opened = assertIs<RootOpenResult.Opened>(root.open(appScope))

        assertEquals(listOf(somewhere), opened.parts.tracking.suggestions().map { it.path })
        appScope.cancel()
        root.close()
    }

    @Test
    fun `reports the start problem of a part that won't open`() = runBlocking<Unit> {
        val openers = FakeOpeners(catalogResult = StoreOpenResult.Failed(IOException("no library")))
        assertEquals(RootOpenResult.Failed(StartProblem.CatalogUnusable("no library")), root(openers).open(appScope))
    }

    private fun failingRead(read: String, failure: Throwable) {
        when (read) {
            "allowed places" -> coEvery { catalog.trackedFolders() } throws failure
            "welcome" -> coEvery { catalog.appState() } throws failure
            "library" -> coEvery { catalog.loadLibrary() } throws failure
            else -> error(read)
        }
    }

    private fun assertCatalogStartProblem(result: RootOpenResult) {
        val failed = assertIs<RootOpenResult.Failed>(result)
        assertIs<StartProblem.CatalogUnusable>(failed.problem)
    }

    @Test
    fun `a catalog read that fails while loading the allowed places gives the catalog start problem`() = runBlocking<Unit> {
        failingRead("allowed places", IOException("tracked folders unreadable"))
        assertCatalogStartProblem(root(FakeOpeners()).open(appScope))
        appScope.cancel()
    }

    @Test
    fun `a catalog read that fails while checking whether Welcome is done gives the catalog start problem`() = runBlocking<Unit> {
        failingRead("welcome", IOException("app state unreadable"))
        assertCatalogStartProblem(root(FakeOpeners()).open(appScope))
        appScope.cancel()
    }

    @Test
    fun `a catalog read that fails while the library loads gives the catalog start problem`() = runBlocking<Unit> {
        failingRead("library", IOException("library unreadable"))
        assertCatalogStartProblem(root(FakeOpeners()).open(appScope))
        appScope.cancel()
    }

    @Test
    fun `a failed start-up read closes the stores it opened`() = runBlocking<Unit> {
        failingRead("welcome", IOException("app state unreadable"))
        assertCatalogStartProblem(root(FakeOpeners()).open(appScope))
        verify(exactly = 1) { previews.close() }
        verify(exactly = 1) { catalog.close() }
        appScope.cancel()
    }

    @Test
    fun `closing the root after a failed start-up read closes nothing twice`() = runBlocking<Unit> {
        failingRead("welcome", IOException("app state unreadable"))
        val root = root(FakeOpeners())
        assertCatalogStartProblem(root.open(appScope))
        root.close()
        root.close()
        verify(exactly = 1) { previews.close() }
        verify(exactly = 1) { catalog.close() }
        appScope.cancel()
    }

    @Test
    fun `a failed start-up read leaves no work running in the app scope`() = runBlocking<Unit> {
        failingRead("library", IOException("library unreadable"))
        assertCatalogStartProblem(root(FakeOpeners()).open(appScope))
        val running = appScope.coroutineContext[Job]!!.children.filter { it.isActive }.toList()
        assertEquals(emptyList(), running, "work is still running in the app scope")
        appScope.cancel()
    }

    @Test
    fun `a start-up read problem names the exception in its detail`() = runBlocking<Unit> {
        val failure = IllegalStateException("tracked folders unreadable")
        failingRead("allowed places", failure)
        val result = root(FakeOpeners()).open(appScope)
        assertEquals(
            RootOpenResult.Failed(StartProblem.CatalogUnusable("could not read at start-up: $failure")),
            result,
        )
        appScope.cancel()
    }

    /** A clipboard that only says it took each picture: tests never touch the computer's clipboard. */
    private object TakingClipboard : Clipboard {
        override suspend fun putImage(picture: RgbaPicture): ClipboardResult = ClipboardResult.Put
    }
}
