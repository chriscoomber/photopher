package photopher.media.metadata

import com.drew.metadata.Metadata
import com.drew.metadata.exif.ExifDirectoryBase
import com.drew.metadata.exif.ExifSubIFDDirectory
import com.drew.metadata.exif.GpsDirectory
import com.drew.metadata.png.PngDirectory
import com.drew.metadata.webp.WebpDirectory
import com.drew.metadata.xmp.XmpDirectory
import photopher.core.photo.RecordedSigns

/**
 * Finds, in the details metadata-extractor read, what helps tell a photo from other images. It says what is there;
 * what that means is the classifier's to decide. Pure.
 */
internal object RecordedSignsReader {
    /** The signs in [metadata]; [bytes] are the same file's, for the one mark the library doesn't report. */
    fun read(metadata: Metadata, bytes: ByteArray): RecordedSigns = RecordedSigns(
        hasCaptureDetails = hasExposure(metadata) || hasPosition(metadata) || hasCaptureXmp(metadata),
        markedAsScreenshot = comments(metadata).any { it.trim().equals(SCREENSHOT_COMMENT, ignoreCase = true) },
        hasTransparency = mayBeSeeThroughPng(metadata) || mayBeSeeThroughWebp(metadata, bytes),
        hasFewColours = pngs(metadata).any { it.getInteger(PngDirectory.TAG_COLOR_TYPE) == PNG_PALETTE },
    )

    private fun hasExposure(metadata: Metadata): Boolean = metadata.getDirectoriesOfType(ExifDirectoryBase::class.java).any { exif ->
        EXPOSURE_TAGS.any(exif::containsTag) || !exif.getString(ExifDirectoryBase.TAG_LENS_MODEL).isNullOrBlank()
    }

    private fun hasPosition(metadata: Metadata): Boolean =
        metadata.getDirectoriesOfType(GpsDirectory::class.java).any { gps -> gps.geoLocation?.isZero == false }

    /** Editing programs that write a new file often keep the camera's details only in their own XMP block. */
    private fun hasCaptureXmp(metadata: Metadata): Boolean =
        xmpValues(metadata) { path -> path in CAPTURE_XMP }.any { it.isNotBlank() }

    private fun comments(metadata: Metadata): List<String> {
        // The library's description removes the character set prefix the recorded comment starts with.
        val exif = metadata.getDirectoriesOfType(ExifSubIFDDirectory::class.java)
            .mapNotNull { it.getDescription(ExifSubIFDDirectory.TAG_USER_COMMENT) }
        // Kept as one text ("exif:UserComment") or per language ("exif:UserComment[1]").
        return exif + xmpValues(metadata) { path -> path.substringBefore('[') == COMMENT_XMP && !path.endsWith("lang") }
    }

    private fun xmpValues(metadata: Metadata, wanted: (path: String) -> Boolean): List<String> =
        metadata.getDirectoriesOfType(XmpDirectory::class.java).flatMap { xmp -> xmp.xmpProperties.filterKeys(wanted).values }

    private fun pngs(metadata: Metadata) = metadata.getDirectoriesOfType(PngDirectory::class.java)

    /** A transparency channel, or a colour named as see-through. Whether any pixel uses it takes decoding to know. */
    private fun mayBeSeeThroughPng(metadata: Metadata): Boolean = pngs(metadata).any { png ->
        png.getInteger(PngDirectory.TAG_COLOR_TYPE) in PNG_WITH_ALPHA || png.containsTag(PngDirectory.TAG_PALETTE_HAS_TRANSPARENCY)
    }

    private fun mayBeSeeThroughWebp(metadata: Metadata, bytes: ByteArray): Boolean =
        metadata.getDirectoriesOfType(WebpDirectory::class.java).any { it.getBooleanObject(WebpDirectory.TAG_HAS_ALPHA) == true } ||
            mayBeSeeThroughLossless(bytes)

    /**
     * A simple lossless WebP keeps its "alpha is used" bit in the picture's own header, which the library passes over:
     * RIFF header (12 bytes), "VP8L", chunk size, the 0x2F signature, then 14 bits of width, 14 of height and the bit.
     */
    private fun mayBeSeeThroughLossless(bytes: ByteArray): Boolean =
        bytes.size > 24 && String(bytes, 8, 8, Charsets.ISO_8859_1) == "WEBPVP8L" &&
            bytes[20] == 0x2F.toByte() && bytes[24].toInt() and 0x10 != 0

    private val EXPOSURE_TAGS = listOf(
        ExifDirectoryBase.TAG_EXPOSURE_TIME, ExifDirectoryBase.TAG_FNUMBER,
        ExifDirectoryBase.TAG_FOCAL_LENGTH, ExifDirectoryBase.TAG_ISO_EQUIVALENT,
    )

    private val CAPTURE_XMP = setOf(
        "tiff:Make", "tiff:Model", "exif:ExposureTime", "exif:FNumber", "exif:FocalLength", "exif:GPSLatitude", "aux:Lens",
    )

    private const val COMMENT_XMP = "exif:UserComment"

    /** What iPhones, Macs and some Android phones write in a screenshot, in every language. */
    private const val SCREENSHOT_COMMENT = "Screenshot"

    /** The PNG header's colour types: drawn from a palette, and grey or colour with a transparency channel. */
    private const val PNG_PALETTE = 3
    private val PNG_WITH_ALPHA = setOf(4, 6)
}
