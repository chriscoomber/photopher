package photopher.services.welcome

import kotlinx.coroutines.test.runTest
import photopher.core.library.AppState
import photopher.core.place.TrackedFolderId
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.LockJobs
import photopher.core.ports.SaveResult
import photopher.core.tracking.Suggestion
import photopher.core.work.LockJob
import photopher.services.scan.FakeCatalog
import photopher.services.tracking.FolderTracking
import photopher.services.tracking.TrackingRig
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class WelcomeTest {
    private val base: Path = Paths.get("").toAbsolutePath().resolve("welcome-test")
    private val events = mutableListOf<String>()
    private val sent = mutableListOf<LockJob>()
    private val catalog = FakeCatalog()

    private val chosen = listOf(
        Suggestion(KnownFolderKind.PICTURES, base.resolve("Pictures"), "Pictures", TrackingRig.DEFAULT_DRIVE),
        Suggestion(KnownFolderKind.DESKTOP, base.resolve("Desktop"), "Desktop", TrackingRig.DEFAULT_DRIVE),
    )

    private inner class FakeTracking : FolderTracking {
        var result: SaveResult<List<TrackedFolderId>> = SaveResult.Ok(listOf(TrackedFolderId(11), TrackedFolderId(12)))
        val calls = mutableListOf<Pair<List<Suggestion>, Boolean>>()

        override suspend fun suggestions(): List<Suggestion> = chosen

        override suspend fun addSuggested(chosen: List<Suggestion>, completingWelcome: Boolean): SaveResult<List<TrackedFolderId>> {
            events += "tracked"
            calls += chosen to completingWelcome
            return result
        }
    }

    private val jobs = LockJobs { job -> events += "sent"; sent += job }

    @Test
    fun `completing tracks the chosen folders and the Welcome flag in one write, then sends a first scan for them`() = runTest {
        val tracking = FakeTracking()
        val result = Welcome(tracking, catalog, catalog, jobs).complete(chosen)
        assertEquals(SaveResult.Ok(Unit), result)
        assertEquals(listOf(chosen to true), tracking.calls)
        assertEquals(listOf<LockJob>(LockJob.FirstScan(listOf(TrackedFolderId(11), TrackedFolderId(12)))), sent)
        assertEquals(listOf("tracked", "sent"), events)
    }

    @Test
    fun `the first scan is sent only after the folders are allowed`() = runTest {
        val rig = TrackingRig(this)
        val folder = rig.base.resolve("Pictures")
        val suggestion = Suggestion(KnownFolderKind.PICTURES, folder, "Pictures", TrackingRig.DEFAULT_DRIVE)
        var allowedWhenSent: Boolean? = null
        val checkingJobs = LockJobs { allowedWhenSent = rig.allowed.allows(folder.resolve("a.jpg")) }
        Welcome(rig.tracking, rig.catalog, rig.catalog, checkingJobs).complete(listOf(suggestion))
        assertEquals(true, allowedWhenSent)
    }

    @Test
    fun `a full disk when completing sends nothing`() = runTest {
        val tracking = FakeTracking().also { it.result = SaveResult.DiskFull }
        val result = Welcome(tracking, catalog, catalog, jobs).complete(chosen)
        assertEquals(SaveResult.DiskFull, result)
        assertTrue(sent.isEmpty())
    }

    @Test
    fun `not now writes the Welcome flag only and sends nothing`() = runTest {
        val tracking = FakeTracking()
        val result = Welcome(tracking, catalog, catalog, jobs).skip()
        assertIs<SaveResult.Ok<Unit>>(result)
        assertEquals(1, catalog.welcomeCompletions)
        assertTrue(catalog.appState.welcomeCompleted)
        assertTrue(tracking.calls.isEmpty())
        assertTrue(catalog.trackedWrites.isEmpty())
        assertTrue(sent.isEmpty())
    }

    @Test
    fun `a full disk on not now reports it`() = runTest {
        catalog.diskFullOnTrackedFolders = true
        assertEquals(SaveResult.DiskFull, Welcome(FakeTracking(), catalog, catalog, jobs).skip())
        assertFalse(catalog.appState.welcomeCompleted)
    }

    @Test
    fun `Welcome is completed once the catalog says so`() = runTest {
        catalog.appState = AppState(welcomeCompleted = true, startedAgain = false)
        assertTrue(Welcome(FakeTracking(), catalog, catalog, jobs).isCompleted())
    }

    @Test
    fun `Welcome is not completed on a new catalog`() = runTest {
        assertFalse(Welcome(FakeTracking(), catalog, catalog, jobs).isCompleted())
    }

    @Test
    fun `completing with nothing chosen is refused`() = runTest {
        val tracking = FakeTracking()
        assertFailsWith<IllegalArgumentException> { Welcome(tracking, catalog, catalog, jobs).complete(emptyList()) }
        assertTrue(tracking.calls.isEmpty())
        assertTrue(sent.isEmpty())
    }
}
