package photopher.media.metadata

import com.drew.imaging.ImageMetadataReader
import com.drew.metadata.Directory
import com.drew.metadata.Metadata
import com.drew.metadata.exif.ExifIFD0Directory
import com.drew.metadata.exif.ExifSubIFDDirectory
import com.drew.metadata.heif.HeifDirectory
import com.drew.metadata.jpeg.JpegDirectory
import com.drew.metadata.png.PngDirectory
import com.drew.metadata.webp.WebpDirectory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import photopher.core.photo.Camera
import photopher.core.photo.ImageFormat
import photopher.core.photo.ImageFormats
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PixelSize
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import java.io.ByteArrayInputStream
import java.time.LocalDateTime

/**
 * Reads a photo's own recorded details (date taken, camera, orientation, pixel size), and
 * the signs that tell photos from other images, from its bytes with metadata-extractor. It never sees a file, so file dates cannot leak into the result.
 *
 * Runs on [cpu]. Never throws for bad input: whatever the library throws becomes `Damaged`.
 */
class ExifMetadataReader(private val cpu: CoroutineDispatcher) : MetadataReader {
    override val detailsVersion: Int = 2

    override suspend fun read(bytes: ByteArray): MetadataResult = withContext(cpu) { readNow(bytes) }

    private fun readNow(bytes: ByteArray): MetadataResult {
        val format = ImageFormats.detect(bytes) ?: return MetadataResult.Damaged
        // The library throws a mix of checked and runtime exceptions on malformed input; all of them mean "damaged".
        val metadata = try {
            ImageMetadataReader.readMetadata(ByteArrayInputStream(bytes), bytes.size.toLong())
        } catch (_: Exception) {
            return MetadataResult.Damaged
        }
        val ifd0 = metadata.getFirstDirectoryOfType(ExifIFD0Directory::class.java)
        val details = PhotoDetails(
            takenAt = dateTaken(metadata),
            camera = Camera(
                make = CameraText.clean(ifd0?.getString(ExifIFD0Directory.TAG_MAKE)),
                model = CameraText.clean(ifd0?.getString(ExifIFD0Directory.TAG_MODEL)),
            ),
            orientation = Orientation.fromExifCode(ifd0?.getInteger(ExifIFD0Directory.TAG_ORIENTATION)),
            pixelSize = pixelSize(metadata, format),
        )
        return MetadataResult.Read(format, details, RecordedSignsReader.read(metadata, bytes))
    }

    /** Original date first, then the digitised date. IFD0's own date is changed by editors, so it is not read. */
    private fun dateTaken(metadata: Metadata): LocalDateTime? {
        val directories = metadata.getDirectoriesOfType(ExifSubIFDDirectory::class.java)
        return firstDate(directories, ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL)
            ?: firstDate(directories, ExifSubIFDDirectory.TAG_DATETIME_DIGITIZED)
    }

    private fun firstDate(directories: Collection<Directory>, tag: Int): LocalDateTime? =
        directories.firstNotNullOfOrNull { RecordedDate.parse(it.getString(tag)) }

    /** The size from the format's own directories (HEIF spreads its details over several), first one with a positive width and height. */
    private fun pixelSize(metadata: Metadata, format: ImageFormat): PixelSize? {
        val (directories, widthTag, heightTag) = when (format) {
            ImageFormat.JPEG -> Triple(metadata.getDirectoriesOfType(JpegDirectory::class.java), JpegDirectory.TAG_IMAGE_WIDTH, JpegDirectory.TAG_IMAGE_HEIGHT)
            ImageFormat.PNG -> Triple(metadata.getDirectoriesOfType(PngDirectory::class.java), PngDirectory.TAG_IMAGE_WIDTH, PngDirectory.TAG_IMAGE_HEIGHT)
            ImageFormat.WEBP -> Triple(metadata.getDirectoriesOfType(WebpDirectory::class.java), WebpDirectory.TAG_IMAGE_WIDTH, WebpDirectory.TAG_IMAGE_HEIGHT)
            ImageFormat.HEIC -> Triple(metadata.getDirectoriesOfType(HeifDirectory::class.java), HeifDirectory.TAG_IMAGE_WIDTH, HeifDirectory.TAG_IMAGE_HEIGHT)
        }
        return directories.firstNotNullOfOrNull { directory ->
            val width = directory.getInteger(widthTag)
            val height = directory.getInteger(heightTag)
            if (width != null && height != null && width > 0 && height > 0) PixelSize(width, height) else null
        }
    }
}
