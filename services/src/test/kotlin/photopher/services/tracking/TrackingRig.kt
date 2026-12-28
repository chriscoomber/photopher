package photopher.services.tracking

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import photopher.core.place.DriveIdentity
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.DriveDetails
import photopher.core.ports.LockJobs
import photopher.core.work.LockJob
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.services.scan.FakeCatalog
import photopher.services.scan.FakeDrives
import photopher.services.scan.FakeKnownFolders
import photopher.services.scan.FakeTree
import photopher.services.scan.clockAt
import java.nio.file.Path
import java.nio.file.Paths

/** Everything a Tracking needs, made of fakes, with its work running on the test's virtual time. */
internal class TrackingRig(scope: TestScope) {
    val base: Path = Paths.get("").toAbsolutePath().resolve("tracking-test")
    val tree = FakeTree()
    val drives = FakeDrives()
    val known = FakeKnownFolders()
    val catalog = FakeCatalog()
    val allowed = AllowedPlaceSet(UpperCaseUtf16PathKeys)
    val nowMillis = 1_700_000_000_000L
    val jobs = RecordingJobs(allowed, catalog)
    val tracking = Tracking(
        known, tree, drives, catalog, catalog, allowed, UpperCaseUtf16PathKeys, clockAt(nowMillis),
        StandardTestDispatcher(scope.testScheduler), jobs,
    )

    /** A folder that exists, as a known folder at [relativePath] under the test's base folder. */
    fun existing(kind: KnownFolderKind, vararg relativePath: String): KnownFolder {
        val path = relativePath.fold(base) { parent, part -> parent.resolve(part) }
        tree.dir(path)
        return KnownFolder(kind, path)
    }

    companion object {
        val DEFAULT_DRIVE = DriveDetails(DriveIdentity("test-drive"), "Label")
    }
}

/** Records the jobs sent, and for each added folder's look whether its folder was already allowed when it was sent. */
internal class RecordingJobs(private val allowed: AllowedPlaces, private val catalog: FakeCatalog) : LockJobs {
    val sent = mutableListOf<LockJob>()
    val allowedWhenSent = mutableListOf<Boolean>()

    override suspend fun send(job: LockJob) {
        sent += job
        if (job is LockJob.FolderAdded) {
            val folder = catalog.trackedFolders().single { it.id == job.folder }
            allowedWhenSent += allowed.allows(Path.of(folder.path))
        }
    }
}
