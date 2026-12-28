package photopher.media.fixtures

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** The details a fixture records in its Exif block. A null field is left out of the block. */
data class RecordedDetails(
    val takenAt: LocalDateTime? = null,
    val make: String? = null,
    val model: String? = null,
    val orientation: Int? = null,
    /** The aperture in tenths (28 is f/2.8), as cameras record it. */
    val apertureTenths: Int? = null,
    val comment: String? = null,
) {
    val isEmpty: Boolean get() = this == RecordedDetails()
}

/**
 * Writes a minimal big-endian TIFF block, as an Exif block holds it: IFD0 with Make (0x010F), Model
 * (0x0110), Orientation (0x0112) and the Exif IFD pointer (0x8769); the Exif IFD with
 * FNumber (0x829D), DateTimeOriginal (0x9003) and UserComment (0x9286). Entries are sorted by tag.
 */
object ExifBlock {
    private const val TYPE_ASCII = 2
    private const val TYPE_SHORT = 3
    private const val TYPE_LONG = 4
    private const val TYPE_RATIONAL = 5
    private const val TYPE_UNDEFINED = 7
    private val dateFormat = DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss")

    /** One IFD entry: its value is either inline (4 bytes or fewer) or placed in the data area. */
    private class Entry(val tag: Int, val type: Int, val count: Int, val value: ByteArray)

    /** The TIFF block, starting at the byte order mark `MM`. */
    fun tiff(details: RecordedDetails): ByteArray {
        val exifEntries = listOfNotNull(
            details.apertureTenths?.let { Entry(0x829D, TYPE_RATIONAL, 1, ByteBuffer.allocate(8).putInt(it).putInt(10).array()) },
            details.takenAt?.let { Entry(0x9003, TYPE_ASCII, 20, ascii(dateFormat.format(it))) },
            // The comment starts with the name of its character set, padded to 8 bytes.
            details.comment?.let { "ASCII\u0000\u0000\u0000$it".toByteArray(Charsets.US_ASCII) }?.let { Entry(0x9286, TYPE_UNDEFINED, it.size, it) },
        )
        // IFD0 starts right after the 8-byte header. The Exif IFD follows IFD0 and its data area.
        val ifd0Count = listOfNotNull(details.make, details.model, details.orientation).size + (if (exifEntries.isEmpty()) 0 else 1)
        val ifd0Size = ifdSize(ifd0Count)
        val ifd0Data = listOfNotNull(
            details.make?.let { Entry(0x010F, TYPE_ASCII, it.length + 1, ascii(it)) },
            details.model?.let { Entry(0x0110, TYPE_ASCII, it.length + 1, ascii(it)) },
        ).sumOf { dataLength(it) }
        val exifIfdOffset = 8 + ifd0Size + ifd0Data

        val ifd0 = listOfNotNull(
            details.make?.let { Entry(0x010F, TYPE_ASCII, it.length + 1, ascii(it)) },
            details.model?.let { Entry(0x0110, TYPE_ASCII, it.length + 1, ascii(it)) },
            details.orientation?.let { Entry(0x0112, TYPE_SHORT, 1, shortValue(it)) },
            if (exifEntries.isEmpty()) null else Entry(0x8769, TYPE_LONG, 1, ByteBuffer.allocate(4).putInt(exifIfdOffset).array()),
        )
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf('M'.code.toByte(), 'M'.code.toByte(), 0, 0x2A))
        out.write(ByteBuffer.allocate(4).putInt(8).array())
        writeIfd(out, ifd0, firstDataOffset = 8 + ifd0Size)
        if (exifEntries.isNotEmpty()) writeIfd(out, exifEntries, firstDataOffset = exifIfdOffset + ifdSize(exifEntries.size))
        return out.toByteArray()
    }

    /** The APP1 segment (marker, length, `Exif\0\0`, TIFF) a JPEG carries, or null when there is nothing to record. */
    fun jpegSegment(details: RecordedDetails): ByteArray? {
        if (details.isEmpty) return null
        val tiff = tiff(details)
        val payload = "Exif\u0000\u0000".toByteArray(Charsets.ISO_8859_1) + tiff
        return ByteBuffer.allocate(4 + payload.size).order(ByteOrder.BIG_ENDIAN)
            .put(0xFF.toByte()).put(0xE1.toByte()).putShort((payload.size + 2).toShort()).put(payload).array()
    }

    /** Puts [segment] right after the SOI marker of [jpeg]. */
    fun insertIntoJpeg(jpeg: ByteArray, segment: ByteArray): ByteArray = jpeg.copyOfRange(0, 2) + segment + jpeg.copyOfRange(2, jpeg.size)

    private fun ascii(text: String): ByteArray = text.toByteArray(Charsets.US_ASCII) + 0
    private fun shortValue(value: Int): ByteArray = ByteBuffer.allocate(4).putShort(value.toShort()).putShort(0).array()
    private fun ifdSize(entryCount: Int): Int = 2 + 12 * entryCount + 4
    private fun dataLength(entry: Entry): Int = if (entry.value.size <= 4) 0 else entry.value.size + entry.value.size % 2

    private fun writeIfd(out: ByteArrayOutputStream, entries: List<Entry>, firstDataOffset: Int) {
        val sorted = entries.sortedBy { it.tag }
        val buffer = ByteBuffer.allocate(ifdSize(sorted.size)).order(ByteOrder.BIG_ENDIAN)
        buffer.putShort(sorted.size.toShort())
        val data = ByteArrayOutputStream()
        for (entry in sorted) {
            buffer.putShort(entry.tag.toShort()).putShort(entry.type.toShort()).putInt(entry.count)
            if (entry.value.size <= 4) {
                buffer.put(entry.value.copyOf(4))
            } else {
                buffer.putInt(firstDataOffset + data.size())
                data.write(entry.value)
                if (entry.value.size % 2 == 1) data.write(0) // keep data words even
            }
        }
        buffer.putInt(0) // no next IFD
        out.write(buffer.array())
        out.write(data.toByteArray())
    }
}
