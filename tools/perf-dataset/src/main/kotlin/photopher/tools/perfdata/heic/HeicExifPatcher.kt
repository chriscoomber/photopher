package photopher.tools.perfdata.heic

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Where a field's bytes are in the file: one or more (offset, length) pieces, in order. Each range is inclusive. */
data class FileSpan(val pieces: List<LongRange>) {
    /** The field's length in bytes. */
    val length: Int get() = pieces.sumOf { it.last - it.first + 1 }.toInt()
}

/** The three Exif fields the generator rewrites. */
data class ExifFields(val dateTimeOriginal: FileSpan, val make: FileSpan, val model: FileSpan)

/** What looking for the Exif fields gave. */
sealed interface LocateResult {
    /** All three fields were found. */
    data class Found(val fields: ExifFields) : LocateResult

    /** The template is not as expected; [reason] says what is missing. */
    data class NotFound(val reason: String) : LocateResult
}

/** What a padded text field is filled with after the text. */
enum class Padding { NUL, SPACE }

/** The values to write: a null [takenAt] writes spaces where the date was. */
data class ExifValues(val takenAt: LocalDateTime?, val make: String, val model: String, val padding: Padding)

/**
 * Finds the Exif fields inside a HEIC file's Exif item and overwrites them in place, so a few template files
 * become thousands of photos with different dates and cameras without being encoded again. Pure.
 */
object HeicExifPatcher {
    private val dateFormat = DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss")

    /** Finds the Exif item through meta/iinf/iloc and the three fields in its TIFF block. */
    fun locate(heic: ByteArray): LocateResult =
        try {
            locateOrThrow(heic)
        } catch (e: NotFoundException) {
            LocateResult.NotFound(e.message.orEmpty())
        } catch (e: IndexOutOfBoundsException) {
            LocateResult.NotFound("the file ends inside a box")
        }

    /**
     * A copy of [heic] with the fields overwritten in place; same length. Date: `yyyy:MM:dd HH:mm:ss`, then
     * NUL for the rest of the field; no date: 19 spaces, then NUL. Make and model: the text, then the padding
     * byte up to the last byte, which is NUL.
     */
    fun patch(heic: ByteArray, fields: ExifFields, values: ExifValues): ByteArray {
        require(fields.dateTimeOriginal.length >= 20) { "The date field is too short" }
        val out = heic.copyOf()
        val date = (values.takenAt?.format(dateFormat) ?: " ".repeat(19)).toByteArray(Charsets.US_ASCII)
        write(out, fields.dateTimeOriginal, date + ByteArray(fields.dateTimeOriginal.length - date.size))
        write(out, fields.make, padded(values.make, fields.make.length, values.padding))
        write(out, fields.model, padded(values.model, fields.model.length, values.padding))
        return out
    }

    private fun padded(text: String, length: Int, padding: Padding): ByteArray {
        require(text.length <= length - 2) { "\"$text\" does not fit a field of $length bytes with room to pad" }
        val bytes = ByteArray(length)
        val fill = if (padding == Padding.NUL) 0.toByte() else ' '.code.toByte()
        text.toByteArray(Charsets.US_ASCII).copyInto(bytes)
        for (i in text.length until length - 1) bytes[i] = fill
        return bytes
    }

    private fun write(target: ByteArray, span: FileSpan, bytes: ByteArray) {
        var from = 0
        for (piece in span.pieces) {
            val length = (piece.last - piece.first + 1).toInt()
            bytes.copyInto(target, piece.first.toInt(), from, from + length)
            from += length
        }
    }

    private class NotFoundException(reason: String) : Exception(reason)

    private fun notFound(reason: String): Nothing = throw NotFoundException(reason)

    /** A box: its type and the range of its payload (after the header). */
    private class Box(val type: String, val payloadStart: Int, val end: Int)

    private fun boxesIn(bytes: ByteArray, start: Int, end: Int): List<Box> {
        val boxes = mutableListOf<Box>()
        var at = start
        val buffer = ByteBuffer.wrap(bytes)
        while (at + 8 <= end) {
            var size = buffer.getInt(at).toLong() and 0xFFFFFFFFL
            val type = String(bytes, at + 4, 4, Charsets.ISO_8859_1)
            var header = 8
            if (size == 1L) {
                size = buffer.getLong(at + 8)
                header = 16
            } else if (size == 0L) {
                size = (end - at).toLong()
            }
            if (size < header || at + size > end) break
            boxes += Box(type, at + header, (at + size).toInt())
            at += size.toInt()
        }
        return boxes
    }

    private class ExifLocation(val pieces: List<LongRange>)

    private fun locateOrThrow(heic: ByteArray): LocateResult {
        val top = boxesIn(heic, 0, heic.size)
        val meta = top.firstOrNull { it.type == "meta" } ?: notFound("no meta box")
        // meta is a full box: four bytes of version and flags come first.
        val inside = boxesIn(heic, meta.payloadStart + 4, meta.end)
        val iinf = inside.firstOrNull { it.type == "iinf" } ?: notFound("no iinf box")
        val iloc = inside.firstOrNull { it.type == "iloc" } ?: notFound("no iloc box")
        val idat = inside.firstOrNull { it.type == "idat" }
        val itemId = exifItemId(heic, iinf) ?: notFound("no Exif item")
        val location = itemLocation(heic, iloc, idat, itemId)
        return LocateResult.Found(fieldsOf(heic, location))
    }

