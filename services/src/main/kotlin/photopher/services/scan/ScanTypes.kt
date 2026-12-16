package photopher.services.scan

import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.ports.DecodeRoute
import java.nio.file.Path
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** One tracked root of a scan: its path (absolute, normalised) and its drive's identity. */
data class ScanRoot(val path: Path, val drive: DriveIdentity)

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
enum class PendingReason { NEW, CHANGED, NO_PREVIEW, STALE_PREVIEW }

/** A file the walker sends on (also the input of `processOnly`). */
data class PendingFile(val path: Path, val location: ImageLocation, val fingerprint: Fingerprint, val reason: PendingReason)

/** Counts so far, as a scan runs. */
data class PipelineProgress(val found: Int, val unchanged: Int, val processed: Int, val written: Int)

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
)

/** Everything a full run did. */
data class PipelineSummary(
    val walk: WalkSummary,
    val process: ProcessSummary,
    val rowsWritten: Int,
    val previewsWritten: Int,
    val batches: Int,
)

/** How a run ended. */
sealed interface PipelineResult {
    /** The whole scope was walked and everything pending was written. */
    data class Finished(val summary: PipelineSummary) : PipelineResult

    /** A catalog or preview write found the disk full; what was committed before stays. */
    data class StoppedDiskFull(val summary: PipelineSummary) : PipelineResult
}
