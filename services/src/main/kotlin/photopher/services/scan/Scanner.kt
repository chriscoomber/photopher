package photopher.services.scan

import photopher.core.library.TrackedFolder
import photopher.core.place.TrackedFolderId
import photopher.core.place.covers
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.Clock
import photopher.core.ports.JobRunner
import photopher.core.ports.LockProgress
import photopher.core.ports.SaveResult
import photopher.core.scan.AddedFolderSummary
import photopher.core.scan.RootState
import photopher.core.scan.ScanResult
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import photopher.core.work.LockKind
import photopher.services.tracking.InnermostOuter
import photopher.services.tracking.OuterCandidate
import photopher.services.tracking.ReachedByOuter
import java.nio.file.Path

/**
 * Runs the scan lock's work: takes the roots of a job, checks each is
 * reachable, runs the pipeline over it one root at a time, then (once the root is probed again and still reachable
 * on its own drive) brings up to date the reached-by-outer flags of the tracked folders it is the innermost outer
 * folder of, marks missing the rows the walk did not find and writes what could not be read. The flags go first,
 * so a folder that has just become unreached keeps its rows.
 *
 * An added folder's look walks that folder alone and ends with its [AddedFolderSummary], for the message after it. A look the user asked
 * for walks what the startup check does, and ends with every tracked folder it couldn't look in. Progress runs on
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
    private val reachedByOuter: ReachedByOuter,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) : JobRunner {
    override val kinds: Set<LockKind> = setOf(LockKind.FIRST_SCAN, LockKind.STARTUP_CHECK, LockKind.FOLDER_ADDED, LockKind.LOOK_FOR_NEW_PHOTOS)

    override suspend fun run(job: LockJob, progress: LockProgress): JobResult {
        val roots = when (job) {
            is LockJob.FirstScan -> rootsOf(job.folders)
            LockJob.StartupCheck, LockJob.LookForNewPhotos -> allRoots()
            is LockJob.FolderAdded -> rootsOf(listOf(job.folder))
        }
        return when (val result = reconcile(ScanScope(roots), progress)) {
            is ScanResult.Finished -> JobResult.Done(
                when (job) {
                    is LockJob.FolderAdded -> result.copy(addedFolder = summaryOf(job.folder))
                    LockJob.LookForNewPhotos -> result.copy(notReached = notReachedIn(result))
                    is LockJob.FirstScan, LockJob.StartupCheck -> result
                },
            )
            ScanResult.StoppedDiskFull -> JobResult.DiskFull
        }
    }

    /**
     * Every tracked folder that [result]'s walks couldn't look in. The roots alone don't say it: a folder inside a root has no walk
     * of its own, and may have gone while the root is still there.
     */
    private suspend fun notReachedIn(result: ScanResult.Finished): Set<TrackedFolderId> {
        val tracked = catalogReader.trackedFolders()
        val roots = (result.unreachable + result.goneDuringScan).toSet()
        val gone = tracked.filter { it.id in roots }
        return tracked.filter { folder ->
            folder in gone ||
                folder.reachedByOuter && (gone.any { isInside(folder, it) } || reachability.probe(rootOf(folder)) == RootState.UNREACHABLE)
        }.mapTo(HashSet()) { it.id }
    }

    private fun isInside(inner: TrackedFolder, outer: TrackedFolder) =
        outer.id != inner.id && outer.drive == inner.drive && outer.pathKey != inner.pathKey && outer.pathKey.covers(inner.pathKey)

    private fun rootOf(folder: TrackedFolder) = ScanRoot(Path.of(folder.path), folder.drive, folder.id)

    /**
     * What an added folder's look found: the name of the tracked folder whose walk reaches it, or else the photos and
     * left-out images it covers, less those of tracked folders inside it that are not reached (the number its tile shows). Null when
     * the folder is no longer tracked.
     */
    private suspend fun summaryOf(id: TrackedFolderId): AddedFolderSummary? {
        val tracked = catalogReader.trackedFolders()
        val folder = tracked.firstOrNull { it.id == id } ?: return null
        val own = candidateOf(folder)
        if (folder.reachedByOuter) {
            InnermostOuter.of(own, tracked.map(::candidateOf))?.let { outer ->
                return AddedFolderSummary(photos = 0, alreadyInsideOf = tracked.first { it.pathKey == outer.key && it.drive == outer.drive })
            }
        }
        val apart = tracked
            .filter { it.id != id && it.drive == folder.drive && !it.reachedByOuter && it.pathKey != folder.pathKey && folder.pathKey.covers(it.pathKey) }
            .map { it.path }
        val counts = catalogReader.imageCountsUnder(folder.drive, folder.path, apart)
        return AddedFolderSummary(counts.photos, alreadyInsideOf = null, leftOut = counts.leftOut)
    }

    /**
     * Works out again, from the folders' attributes, the flag of every tracked folder whose innermost outer folder is
     * [root], and writes those that changed in one transaction. A tracked folder that is no longer there keeps its
     * flag. Then links each reached one into [root]'s folder tree: a folder added around known folders finds their
     * rows already there, unchanged, so nothing else would link them under it. False when the disk is full.
     */
    private suspend fun refreshInnerFolders(root: ScanRoot): Boolean {
        val tracked = catalogReader.trackedFolders()
        val outer = tracked.firstOrNull { it.id == root.trackedFolder } ?: return true
        val candidates = tracked.map(::candidateOf)
        val inners = tracked.filter { inner ->
            InnermostOuter.of(candidateOf(inner), candidates)?.let { it.key == outer.pathKey && it.drive == outer.drive } == true
        }
        val reachedNow = mutableListOf<TrackedFolder>()
        val changes = HashMap<TrackedFolderId, Boolean>()
        for (inner in inners) {
            val reached = when (reachedByOuter.check(root.path, Path.of(inner.path))) {
                ReachedByOuter.Reach.REACHED -> true
                ReachedByOuter.Reach.NOT_REACHED -> false
                // A tracked folder that has gone keeps its flag, so the walk still marks its rows missing.
                ReachedByOuter.Reach.GONE -> continue
            }
            if (reached != inner.reachedByOuter) changes[inner.id] = reached
            if (reached) reachedNow += inner
        }
        if (changes.isNotEmpty() && catalogWriter.setReachedByOuter(changes) !is SaveResult.Ok) return false
        if (reachedNow.isEmpty()) return true
        return catalogWriter.linkInnerFolders(outer.drive, outer.path, reachedNow.map { it.path }) is SaveResult.Ok
    }

    private fun candidateOf(folder: TrackedFolder) = OuterCandidate(folder.drive, folder.pathKey, Path.of(folder.path))

    /**
     * Every tracked folder, by ID, less each one another tracked folder's walk reaches: that walk already covers
     * its rows and skipped items, so walking it again would only read and count the same files twice.
     */
    private suspend fun allRoots(): List<ScanRoot> {
        val tracked = catalogReader.trackedFolders()
        return tracked
            .filterNot { inner -> inner.reachedByOuter && tracked.any { outer -> isInside(inner, outer) } }
            .map(::rootOf)
    }

    /** The tracked folders named by [ids], in that order; an ID with no row is left out. */
    private suspend fun rootsOf(ids: List<TrackedFolderId>): List<ScanRoot> {
        val byId = catalogReader.trackedFolders().associateBy { it.id }
        return ids.mapNotNull { byId[it] }.map(::rootOf)
    }

    /** Scans each root of [scope] in order. See the class description for what each root goes through. */
    suspend fun reconcile(scope: ScanScope, progress: LockProgress): ScanResult {
        val merged = MonotonicProgress(progress)
        val unreachable = mutableListOf<TrackedFolderId>()
        val goneDuringScan = mutableListOf<TrackedFolderId>()
        var newPhotos = 0
        var newLeftOut = 0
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
            newPhotos += finished.newPhotos
            newLeftOut += finished.newLeftOut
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
            if (!refreshInnerFolders(root)) return ScanResult.StoppedDiskFull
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
        return ScanResult.Finished(unreachable, goneDuringScan, newPhotos, skippedItems, madeMissing, replaced, newLeftOut = newLeftOut)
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
