package photopher.app.skeleton

import photopher.core.photo.Fingerprint
import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.place.PathKeyPolicy
import photopher.core.place.locationKeyOf
import photopher.core.ports.CatalogWriter
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.ImageRecord
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import photopher.core.ports.PreviewSource
import photopher.core.ports.SaveResult
import photopher.core.ports.ThumbResult
import photopher.core.ports.ThumbnailMaker

/** The result of taking one sample in. */
sealed interface IntakeResult {
    /** The sample is in both stores under [id]. */
    data class Stored(val id: PhotoId) : IntakeResult

    /** The sample could not be taken in, for the reason in [problem]. */
    data class Failed(val problem: SampleProblem) : IntakeResult
}

/**
 * Takes one sample into the stores: its details go to the catalog, its preview to the preview
 * store. Every step is a port, so each can be faked. Runs wherever the caller runs; each port
 * switches to its own context.
 */
class SampleIntake(
    private val readResource: suspend (String) -> ByteArray?,
    private val metadata: MetadataReader,
    private val writer: CatalogWriter,
    private val thumbs: ThumbnailMaker,
    private val pathKeys: PathKeyPolicy,
) {
    /**
     * Reads [sample]'s bytes, writes its details to the catalog and its preview to the preview
     * store. Writing the same sample again keeps its row and ID. Never throws for a bad sample:
     * every expected failure is an [IntakeResult.Failed].
     */
    suspend fun takeIn(sample: BundledSample): IntakeResult {
        val bytes = readResource(sample.resourcePath) ?: return IntakeResult.Failed(SampleProblem.NotBundled)
        val read = when (val result = metadata.read(bytes)) {
            is MetadataResult.Read -> result
            MetadataResult.Damaged -> return IntakeResult.Failed(SampleProblem.DetailsUnreadable)
        }
        val location = SampleLocation.of(sample)
        // A resource has no file time; a constant keeps the row unchanged between starts.
        val fingerprint = Fingerprint(bytes.size.toLong(), 0)
        val record = ImageRecord(read.format, fingerprint, read.details, metadata.detailsVersion, Verdict.PHOTO)
        // Interim: the skeleton goes when the first-run screens arrive; its sample is its own chain.
        val id = when (val saved = writer.putImagesAt(location.folderPath, listOf(ImageAtLocation(location, record)))) {
            is SaveResult.Ok -> saved.value.single()
            SaveResult.DiskFull -> return IntakeResult.Failed(SampleProblem.DiskFull)
        }
        val source = PreviewSource(id, pathKeys.locationKeyOf(location), fingerprint, bytes, read.details.orientation)
        return when (thumbs.make(source)) {
            ThumbResult.Made -> IntakeResult.Stored(id)
            ThumbResult.Damaged -> IntakeResult.Failed(SampleProblem.PreviewNotMade)
            ThumbResult.DiskFull -> IntakeResult.Failed(SampleProblem.DiskFull)
        }
    }
}
