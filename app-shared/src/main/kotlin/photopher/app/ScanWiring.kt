package photopher.app

import photopher.core.concurrency.AppDispatchers
import photopher.core.place.PathKeyPolicy
import photopher.core.ports.FileSystemPort
import photopher.core.ports.MetadataReader
import photopher.media.decode.PictureDecoder
import photopher.media.metadata.ExifMetadataReader
import photopher.media.thumb.PreviewMaker
import photopher.media.thumb.PreviewSpec
import photopher.services.scan.PipelineSettings
import photopher.services.scan.ScanPipeline

/** The parts the scan wiring built (the timing harness uses each one). */
data class ScanAssembly(
    val pipeline: ScanPipeline,
    val files: FileSystemPort,
    val metadata: MetadataReader,
    val decoder: PictureDecoder,
    val previewMaker: PreviewMaker,
)

/** The composition root's scan wiring: builds the pipeline with its real collaborators. The only place that does. */
object ScanWiring {
    /**
     * Builds the pipeline over [parts]. The number of processors is the app's CPU worker count, so the
     * scan uses the same cores the decoders' context allows.
     *
     * @param scaledJpeg whether JPEGs are decoded at a reduced size (see [PictureDecoder])
     */
    fun build(
        parts: RootParts,
        files: FileSystemPort,
        features: EditionFeatures,
        pathKeys: PathKeyPolicy,
        dispatchers: AppDispatchers,
        workers: WorkerCounts,
        scaledJpeg: Boolean = PictureDecoder.SCALED_JPEG_IN_USE,
    ): ScanAssembly {
        val metadata = ExifMetadataReader(dispatchers.cpu)
        val decoder = PictureDecoder(parts.heic, dispatchers.cpu, scaledJpeg)
        val previewMaker = PreviewMaker(decoder, parts.previews, dispatchers.cpu)
        val pipeline = ScanPipeline(
            files = files,
            metadata = metadata,
            decoder = decoder,
            thumbnails = previewMaker,
            catalogReader = parts.catalog,
            catalogWriter = parts.catalog,
            previews = parts.previews,
            analyzers = features.analyzers,
            pathKeys = pathKeys,
            dispatchers = dispatchers,
            settings = PipelineSettings(processors = workers.cpu, previewEdgePx = PreviewSpec.EDGE_PX),
        )
        return ScanAssembly(pipeline, files, metadata, decoder, previewMaker)
    }
}
