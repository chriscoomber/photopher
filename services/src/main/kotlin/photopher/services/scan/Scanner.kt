package photopher.services.scan

import photopher.core.place.TrackedFolderId
import photopher.core.place.covers
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.Clock
import photopher.core.ports.JobRunner
import photopher.core.ports.LockProgress
import photopher.core.ports.SaveResult
import photopher.core.scan.RootState
import photopher.core.scan.ScanResult
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import photopher.core.work.LockKind
import java.nio.file.Path

/**
 * Runs the scan lock's work: takes the roots of a first-scan or startup-check job, checks each is reachable,
 * runs the pipeline over it one root at a time, then (once the root is probed again and still reachable on its
 * own drive) marks missing the rows the walk did not find and writes what could not be read. Progress runs on
 * through the monotonic merge, so the lock only ever sees a total that grows and a done count that does too.
 *
 * A root that can't be reached at the start is left exactly as it is; one that goes part-way has nothing
 * marked missing and no skipped items written. Known files that can't be read keep their rows as they are.
 *
 * Cancellation propagates: batches already committed stay, and the missing marking and skipped write of the root
 * in progress do not happen. [reportProblem] gets developer-facing lines (a guard refusal is a bug).
 */
class Scanner(
    private val pipeline: ScanPipeline,
    private val reachability: Reachability,
    private val catalogReader: CatalogReader,
    private val catalogWriter: CatalogWriter,
    private val clock: Clock,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) : JobRunner {
    override val kinds: Set<LockKind> = setOf(LockKind.FIRST_SCAN, LockKind.STARTUP_CHECK)

    override suspend fun run(job: LockJob, progress: LockProgress): JobResult {
        val roots = when (job) {
            is LockJob.FirstScan -> rootsOf(job.folders)
            LockJob.StartupCheck -> startupRoots()
        }
        return when (val result = reconcile(ScanScope(roots), progress)) {
            is ScanResult.Finished -> JobResult.Done(result)
            ScanResult.StoppedDiskFull -> JobResult.DiskFull
        }
    }

    /**
     * Every tracked folder, by ID, less each one another tracked folder's walk reaches: that walk already covers
     * its rows and skipped items, so walking it again would only read and count the same files twice.
     */
    private suspend fun startupRoots(): List<ScanRoot> {
        val tracked = catalogReader.trackedFolders()
        return tracked
            .filterNot { inner ->
                inner.reachedByOuter && tracked.any { outer ->
                    outer.id != inner.id && outer.drive == inner.drive && outer.pathKey != inner.pathKey && outer.pathKey.covers(inner.pathKey)
                }
            }
            .map { ScanRoot(Path.of(it.path), it.drive, it.id) }
    }

    /** The tracked folders named by [ids], in that order; an ID with no row is left out. */
    private suspend fun rootsOf(ids: List<TrackedFolderId>): List<ScanRoot> {
        val byId = catalogReader.trackedFolders().associateBy { it.id }
        return ids.mapNotNull { byId[it] }.map { ScanRoot(Path.of(it.path), it.drive, it.id) }
    }

    /** Scans each root of [scope] in order. See the class description for what each root goes through. */
    suspend fun reconcile(scope: ScanScope, progress: LockProgress): ScanResult {
        val merged = MonotonicProgress(progress)
        val unreachable = mutableListOf<TrackedFolderId>()
        val goneDuringScan = mutableListOf<TrackedFolderId>()
        var newPhotos = 0
        var skippedItems = 0
        var madeMissing = 0
        var replaced = 0
        var doneBefore = 0
        var totalBefore = 0

        for (root in scope.roots) {
            if (reachability.probe(root) == RootState.UNREACHABLE) {
                unreachable += root.trackedFolder
                continue
            }
            val sink = ProgressSink { p -> merged.update(doneBefore + p.decided, totalBefore + p.found) }
            val finished = when (val result = pipeline.run(ScanScope(listOf(root)), RootCheck { reachability.probe(it) == RootState.REACHABLE }, sink)) {
                is PipelineResult.StoppedDiskFull -> return ScanResult.StoppedDiskFull
                is PipelineResult.Finished -> result
            }
            // Totals count what this root decided, so a root that went away mid-scan leaves a gap that stays.
            doneBefore += finished.summary.decided
            totalBefore += finished.summary.walk.found
            newPhotos += finished.inserted
            replaced += finished.replaced
            if (finished.refused > 0) {
                reportProblem("a scan met ${finished.refused} refused reads under ${root.path}; this is a bug")
            }
            if (root.trackedFolder in finished.goneRoots) {
                goneDuringScan += root.trackedFolder
                continue
            }
            // A drive pulled mid-walk would otherwise record every folder after the pull as skipped.
            if (reachability.probe(root) == RootState.UNREACHABLE) {
                goneDuringScan += root.trackedFolder
                continue
            }
            val unreached = exceptionsFor(root)
            val walked = finished.findings[root.trackedFolder]
            if (walked != null) {
                when (val marked = catalogWriter.markMissing(root.drive, walked.copy(keep = walked.keep + unreached))) {
                    is SaveResult.Ok -> madeMissing += marked.value.size
                    SaveResult.DiskFull -> return ScanResult.StoppedDiskFull
                }
            }
            val saved = catalogWriter.replaceSkippedItems(
                root.drive, root.path.toString(), unreached, finished.skipped, clock.now().toEpochMilli(),
            )
            if (saved == SaveResult.DiskFull) return ScanResult.StoppedDiskFull
            skippedItems += finished.skipped.size
        }
        return ScanResult.Finished(unreachable, goneDuringScan, newPhotos, skippedItems, madeMissing, replaced)
    }

    /**
     * The places of tracked folders on the root's drive, strictly inside it, that the root's own walk does
     * not reach (hidden below it, say): their skipped items belong to their own scan and must be kept.
     */
    private suspend fun exceptionsFor(root: ScanRoot): List<String> =
        catalogReader.trackedFolders()
            .filter { it.drive == root.drive && !it.reachedByOuter }
            .map { it.path }
            .filter { Path.of(it).startsWith(root.path) && Path.of(it) != root.path }
}
