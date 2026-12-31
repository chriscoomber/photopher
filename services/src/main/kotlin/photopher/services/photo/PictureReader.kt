package photopher.services.photo

import photopher.core.files.FileResult
import photopher.core.photo.Fingerprint
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoId
import photopher.core.ports.CatalogReader
import photopher.core.ports.DecodeResult
import photopher.core.ports.FileSystemPort
import photopher.core.ports.ImageDecoder
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import photopher.core.ports.TargetSize
import java.nio.file.Path

/** One reading of an image's file: what it gave, and the file's [path] and [fingerprint] then (null when unknown). */
internal class PictureRead(val result: ImageResult, val fingerprint: Fingerprint?, val path: Path?)

/**
 * Reads one image's picture **as its file is now**: finds the file through the catalog, reads it through the file
 * gateway (so the allowed-places and online-only guards apply), reads its orientation from those bytes and decodes
 * them. Keeps nothing. Works for any image in the catalog, photo or not.
 *
 * A file that isn't there gives [ImageResult.NotThere] and every other expected problem [ImageResult.Damaged]; an unexpected one (the catalog can't be read) is thrown. The
 * ports switch context themselves, so it may be called from the UI thread.
 */
class PictureReader(
    private val catalog: CatalogReader,
    private val files: FileSystemPort,
    private val metadata: MetadataReader,
    private val decoder: ImageDecoder,
) {
    /** The picture of image [id], upright and scaled to [target], with what is needed to tell if its file changes later. */
    internal suspend fun read(id: PhotoId, target: TargetSize): PictureRead {
        val image = catalog.image(id) ?: return PictureRead(ImageResult.NotThere, null, null)
        val path = Path.of(image.location.folderPath, image.location.fileName)
        val fingerprint = (files.attributes(path) as? FileResult.Ok)?.value?.fingerprint
        val bytes = when (val result = files.read(path)) {
            is FileResult.Ok -> result.value
            // The gateway says so of a file stored only online too, without opening it.
            FileResult.Absent -> return PictureRead(ImageResult.NotThere, fingerprint, path)
            FileResult.NotAllowed, FileResult.Refused, is FileResult.Failed -> return PictureRead(ImageResult.Damaged, fingerprint, path)
        }
        // Details that can't be read now don't stop the picture: it is shown as stored.
        val orientation = when (val details = metadata.read(bytes)) {
            is MetadataResult.Read -> details.details.orientation
            MetadataResult.Damaged -> Orientation.NORMAL
        }
        val result = when (val decoded = decoder.decode(bytes, orientation, target)) {
            is DecodeResult.Decoded -> ImageResult.Loaded(decoded.picture)
            DecodeResult.Damaged -> ImageResult.Damaged
        }
        return PictureRead(result, fingerprint, path)
    }
}
