package photopher.core.photo

import java.time.LocalDateTime

/** The catalog's ID of one photo (one image file row). */
@JvmInline
value class PhotoId(val value: Long)

/** The image formats Photopher reads. */
enum class ImageFormat { JPEG, PNG, HEIC, WEBP }

/** EXIF orientation: how the stored pixels must be turned to be the right way up. */
enum class Orientation(val exifCode: Int) {
    NORMAL(1),
    MIRROR_HORIZONTAL(2),
    ROTATE_180(3),
    MIRROR_VERTICAL(4),
    TRANSPOSE(5),
    ROTATE_90_CW(6),
    TRANSVERSE(7),
    ROTATE_270_CW(8);

    /** True for 5 to 8: the upright picture's width is the stored height. */
    val swapsWidthAndHeight: Boolean get() = exifCode >= 5

    companion object {
        /** Missing or out-of-range codes give [NORMAL]. */
        fun fromExifCode(code: Int?): Orientation = entries.firstOrNull { it.exifCode == code } ?: NORMAL
    }
}

/** The camera a photo was taken with, as recorded. Either part may be missing. */
data class Camera(val make: String?, val model: String?) {
    companion object {
        val NOT_RECORDED = Camera(null, null)
    }
}

/** A size in pixels. */
data class PixelSize(val width: Int, val height: Int)

/** A photo's own recorded details. Never contains file dates. */
data class PhotoDetails(
    /** As recorded, no time zone; null means no date. */
    val takenAt: LocalDateTime?,
    val camera: Camera,
    val orientation: Orientation,
    /** The stored (not oriented) size; null when the header has none. */
    val pixelSize: PixelSize?,
)

/** Staleness fingerprint of a file: if either value changes, what we know about it is out of date. */
data class Fingerprint(val sizeBytes: Long, val modifiedAtMillis: Long)

/** Whether the file is still where the catalog last saw it. */
enum class Presence { PRESENT, MISSING }

/**
 * What an image counts as. The app decides PHOTO or LEFT_OUT; the user can choose any of them, and her choice wins.
 * LEFT_OUT is an image waiting for the user to look at; NOT_PHOTO is one she has said is no photo, shown nowhere.
 */
enum class Verdict { PHOTO, LEFT_OUT, NOT_PHOTO }

/** Detects the format from the first bytes; the file name is never consulted. Pure. */
object ImageFormats {
    private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private val heicBrands = setOf("heic", "heix", "heim", "heis", "hevc", "hevx")
    private const val MIN_BYTES = 12

    /** The format of [bytes], or null for anything else (including fewer than 12 bytes). */
    fun detect(bytes: ByteArray): ImageFormat? {
        if (bytes.size < MIN_BYTES) return null
        return when {
            bytes.startsWith(0xFF, 0xD8, 0xFF) -> ImageFormat.JPEG
            pngSignature.indices.all { bytes[it] == pngSignature[it] } -> ImageFormat.PNG
            bytes.asciiAt(0, 4) == "RIFF" && bytes.asciiAt(8, 4) == "WEBP" -> ImageFormat.WEBP
            isHeic(bytes) -> ImageFormat.HEIC
            else -> null
        }
    }

    // An ftyp box: size (4 bytes), "ftyp", major brand, minor version, then compatible brands up to the box end.
    private fun isHeic(bytes: ByteArray): Boolean {
        if (bytes.asciiAt(4, 4) != "ftyp") return false
        val boxSize = ((bytes[0].toLong() and 0xFF) shl 24) or ((bytes[1].toLong() and 0xFF) shl 16) or
            ((bytes[2].toLong() and 0xFF) shl 8) or (bytes[3].toLong() and 0xFF)
        val end = minOf(if (boxSize < 16) bytes.size.toLong() else boxSize, bytes.size.toLong()).toInt()
        if (bytes.asciiAt(8, 4) in heicBrands) return true
        var offset = 16 // compatible brands start after the 4-byte minor version
        while (offset + 4 <= end) {
            if (bytes.asciiAt(offset, 4) in heicBrands) return true
            offset += 4
        }
        return false
    }

    private fun ByteArray.startsWith(vararg prefix: Int) = prefix.indices.all { this[it] == prefix[it].toByte() }

    private fun ByteArray.asciiAt(offset: Int, length: Int): String =
        if (offset + length > size) "" else String(this, offset, length, Charsets.ISO_8859_1)
}
