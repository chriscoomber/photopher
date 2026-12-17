package photopher.services.scan

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import photopher.core.place.PathKeyPolicy
import photopher.core.place.locationKeyOf
import photopher.core.ports.CatalogWriter
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredPreview
import photopher.core.ports.ThumbnailStore
import kotlin.time.Duration

/**
 * Collects processed files into batches and writes each batch: the catalog rows in one transaction, then
 * the previews in another, under the IDs those rows got. Does all the counting of outcomes.
 *
 * Each batch's rows are written with the root they were found under as the start of their folder chain
 * (one catalog transaction per root). Nothing is counted or written for a root that went away part-way.
 *
 * A batch is written when it is full, when [partBatchAfter] has passed since its first file arrived
 * (measured with coroutine time, so tests use virtual time), or when the input closes.
 */
internal class BatchWriter(
    private val catalogWriter: CatalogWriter,
    private val previews: ThumbnailStore,
    private val pathKeys: PathKeyPolicy,
    private val batchSize: Int,
    private val partBatchAfter: Duration,
    private val counter: SummaryCounter,
    private val gone: GoneRoots,
) {
    /** Writes until [input] closes. Returns true when a write found the disk full (and nothing more was written). */
    suspend fun run(input: ReceiveChannel<FileOutcome>): Boolean = coroutineScope {
        val batch = ArrayList<FileOutcome.Processed>()
        val timeUp = Channel<Unit>(Channel.CONFLATED)
        var timer: Job? = null

        suspend fun flush(): Boolean {
            timer?.cancel()
            timer = null
            timeUp.tryReceive()
            if (batch.isEmpty()) return true
            val done = write(batch.toList())
            batch.clear()
            return done
        }

        while (true) {
            // Either the next file or the part-batch timer, whichever comes first.
            val next = select<Next> {
                input.onReceiveCatching { Next.Item(it.getOrNull()) }
                timeUp.onReceive { Next.TimeUp }
            }
            when (next) {
                is Next.TimeUp -> if (!flush()) return@coroutineScope true
                is Next.Item -> {
                    val outcome = next.outcome ?: return@coroutineScope !flush()
                    if (gone.has(outcome.file.root)) continue
                    counter.outcome(outcome)
                    if (outcome is FileOutcome.Processed) {
                        if (batch.isEmpty()) timer = launch { delay(partBatchAfter); timeUp.send(Unit) }
                        batch += outcome
                        if (batch.size >= batchSize && !flush()) return@coroutineScope true
                    }
                }
            }
        }
        @Suppress("UNREACHABLE_CODE")
        false
    }

    private sealed interface Next {
        data class Item(val outcome: FileOutcome?) : Next
        data object TimeUp : Next
    }

    /** One batch: catalog, then previews. False when either found the disk full. */
    private suspend fun write(batch: List<FileOutcome.Processed>): Boolean {
        // A root that went away since the file was processed gets nothing written.
        val live = batch.filterNot { gone.has(it.file.root) }
        if (live.isEmpty()) return true
        val ids = ArrayList<photopher.core.photo.PhotoId>(live.size)
        // One transaction per root, in the order the roots first appear.
        for ((root, items) in live.groupBy { checkNotNull(it.file.root) { "the walker sets the root of every file it sends" } }) {
            val saved = catalogWriter.putImagesAt(root.path.toString(), items.map { ImageAtLocation(it.file.location, it.record, it.replacing) })
            when (saved) {
                is SaveResult.Ok -> ids += saved.value
                SaveResult.DiskFull -> return false
            }
            // A different file at a known place is a new photo as well (the old one is replaced).
            counter.batchWritten(
                rows = items.size, previews = 0, complete = false,
                newRows = items.count { it.file.reason == PendingReason.NEW || it.replacing != null },
                replacedRows = items.count { it.replacing != null },
            )
        }
        val grouped = live.groupBy { it.file.root }.values.flatten()
        val stored = grouped.mapIndexed { index, item ->
            StoredPreview(ids[index], pathKeys.locationKeyOf(item.file.location), item.file.fingerprint, item.jpeg)
        }
        return when (previews.putAll(stored)) {
            is SaveResult.Ok -> true.also { counter.batchWritten(rows = 0, previews = stored.size, complete = true) }
            SaveResult.DiskFull -> false
        }
    }
}
