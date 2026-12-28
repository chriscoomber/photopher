package photopher.app

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.TrackedFolder
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.KnownFolders
import photopher.core.ports.LockJobs
import photopher.core.ports.SaveResult
import photopher.core.ports.SystemClock
import photopher.core.work.LockJob
import photopher.services.tracking.AllowedPlaceSet
import photopher.services.tracking.Tracking
import photopher.services.welcome.Welcome
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Welcome and tracking over a real catalog file that is closed and opened again, as a restart does. */
@EnabledOnOs(OS.WINDOWS)
class WelcomeCatalogTest {
    @TempDir
    lateinit var temp: Path

    private class FixedKnownFolders(private val folders: List<KnownFolder>) : KnownFolders {
        override suspend fun suggested(): List<KnownFolder> = folders
        override suspend fun syncRoots(): List<Path> = emptyList()
        override suspend fun pictures(): Path? = folders.firstOrNull()?.path
    }

    private class RecordingJobs : LockJobs {
        val sent = mutableListOf<LockJob>()
        override suspend fun send(job: LockJob) {
            sent += job
        }
    }

    private val pictures by lazy { Files.createDirectories(temp.resolve("known").resolve("Pictures")) }
    private val desktop by lazy { Files.createDirectories(temp.resolve("known").resolve("Desktop")) }

    /** Everything one run of the app's start-up pieces has to hand. */
    private class Run(val welcome: Welcome, val tracking: Tracking, val jobs: RecordingJobs, val tracked: suspend () -> List<TrackedFolder>)

    /** One run over the catalog in the temp app-data folder; the stores are closed when it ends, like closing the app. */
    private fun <T> run(body: suspend (Run) -> T): T {
        ScanRig(temp.resolve("appdata"), listOf(temp.resolve("known"))).use { rig ->
            val known = FixedKnownFolders(listOf(KnownFolder(KnownFolderKind.PICTURES, pictures), KnownFolder(KnownFolderKind.DESKTOP, desktop)))
            val jobs = RecordingJobs()
            val tracking = Tracking(
                known, rig.files, rig.drives, rig.catalog, rig.catalog, AllowedPlaceSet(UpperCaseUtf16PathKeys),
                UpperCaseUtf16PathKeys, SystemClock, rig.dispatchers.io, jobs,
            )
            return runBlocking { body(Run(Welcome(tracking, rig.catalog, rig.catalog, jobs), tracking, jobs) { rig.catalog.trackedFolders() }) }
        }
    }

    @Test
    fun `after a restart Welcome is skipped and the tracked folders are there`() {
        val names = run { r ->
            assertFalse(r.welcome.isCompleted())
            val suggestions = r.tracking.suggestions()
            assertEquals(listOf(pictures, desktop), suggestions.map { it.path })
            assertIs<SaveResult.Ok<Unit>>(r.welcome.complete(suggestions))
            assertEquals(1, r.jobs.sent.size)
            suggestions.map { it.name }
        }

        run { r ->
            assertTrue(r.welcome.isCompleted())
            assertTrue(r.jobs.sent.isEmpty(), "a restart must not scan by itself")
            val tracked = r.tracked()
            assertEquals(names, tracked.map { it.name })
            assertEquals(listOf(pictures.toString(), desktop.toString()), tracked.map { it.path })
        }
    }

    @Test
    fun `the first scan job names the folders that were tracked, in order`() {
        run { r ->
            r.welcome.complete(r.tracking.suggestions())
            val tracked = r.tracked()
            assertEquals<List<LockJob>>(listOf(LockJob.FirstScan(tracked.map { it.id })), r.jobs.sent)
        }
    }

    @Test
    fun `tracked folders keep one drive and their ids are in order`() {
        run { r -> r.welcome.complete(r.tracking.suggestions()) }
        run { r ->
            val tracked = r.tracked()
            assertEquals(tracked.map { it.id.value }.sorted(), tracked.map { it.id.value })
            assertEquals(1, tracked.map { it.drive }.toSet().size)
        }
    }

    @Test
    fun `not now is remembered across a restart and tracks nothing`() {
        run { r ->
            assertIs<SaveResult.Ok<Unit>>(r.welcome.skip())
            assertTrue(r.jobs.sent.isEmpty())
        }
        run { r ->
            assertTrue(r.welcome.isCompleted())
            assertTrue(r.tracked().isEmpty())
        }
    }

    @Test
    fun `leaving Welcome without choosing writes nothing, so it shows again`() {
        run { r ->
            r.tracking.suggestions()
            assertFalse(r.welcome.isCompleted())
        }
        run { r ->
            assertFalse(r.welcome.isCompleted())
            assertTrue(r.tracked().isEmpty())
        }
    }

    @Test
    fun `suggestions after a restart avoid the names already tracked`() {
        run { r -> r.welcome.complete(r.tracking.suggestions().take(1)) }
        run { r ->
            val again = r.tracking.suggestions()
            // Both known folders are still offered (nothing here removes a tracked one), but no name clashes with a tracked name.
            val tracked = r.tracked().map { it.name.lowercase() }
            assertTrue(again.none { it.name.lowercase() in tracked }, "suggested ${again.map { it.name }} while tracking $tracked")
        }
    }
}
