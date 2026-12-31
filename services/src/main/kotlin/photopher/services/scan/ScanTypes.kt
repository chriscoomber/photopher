package photopher.services.scan

import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.place.TrackedFolderId
import photopher.core.ports.DecodeRoute
import photopher.core.ports.StoredFile
import photopher.core.scan.WalkFindings
import photopher.core.scan.SkippedItem
import java.nio.file.Path
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** One tracked root of a scan: its path (absolute, normalised), its drive's identity and the tracked folder it is. */
data class ScanRoot(val path: Path, val drive: DriveIdentity, val trackedFolder: TrackedFolderId)

/**
 * Asked when something suggests a root has gone (its listing says Absent, or a read failed): is the
 * tracked folder still reachable? The scanner's answer is the on-demand probe.
 */
fun interface RootCheck {
    /** True when [root] can still be reached. */
    suspend fun stillReachable(root: ScanRoot): Boolean

    companion object {
        /** For callers that never lose a root (tests, the stage-only perf runs). */
        val ALWAYS_REACHABLE = RootCheck { true }
    }
}

/** The roots a scan walks, in order. */
data class ScanScope(val roots: List<ScanRoot>)

/**
 * The sizes of the pipeline's parts.
 *
 * @property processors how many files are decoded at once (the app's CPU worker count)
 * @property bytesQueuedPerProcessor how many read files wait per processor
 * @property batchSize files per catalog and preview transaction
 * @property partBatchAfter how long the first file of a part batch may wait for the batch to fill
 * @property walkQueue how many found files may wait for a reader
 * @property previewEdgePx the preview's size, passed to the decoder as the cover edge; required, so no caller can differ from the media module's value the app wiring passes
 */
data class PipelineSettings(
    val readers: Int = 8,
    val processors: Int,
    val bytesQueuedPerProcessor: Int = 2,
    val batchSize: Int = 256,
    val partBatchAfter: Duration = 1.seconds,
    val walkQueue: Int = 4096,
    val previewEdgePx: Int,
) {
    /** The most files whose bytes are held at once: readers + processors x (1 + bytesQueuedPerProcessor). */
    val maxFilesHeld: Int get() = readers + processors * (1 + bytesQueuedPerProcessor)
}

/** Why the walker sent a file on. */
enum class PendingReason {
    /** No row at its place. */
    NEW,

    /** Its fingerprint differs from its row's: read, and judged by the identity rule. */
    CHANGED,

    /** Its row is present with the same fingerprint, but it is a photo with no preview. */
    NO_PREVIEW,

    /** Its row is present with the same fingerprint, but its preview was made for another one. */
    STALE_PREVIEW,

    /** Its row is missing and the file is back with the same fingerprint: the same image, judged again and its preview remade. */
    RETURNED,
}

/**
 * A file the walker sends on (also the input of `processOnly`). [root] is the root it was found under;
 * the walker always sets it, only callers of `processOnly` (which writes nothing) may leave it out.
 * [stored] is the catalog's row at its place, when there is one.
 */
data class PendingFile(
    val path: Path,
    val location: ImageLocation,
    val fingerprint: Fingerprint,
    val reason: PendingReason,
    val root: ScanRoot? = null,
    val stored: StoredFile? = null,
)

/**
 * Counts so far, as a scan runs. [dropped] is files found and then decided without a row (damaged,
 * skipped, absent at read).
 */
data class PipelineProgress(val found: Int, val unchanged: Int, val processed: Int, val written: Int, val dropped: Int = 0) {
    /** Files whose fate is settled: unchanged, written or dropped. */
    val decided: Int get() = unchanged + written + dropped
}

/** Receives progress. Called from whichever stage changed a count: implementations must be thread-safe. */
fun interface ProgressSink {
    /** The counts after a change. */
    fun update(progress: PipelineProgress)

    companion object {
        /** Ignores progress. */
        val NONE = ProgressSink { }
    }
}

/** What the walker found. */
data class WalkSummary(
    val foldersListed: Int,
    val foldersNotListed: Int,
    val linksPassed: Int,
    val otherFilesPassed: Int,
    val found: Int,
    val unchanged: Int,
    val pending: Map<PendingReason, Int>,
)

/** What the readers, processors and analyzers did. */
data class ProcessSummary(
    /** Files that produced a row and a preview. */
    val processed: Int,
    val processedByFormat: Map<ImageFormat, Int>,
    val routes: Map<DecodeRoute, Int>,
    /** Details, decode or render gave Damaged. */
    val damaged: Int,
    /** Read gave Absent, NotAllowed or Failed. */
    val readProblems: Int,
    val analyzerFailures: Int,
    /** Files judged not to be photos: they produced a row only. */
    val leftOut: Int = 0,
)

/** Everything a full run did. */
data class PipelineSummary(
    val walk: WalkSummary,
    val process: ProcessSummary,
    val rowsWritten: Int,
    val previewsWritten: Int,
    val batches: Int,
    /** The final value of [PipelineProgress.dropped]. */
    val dropped: Int = 0,
) {
    /**
     * Files whose fate is settled: unchanged, written or dropped. Equals the last
     * [PipelineProgress.decided], but is read under the counter's lock, so it never depends on the
     * order progress snapshots arrive in.
     */
    val decided: Int get() = walk.unchanged + rowsWritten + dropped
}

/** How a run ended. */
sealed interface PipelineResult {
    /**
     * The whole scope was walked and everything pending was written.
     *
     * @property skipped the items that could not be read, as the OS gave their paths
     * @property goneRoots the roots that became unreachable part-way and were stopped
     * @property refused reads or listings the guard refused (a bug if not zero)
     * @property newPhotos rows judged photos that committed batches inserted, a different file at a known place included
     *   (a NEW file later found damaged is not counted)
     * @property newLeftOut rows judged no photos, counted as [newPhotos] is
     * @property replaced rows deleted because a different file took their place
     * @property findings what each root's walk found, for missing marking (keyed by tracked folder; a root that
     *   went part-way has none)
     */
    data class Finished(
        val summary: PipelineSummary,
        val skipped: List<SkippedItem> = emptyList(),
        val goneRoots: Set<TrackedFolderId> = emptySet(),
        val refused: Int = 0,
        val newPhotos: Int = 0,
        val replaced: Int = 0,
        val findings: Map<TrackedFolderId, WalkFindings> = emptyMap(),
        val newLeftOut: Int = 0,
    ) : PipelineResult

    /** A catalog or preview write found the disk full; what was committed before stays. */
    data class StoppedDiskFull(val summary: PipelineSummary) : PipelineResult
}
