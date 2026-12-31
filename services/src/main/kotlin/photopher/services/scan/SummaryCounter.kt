package photopher.services.scan

import photopher.core.photo.ImageFormat
import photopher.core.ports.DecodeRoute
import photopher.core.scan.SkipReason
import photopher.core.scan.SkippedItem
import photopher.core.scan.SkippedKind

/** Thread-safe counts behind the summaries and the progress. Every change reports progress. */
internal class SummaryCounter(private val progress: ProgressSink) {
    private val lock = Any()
    private var foldersListed = 0
    private var foldersNotListed = 0
    private var linksPassed = 0
    private var otherFilesPassed = 0
    private var found = 0
    private var unchanged = 0
    private val pending = HashMap<PendingReason, Int>()
    private var processed = 0
    private val byFormat = HashMap<ImageFormat, Int>()
    private val routes = HashMap<DecodeRoute, Int>()
    private var damaged = 0
    private var readProblems = 0
    private var analyzerFailures = 0
    private var leftOut = 0
    private var rowsWritten = 0
    private var previewsWritten = 0
    private var batches = 0
    private var dropped = 0
    private var newPhotos = 0
    private var newLeftOut = 0
    private var refused = 0
    private var replaced = 0
    private val skipped = ArrayList<SkippedItem>()

    private inline fun change(block: () -> Unit) {
        val snapshot = synchronized(lock) {
            block()
            PipelineProgress(found, unchanged, processed, rowsWritten, dropped)
        }
        progress.update(snapshot)
    }

    fun folderListed() = change { foldersListed++ }
    fun folderNotListed() = change { foldersNotListed++ }
    fun linkPassed() = change { linksPassed++ }
    fun otherFilePassed() = change { otherFilesPassed++ }
    fun fileFound() = change { found++ }
    fun fileUnchanged() = change { unchanged++ }
    fun fileSentOn(reason: PendingReason) = change { pending.merge(reason, 1, Int::plus) }

    /** Counts one outcome as the final stage receives it. */
    fun outcome(outcome: FileOutcome) = change {
        when (outcome) {
            is FileOutcome.Processed -> {
                processed++
                byFormat.merge(outcome.format, 1, Int::plus)
                routes.merge(outcome.route, 1, Int::plus)
                analyzerFailures += outcome.analyzerFailures
            }
            is FileOutcome.LeftOut -> leftOut++
            is FileOutcome.ReadProblem -> {
                readProblems++
                dropped++
                if (outcome.why != ReadFailure.ABSENT) skipped += skippedFile(outcome, SkipReason.NOT_ALLOWED)
                if (outcome.why == ReadFailure.REFUSED) refused++
            }
            is FileOutcome.Damaged -> {
                damaged++
                dropped++
                skipped += skippedFile(outcome, SkipReason.DAMAGED)
            }
        }
    }

    private fun skippedFile(outcome: FileOutcome, reason: SkipReason) =
        SkippedItem(outcome.file.location.drive, outcome.file.path.toString(), SkippedKind.FILE, reason)

    /** A folder that was asked to list and could not be; [wasRefused] is the guard saying no. */
    fun folderSkipped(item: SkippedItem, wasRefused: Boolean) = change {
        skipped += item
        if (wasRefused) refused++
    }

    fun batchWritten(rows: Int, previews: Int, complete: Boolean, newPhotoRows: Int = 0, newLeftOutRows: Int = 0, replacedRows: Int = 0) = change {
        newPhotos += newPhotoRows
        newLeftOut += newLeftOutRows
        replaced += replacedRows
        rowsWritten += rows
        previewsWritten += previews
        if (complete) batches++
    }

    fun walkSummary(): WalkSummary = synchronized(lock) {
        WalkSummary(foldersListed, foldersNotListed, linksPassed, otherFilesPassed, found, unchanged, pending.toMap())
    }

    fun processSummary(): ProcessSummary = synchronized(lock) {
        ProcessSummary(processed, byFormat.toMap(), routes.toMap(), damaged, readProblems, analyzerFailures, leftOut)
    }

    fun pipelineSummary(): PipelineSummary = synchronized(lock) {
        PipelineSummary(walkSummary(), processSummary(), rowsWritten, previewsWritten, batches, dropped)
    }

    /** Everything skipped so far, in the order it was found. */
    fun skippedItems(): List<SkippedItem> = synchronized(lock) { skipped.toList() }

    fun refusedCount(): Int = synchronized(lock) { refused }

    fun newPhotoCount(): Int = synchronized(lock) { newPhotos }

    fun newLeftOutCount(): Int = synchronized(lock) { newLeftOut }

    fun replacedCount(): Int = synchronized(lock) { replaced }
}