    private fun exifItemId(heic: ByteArray, iinf: Box): Long? {
        val buffer = ByteBuffer.wrap(heic)
        val version = heic[iinf.payloadStart].toInt() and 0xFF
        val entriesStart = iinf.payloadStart + 4 + if (version == 0) 2 else 4
        for (infe in boxesIn(heic, entriesStart, iinf.end).filter { it.type == "infe" }) {
            val entryVersion = heic[infe.payloadStart].toInt() and 0xFF
            var at = infe.payloadStart + 4
            val id: Long
            when (entryVersion) {
                2 -> { id = (buffer.getShort(at).toLong() and 0xFFFF); at += 2 }
                3 -> { id = buffer.getInt(at).toLong() and 0xFFFFFFFFL; at += 4 }
                else -> continue
            }
            at += 2 // protection index
            if (String(heic, at, 4, Charsets.ISO_8859_1) == "Exif") return id
        }
        return null
    }

    private fun itemLocation(heic: ByteArray, iloc: Box, idat: Box?, wanted: Long): ExifLocation {
        val buffer = ByteBuffer.wrap(heic)
        var at = iloc.payloadStart
        val version = heic[at].toInt() and 0xFF
        at += 4
        val sizes1 = heic[at++].toInt() and 0xFF
        val sizes2 = heic[at++].toInt() and 0xFF
        val offsetSize = sizes1 ushr 4
        val lengthSize = sizes1 and 0xF
        val baseSize = sizes2 ushr 4
        val indexSize = if (version >= 1) sizes2 and 0xF else 0
        fun number(size: Int): Long {
            var value = 0L
            repeat(size) { value = (value shl 8) or (heic[at++].toLong() and 0xFF) }
            return value
        }
        val itemCount: Long
        if (version < 2) { itemCount = buffer.getShort(at).toLong() and 0xFFFF; at += 2 } else { itemCount = buffer.getInt(at).toLong() and 0xFFFFFFFFL; at += 4 }
        for (item in 0 until itemCount) {
            val id: Long
            if (version < 2) { id = buffer.getShort(at).toLong() and 0xFFFF; at += 2 } else { id = buffer.getInt(at).toLong() and 0xFFFFFFFFL; at += 4 }
            var method = 0
            if (version >= 1) { method = buffer.getShort(at).toInt() and 0xF; at += 2 }
            at += 2 // data reference index
            val base = number(baseSize)
            val extents = buffer.getShort(at).toInt() and 0xFFFF
            at += 2
            val pieces = mutableListOf<LongRange>()
            repeat(extents) {
                number(indexSize)
                val offset = number(offsetSize)
                val length = number(lengthSize)
                when (method) {
                    0 -> pieces += (base + offset) until (base + offset + length)
                    1 -> {
                        val start = (idat ?: notFound("the Exif item is in idat but there is no idat box")).payloadStart
                        pieces += (start + base + offset) until (start + base + offset + length)
                    }
                    else -> if (id == wanted) notFound("unsupported Exif construction")
                }
            }
            if (id == wanted) {
                if (method > 1) notFound("unsupported Exif construction")
                return ExifLocation(pieces)
            }
        }
        notFound("no location for the Exif item")
    }

    /** The item's bytes joined in extent order, with a map from a logical range back to the file. */
    private class Logical(val heic: ByteArray, val pieces: List<LongRange>) {
        val bytes: ByteArray = pieces.fold(ByteArray(0)) { all, piece -> all + heic.copyOfRange(piece.first.toInt(), piece.last.toInt() + 1) }

        fun span(start: Int, length: Int): FileSpan {
            val out = mutableListOf<LongRange>()
            var skipped = 0
            var remaining = length
            for (piece in pieces) {
                val pieceLength = (piece.last - piece.first + 1).toInt()
                if (start + length <= skipped) break
                val from = maxOf(start - skipped, 0)
                if (from < pieceLength && remaining > 0) {
                    val take = minOf(pieceLength - from, remaining)
                    out += (piece.first + from)..(piece.first + from + take - 1)
                    remaining -= take
                }
                skipped += pieceLength
            }
            if (remaining > 0) notFound("a field runs past the end of the Exif item")
            return FileSpan(out)
        }
    }

    private fun fieldsOf(heic: ByteArray, location: ExifLocation): ExifFields {
        val item = Logical(heic, location.pieces)
        val bytes = item.bytes
        if (bytes.size < 12) notFound("the Exif item is too short")
        val tiff = 4 + ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN).getInt(0)
        val order = when (String(bytes, tiff, 2, Charsets.ISO_8859_1)) {
            "II" -> ByteOrder.LITTLE_ENDIAN
            "MM" -> ByteOrder.BIG_ENDIAN
            else -> notFound("the Exif block has no byte order mark")
        }
        val buffer = ByteBuffer.wrap(bytes).order(order)
        fun entries(ifdOffset: Int): Map<Int, IntArray> {
            val at = tiff + ifdOffset
            val count = buffer.getShort(at).toInt() and 0xFFFF
            return (0 until count).associate { index ->
                val entry = at + 2 + index * 12
                (buffer.getShort(entry).toInt() and 0xFFFF) to intArrayOf(
                    buffer.getShort(entry + 2).toInt() and 0xFFFF, buffer.getInt(entry + 4), buffer.getInt(entry + 8),
                )
            }
        }
        val ifd0 = entries(buffer.getInt(tiff + 4))
        val exifPointer = ifd0[0x8769] ?: notFound("no Exif IFD")
        val exif = entries(exifPointer[2])
        fun ascii(table: Map<Int, IntArray>, tag: Int, name: String): FileSpan {
            val entry = table[tag] ?: notFound("no $name")
            if (entry[0] != 2 || entry[1] <= 4) notFound("$name is not text stored outside its entry")
            return item.span(tiff + entry[2], entry[1])
        }
        return ExifFields(
            dateTimeOriginal = ascii(exif, 0x9003, "DateTimeOriginal"),
            make = ascii(ifd0, 0x010F, "Make"),
            model = ascii(ifd0, 0x0110, "Model"),
        )
    }
}
