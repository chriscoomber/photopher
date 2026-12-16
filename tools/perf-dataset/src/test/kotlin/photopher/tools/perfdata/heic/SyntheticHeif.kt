package photopher.tools.perfdata.heic

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Where the generated file keeps its Exif item, and where inside the item each field starts (for the tests' expectations). */
class SyntheticHeif(val bytes: ByteArray, val itemPieces: List<LongRange>, val dateAt: Int, val makeAt: Int, val modelAt: Int) {
    /** The file pieces for the logical range [start, start + length) of the item. */
    fun pieces(start: Int, length: Int): List<LongRange> {
        val out = mutableListOf<LongRange>()
        var skipped = 0
        var remaining = length
        for (piece in itemPieces) {
            val size = (piece.last - piece.first + 1).toInt()
            val from = maxOf(start - skipped, 0)
            if (from < size && remaining > 0) {
                val take = minOf(size - from, remaining)
                out += (piece.first + from)..(piece.first + from + take - 1)
                remaining -= take
            }
            skipped += size
        }
        return out
    }
}

/** How a synthetic file is laid out. */
data class HeifLayout(
    val ilocVersion: Int = 0,
    val iinfVersion: Int = 0,
    val infeVersion: Int = 2,
    val bigEndianExif: Boolean = true,
    val exifInIdat: Boolean = false,
    /** Logical offset in the item where the item is cut into two extents with a gap between them; null for one extent. */
    val splitAt: Int? = null,
    val withExifItem: Boolean = true,
    val constructionMethod: Int = 0,
)

/** Builds small HEIF-shaped files: the boxes the patcher reads, an image item and (optionally) an Exif item. */
object SyntheticHeifBuilder {
    const val MAKE_LENGTH = 32
    const val MODEL_LENGTH = 32
    const val DATE_LENGTH = 20
    private const val IMAGE_SIZE = 10
    private const val GAP = 5

    private fun box(type: String, payload: ByteArray): ByteArray =
        ByteBuffer.allocate(8 + payload.size).putInt(8 + payload.size).put(type.toByteArray(Charsets.ISO_8859_1)).put(payload).array()

    private fun fullBox(type: String, version: Int, payload: ByteArray): ByteArray = box(type, byteArrayOf(version.toByte(), 0, 0, 0) + payload)

    private fun u16(v: Int) = byteArrayOf((v shr 8).toByte(), v.toByte())
    private fun u32(v: Int) = ByteBuffer.allocate(4).putInt(v).array()

    /** The item: 4 bytes of offset to the TIFF header, `Exif\0\0`, then a TIFF block with the three fields. */
    fun exifItem(order: ByteOrder, make: String = "Template Maker", model: String = "Template Model", date: String = "2024:01:01 12:00:00"): Triple<ByteArray, IntArray, Int> {
        val tiff = ByteBuffer.allocate(152).order(order)
        tiff.put(if (order == ByteOrder.BIG_ENDIAN) "MM".toByteArray() else "II".toByteArray())
        tiff.putShort(42).putInt(8)
        tiff.putShort(3)
        fun entry(tag: Int, type: Int, count: Int, value: Int) { tiff.putShort(tag.toShort()).putShort(type.toShort()).putInt(count).putInt(value) }
        entry(0x010F, 2, MAKE_LENGTH, 68)
        entry(0x0110, 2, MODEL_LENGTH, 100)
        entry(0x8769, 4, 1, 50)
        tiff.putInt(0)
        tiff.putShort(1)
        entry(0x9003, 2, DATE_LENGTH, 132)
        tiff.putInt(0)
        tiff.position(68).put(make.toByteArray())
        tiff.position(100).put(model.toByteArray())
        tiff.position(132).put(date.toByteArray())
        val item = ByteBuffer.allocate(4 + 6 + 152).putInt(6).put("Exif\u0000\u0000".toByteArray(Charsets.ISO_8859_1)).put(tiff.array()).array()
        val base = 10
        return Triple(item, intArrayOf(base + 132, base + 68, base + 100), item.size)
    }

    fun build(layout: HeifLayout = HeifLayout()): SyntheticHeif {
        val (item, fieldAt, _) = exifItem(if (layout.bigEndianExif) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN)
        // Two passes: box sizes do not depend on the offsets, so the first pass finds where the data starts.
        val first = assemble(layout, item, 0)
        val dataStart = first.size
        val second = assemble(layout, item, dataStart)
        val pieces = mutableListOf<LongRange>()
        if (layout.withExifItem) {
            val dataBase = if (layout.exifInIdat) idatPayloadStart(second) else dataStart + 8L + IMAGE_SIZE
            val split = layout.splitAt
            if (split == null) pieces += dataBase until dataBase + item.size
            else {
                pieces += dataBase until dataBase + split
                pieces += (dataBase + split + GAP) until (dataBase + split + GAP + item.size - split)
            }
        }
        return SyntheticHeif(second, pieces, fieldAt[0], fieldAt[1], fieldAt[2])
    }

    private fun idatPayloadStart(file: ByteArray): Long {
        var at = 0
        // ftyp, then meta; idat is the last box inside meta, so its payload starts 8 bytes before meta's end less its content.
        while (at < file.size) {
            val size = ByteBuffer.wrap(file).getInt(at)
            if (String(file, at + 4, 4) == "meta") {
                var inner = at + 12
                while (inner < at + size) {
                    val innerSize = ByteBuffer.wrap(file).getInt(inner)
                    if (String(file, inner + 4, 4) == "idat") return inner + 8L
                    inner += innerSize
                }
            }
            at += size
        }
        error("no idat")
    }

    /** The file up to the start of the data in `mdat` (the mdat header is the last thing returned); the data follows in [assemble]'s result. */
    private fun assemble(layout: HeifLayout, item: ByteArray, dataStart: Int): ByteArray {
        val ftyp = box("ftyp", "heic".toByteArray() + u32(0) + "heic".toByteArray())
        val infe = ByteArrayOutputStream()
        fun infeBox(id: Int, type: String) {
            val idBytes = if (layout.infeVersion == 3) u32(id) else u16(id)
            infe.write(fullBox("infe", layout.infeVersion, idBytes + u16(0) + type.toByteArray() + byteArrayOf(0)))
        }
        infeBox(1, "hvc1")
        if (layout.withExifItem) infeBox(2, "Exif")
        val itemCount = if (layout.withExifItem) 2 else 1
        val iinf = fullBox("iinf", layout.iinfVersion, (if (layout.iinfVersion == 0) u16(itemCount) else u32(itemCount)) + infe.toByteArray())

        val dataBase = dataStart + 8 // after the mdat header
        val iloc = ByteArrayOutputStream()
        iloc.write(byteArrayOf(0x44, if (layout.ilocVersion >= 1) 0x00 else 0x00))
        iloc.write(if (layout.ilocVersion < 2) u16(itemCount) else u32(itemCount))
        fun ilocItem(id: Int, method: Int, extents: List<Pair<Int, Int>>) {
            iloc.write(if (layout.ilocVersion < 2) u16(id) else u32(id))
            if (layout.ilocVersion >= 1) iloc.write(u16(method))
            iloc.write(u16(0))
            iloc.write(u16(extents.size))
            for ((offset, length) in extents) iloc.write(u32(offset) + u32(length))
        }
        ilocItem(1, 0, listOf(dataBase to IMAGE_SIZE))
        if (layout.withExifItem) {
            val method = if (layout.constructionMethod != 0) layout.constructionMethod else if (layout.exifInIdat) 1 else 0
            val split = layout.splitAt
            val extents = when {
                method == 1 && split == null -> listOf(0 to item.size)
                method == 1 -> listOf(0 to split!!, (split + GAP) to (item.size - split))
                split == null -> listOf((dataBase + IMAGE_SIZE) to item.size)
                else -> listOf((dataBase + IMAGE_SIZE) to split, (dataBase + IMAGE_SIZE + split + GAP) to (item.size - split))
            }
            ilocItem(2, method, extents)
        }
        val ilocBox = fullBox("iloc", layout.ilocVersion, iloc.toByteArray())
        val idat = if (layout.exifInIdat) box("idat", spread(item, layout.splitAt)) else ByteArray(0)
        val meta = fullBox("meta", 0, iinf + ilocBox + idat)
        val mdatPayload = ByteArray(IMAGE_SIZE) { 0xAA.toByte() } + (if (layout.exifInIdat) ByteArray(0) else spread(item, layout.splitAt))
        val mdat = box("mdat", mdatPayload)
        val head = ftyp + meta
        return if (dataStart == 0) head else head + mdat
    }

    /** The item with a gap of junk after the cut, when split. */
    private fun spread(item: ByteArray, splitAt: Int?): ByteArray =
        if (splitAt == null) item else item.copyOfRange(0, splitAt) + ByteArray(GAP) { 0x55 } + item.copyOfRange(splitAt, item.size)
}
