package photopher.services.scan

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import photopher.core.concurrency.AppDispatchers
import photopher.core.place.PathKeyPolicy
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.FileSystemPort
import photopher.core.ports.ImageDecoder
import photopher.core.ports.MetadataReader
import photopher.core.ports.PhotoAnalyzer
import photopher.core.ports.ThumbnailMaker
import photopher.core.ports.SeeThroughCheck
import photopher.core.ports.ThumbnailStore
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The scanner's walk-and-process part: walker, readers, processors, analyzers and batch writer, joined by
 * bounded channels so a slow stage makes the ones before it wait. Stateless between calls; one call at a
 * time. Images that are not photos get a row and nothing else. The walker leaves out hidden and system folders and anything stored
 * only online; what could not be read is returned as skipped items. Nothing is marked missing here: the run
 * returns each root's findings, and the scanner marks missing once it has probed the root again.
 *
 * Contexts: walker, readers and the writer's coordinator run on the IO context, processors on the CPU
 * context, the analyzer stage on the AI context. Cancelling the caller cancels every stage; a native
 * call or a store transaction already running finishes first.
 */
class ScanPipeline(
    private val files: FileSystemPort,
    private val metadata: MetadataReader,
    private val seeThrough: SeeThroughCheck,
    private val decoder: ImageDecoder,
    private val thumbnails: ThumbnailMaker,
    private val catalogReader: CatalogReader,
    private val catalogWriter: CatalogWriter,
    private val previews: ThumbnailStore,
    private val analyzers: List<PhotoAnalyzer>,
    private val pathKeys: PathKeyPolicy,
    private val dispatchers: AppDispatchers,
    private val settings: PipelineSettings,
) {
    /**
     * The whole pipeline over [scope]. Cancellable. [progress] may be called from any stage's thread.
     * [rootCheck] is asked when a root's listing says it is absent or a read failed; a root it says is
     * unreachable is stopped and named in the result's `goneRoots`.
     */
    suspend fun run(
        scope: ScanScope,
        rootCheck: RootCheck = RootCheck.ALWAYS_REACHABLE,
        progress: ProgressSink = ProgressSink.NONE,
    ): PipelineResult {
        val counter = SummaryCounter(progress)
        val gone = GoneRoots()
        val findings = PresenceFindings()
        val diskFull = AtomicBoolean(false)
        try {
            coroutineScope {
                val found = Channel<PendingFile>(settings.walkQueue)
                launch(dispatchers.io) {
                    walker(counter, rootCheck, gone, findings).walk(scope) { found.send(it) }
                    found.close()
                }
                val outcomes = startProcessing(found, rootCheck, gone, findings)
                val writer = BatchWriter(catalogWriter, previews, pathKeys, settings.batchSize, settings.partBatchAfter, counter, gone)
                val whole = this
                launch(dispatchers.io) {
                    if (writer.run(outcomes)) {
                        // Stop every other stage; what was committed stays.
                        diskFull.set(true)
                        whole.cancel(CancellationException("the disk is full"))
                    }
                }
            }
        } catch (e: CancellationException) {
            if (!diskFull.get()) throw e
        }
        val summary = counter.pipelineSummary()
        return if (diskFull.get()) {
            PipelineResult.StoppedDiskFull(summary)
        } else {
            val goneRoots = gone.all()
            PipelineResult.Finished(
                summary, counter.skippedItems(), goneRoots, counter.refusedCount(), counter.newPhotoCount(), counter.replacedCount(),
                findings.all().filterKeys { it !in goneRoots }, counter.newLeftOutCount(),
            )
        }
    }

    /** The walker alone, with its comparison; reads and writes nothing else. */
    suspend fun walkOnly(scope: ScanScope): WalkSummary {
        val counter = SummaryCounter(ProgressSink.NONE)
        walker(counter, RootCheck.ALWAYS_REACHABLE, GoneRoots(), PresenceFindings()).walk(scope) { }
        return counter.walkSummary()
    }

    /** Readers, processors and analyzers on [files]; results are counted and dropped, nothing is written. */
    suspend fun processOnly(files: List<PendingFile>): ProcessSummary {
        val counter = SummaryCounter(ProgressSink.NONE)
        coroutineScope {
            val pending = Channel<PendingFile>(settings.walkQueue)
            launch(dispatchers.io) {
                files.forEach { pending.send(it) }
                pending.close()
            }
            val outcomes = startProcessing(pending, RootCheck.ALWAYS_REACHABLE, GoneRoots(), PresenceFindings())
            launch(dispatchers.io) { for (outcome in outcomes) counter.outcome(outcome) }
        }
        return counter.processSummary()
    }

    private fun walker(counter: SummaryCounter, rootCheck: RootCheck, gone: GoneRoots, findings: PresenceFindings) =
        Walker(files, catalogReader, previews, pathKeys, counter, rootCheck, gone, findings)

    /**
     * Starts the readers, processors and (when there are analyzers) the analyzer stage in the caller's
     * scope, and returns the channel of per-file outcomes the last stage fills.
     */
    private fun CoroutineScope.startProcessing(
        found: ReceiveChannel<PendingFile>,
        rootCheck: RootCheck,
        gone: GoneRoots,
        findings: PresenceFindings,
    ): ReceiveChannel<FileOutcome> {
        val hasAnalyzers = analyzers.isNotEmpty()
        val read = Channel<FileBytes>(settings.processors * settings.bytesQueuedPerProcessor)
        val processed = Channel<FileOutcome>(if (hasAnalyzers) settings.processors else settings.batchSize)
        val finished = if (hasAnalyzers) Channel<FileOutcome>(settings.batchSize) else processed

        val readers = FileReaders(files, rootCheck, gone, findings)
        // A read problem goes straight to the next stage as a per-file result, like a processed file.
        val readerJobs = List(settings.readers) { launch(dispatchers.io) { readers.run(found, read, processed) } }
        launch { readerJobs.joinAll(); read.close() }

        val processors = Processors(metadata, seeThrough, decoder, thumbnails, settings.previewEdgePx, keepPicture = hasAnalyzers)
        val processorJobs = List(settings.processors) { launch(dispatchers.cpu) { processors.run(read, processed) } }
        launch {
            // Both the readers (problems) and the processors send into this channel.
            (readerJobs + processorJobs).joinAll()
            processed.close()
        }

        if (hasAnalyzers) {
            val stage = AnalyzerStage(analyzers)
            launch(dispatchers.ai) { stage.run(processed, finished); finished.close() }
        }
        return finished
    }
}
