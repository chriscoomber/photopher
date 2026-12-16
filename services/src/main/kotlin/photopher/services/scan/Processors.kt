package photopher.services.scan

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import photopher.core.photo.Verdict
import photopher.core.ports.DecodeResult
import photopher.core.ports.ImageDecoder
import photopher.core.ports.ImageRecord
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import photopher.core.ports.RenderResult
import photopher.core.ports.TargetSize
import photopher.core.ports.ThumbnailMaker

/**
 * Reads a file's details, decodes it once at the preview's size and renders the preview. Damage at any
 * step is a result, never an exception. Applies no rules about what a photo is: every file is a photo.
 */
internal class Processors(
    private val metadata: MetadataReader,
    private val decoder: ImageDecoder,
    private val thumbnails: ThumbnailMaker,
    private val previewEdgePx: Int,
    private val keepPicture: Boolean,
) {
    /** One processor: runs until [input] is closed. Several run side by side. */
    suspend fun run(input: ReceiveChannel<FileBytes>, output: SendChannel<FileOutcome>) {
        for (read in input) output.send(process(read))
    }

    private suspend fun process(read: FileBytes): FileOutcome {
        val file = read.file
        val details = (metadata.read(read.bytes) as? MetadataResult.Read) ?: return FileOutcome.Damaged(file)
        val decoded = decoder.decode(read.bytes, details.details.orientation, TargetSize.Cover(previewEdgePx))
            as? DecodeResult.Decoded ?: return FileOutcome.Damaged(file)
        // The bytes are not used again: nothing below keeps a reference to them.
        val jpeg = (thumbnails.render(decoded.picture) as? RenderResult.Rendered)?.jpeg ?: return FileOutcome.Damaged(file)
        val record = ImageRecord(details.format, file.fingerprint, details.details, metadata.detailsVersion, Verdict.PHOTO)
        return FileOutcome.Processed(file, record, jpeg, decoded.route, if (keepPicture) decoded.picture else null)
    }
}
