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
        val ids = when (val saved = catalogWriter.putImagesAt(batch.map { ImageAtLocation(it.file.location, it.record) })) {
            is SaveResult.Ok -> saved.value
            SaveResult.DiskFull -> return false
        }
        counter.batchWritten(rows = batch.size, previews = 0, complete = false)
        val stored = batch.mapIndexed { index, item ->
            StoredPreview(ids[index], pathKeys.locationKeyOf(item.file.location), item.file.fingerprint, item.jpeg)
        }
        return when (previews.putAll(stored)) {
            is SaveResult.Ok -> true.also { counter.batchWritten(rows = 0, previews = batch.size, complete = true) }
            SaveResult.DiskFull -> false
        }
    }
}
