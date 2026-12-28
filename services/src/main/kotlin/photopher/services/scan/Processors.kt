package photopher.services.scan

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import photopher.core.photo.Classifier
import photopher.core.photo.IdentityDetails
import photopher.core.photo.IdentityRule
import photopher.core.photo.ImageFacts
import photopher.core.photo.Judgement
import photopher.core.photo.PhotoId
import photopher.core.photo.SameOrDifferent
import photopher.core.photo.Verdict
import photopher.core.ports.DecodeResult
import photopher.core.ports.ImageDecoder
import photopher.core.ports.ImageRecord
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import photopher.core.ports.RenderResult
import photopher.core.ports.SeeThroughCheck
import photopher.core.ports.SeeThroughLook
import photopher.core.ports.TargetSize
import photopher.core.ports.ThumbnailMaker

/**
 * Reads a file's details and has the classifier judge it; the user's own choice about the image, if she made one, then
 * wins. A photo is then decoded once at the preview's size and its preview rendered; an image that is not one is left at that. The only images decoded to be judged are the few small ones
 * the classifier asks to have looked at, from the same bytes. Damage at any step is a result, never an exception.
 *
 * A changed file at a known place is judged by the identity rule as soon as its details are read: a different
 * photo comes out naming the row it replaces, and starts without the old one's choice.
 */
internal class Processors(
    private val metadata: MetadataReader,
    private val seeThrough: SeeThroughCheck,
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
        val record = ImageRecord(details.format, file.fingerprint, details.details, metadata.detailsVersion, verdictOn(read, details))
        val replacing = replacedBy(file, details)
        val choice = if (replacing == null) file.stored?.choice else null
        if ((choice ?: record.autoVerdict) != Verdict.PHOTO) return FileOutcome.LeftOut(file, record, replacing)
        val decoded = decoder.decode(read.bytes, details.details.orientation, TargetSize.Cover(previewEdgePx))
            as? DecodeResult.Decoded ?: return FileOutcome.Damaged(file)
        // The bytes are not used again: nothing below keeps a reference to them.
        val jpeg = (thumbnails.render(decoded.picture) as? RenderResult.Rendered)?.jpeg ?: return FileOutcome.Damaged(file)
        return FileOutcome.Processed(file, record, jpeg, decoded.route, if (keepPicture) decoded.picture else null, replacing = replacing)
    }

    private suspend fun verdictOn(read: FileBytes, details: MetadataResult.Read): Verdict {
        val recorded = details.details
        val facts = ImageFacts(read.file.location.fileName, details.format, recorded.camera, recorded.pixelSize, details.signs)
        return when (Classifier.classify(facts)) {
            Judgement.PHOTO -> Verdict.PHOTO
            Judgement.LEFT_OUT -> Verdict.LEFT_OUT
            // One that can't be read is in doubt, so a photo: decoding it for its preview then finds it damaged.
            Judgement.LEFT_OUT_IF_SEE_THROUGH ->
                if (seeThrough.look(read.bytes) == SeeThroughLook.SEE_THROUGH) Verdict.LEFT_OUT else Verdict.PHOTO
        }
    }

    /** The row a changed file replaces, or null when it is the same photo (or nothing was there before). */
    private fun replacedBy(file: PendingFile, now: MetadataResult.Read): PhotoId? {
        val row = file.stored ?: return null
        if (file.reason != PendingReason.CHANGED) return null
        val verdict = IdentityRule.judge(row.identity, IdentityDetails.of(now.details))
        return if (verdict == SameOrDifferent.DIFFERENT) row.id else null
    }
}
