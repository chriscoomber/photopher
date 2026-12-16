package photopher.tools.perfdata.heic

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class HeicExifPatcherTest {
    private fun found(file: SyntheticHeif): ExifFields = assertIs<LocateResult.Found>(HeicExifPatcher.locate(file.bytes)).fields

    private fun assertFieldsOf(file: SyntheticHeif, fields: ExifFields) {
        assertEquals(file.pieces(file.dateAt, 20), fields.dateTimeOriginal.pieces)
        assertEquals(file.pieces(file.makeAt, 32), fields.make.pieces)
        assertEquals(file.pieces(file.modelAt, 32), fields.model.pieces)
        assertEquals(listOf(20, 32, 32), listOf(fields.dateTimeOriginal.length, fields.make.length, fields.model.length))
    }

    private fun text(bytes: ByteArray, span: FileSpan): String {
        val joined = span.pieces.fold(ByteArray(0)) { all, piece -> all + bytes.copyOfRange(piece.first.toInt(), piece.last.toInt() + 1) }
        return String(joined, Charsets.US_ASCII).trimEnd('\u0000', ' ')
    }

    private val values = ExifValues(LocalDateTime.of(2019, 7, 4, 9, 5, 3), "Canon", "Canon EOS 80D", Padding.NUL)

    @Test
    fun `finds the Exif fields through iinf and iloc in mdat`() {
        val file = SyntheticHeifBuilder.build()
        assertFieldsOf(file, found(file))
    }

    @Test
    fun `finds the Exif fields in idat`() {
        val file = SyntheticHeifBuilder.build(HeifLayout(ilocVersion = 1, exifInIdat = true))
        assertFieldsOf(file, found(file))
    }

    @Test
    fun `finds fields that cross from one extent into the next`() {
        // The cut falls inside the Make field (item bytes 78 to 109).
        val file = SyntheticHeifBuilder.build(HeifLayout(splitAt = 90))
        val fields = found(file)
        assertEquals(2, fields.make.pieces.size)
        assertFieldsOf(file, fields)
    }

    @Test
    fun `reads item info versions 0 and 1 and entry versions 2 and 3`() {
        for (iinf in 0..1) for (infe in 2..3) {
            val file = SyntheticHeifBuilder.build(HeifLayout(iinfVersion = iinf, infeVersion = infe))
            assertFieldsOf(file, found(file))
        }
    }

    @Test
    fun `reads item location versions 0, 1 and 2`() {
        for (version in 0..2) {
            val file = SyntheticHeifBuilder.build(HeifLayout(ilocVersion = version))
            assertFieldsOf(file, found(file))
        }
    }

    @Test
    fun `reads big-endian and little-endian Exif`() {
        for (bigEndian in listOf(true, false)) {
            val file = SyntheticHeifBuilder.build(HeifLayout(bigEndianExif = bigEndian))
            assertFieldsOf(file, found(file))
        }
    }

    @Test
    fun `a file without an Exif item is not found, with a reason`() {
        val result = HeicExifPatcher.locate(SyntheticHeifBuilder.build(HeifLayout(withExifItem = false)).bytes)
        assertEquals("no Exif item", assertIs<LocateResult.NotFound>(result).reason)
        assertIs<LocateResult.NotFound>(HeicExifPatcher.locate(ByteArray(12)))
    }

    @Test
    fun `an unsupported construction method is not found, with a reason`() {
        val result = HeicExifPatcher.locate(SyntheticHeifBuilder.build(HeifLayout(ilocVersion = 1, constructionMethod = 2)).bytes)
        assertEquals("unsupported Exif construction", assertIs<LocateResult.NotFound>(result).reason)
    }

    @Test
    fun `patching writes the date, make and model in place and keeps the length`() {
        val file = SyntheticHeifBuilder.build()
        val patched = HeicExifPatcher.patch(file.bytes, found(file), values)
        assertEquals(file.bytes.size, patched.size)
        val fields = found(file)
        assertEquals("2019:07:04 09:05:03", text(patched, fields.dateTimeOriginal))
        assertEquals("Canon", text(patched, fields.make))
        assertEquals("Canon EOS 80D", text(patched, fields.model))
        // The date is 19 characters then a NUL, the last byte of each text field is a NUL.
        assertEquals(0, patched[fields.dateTimeOriginal.pieces.last().last.toInt()].toInt())
        assertEquals(0, patched[fields.make.pieces.last().last.toInt()].toInt())
    }

    @Test
    fun `an undated patch writes spaces where the date was`() {
        val file = SyntheticHeifBuilder.build()
        val fields = found(file)
        val patched = HeicExifPatcher.patch(file.bytes, fields, values.copy(takenAt = null))
        val start = fields.dateTimeOriginal.pieces.first().first.toInt()
        assertEquals(" ".repeat(19), String(patched, start, 19, Charsets.US_ASCII))
        assertEquals(0, patched[start + 19].toInt())
    }

    @Test
    fun `space padding changes the bytes but not the trimmed text`() {
        val file = SyntheticHeifBuilder.build()
        val fields = found(file)
        val nul = HeicExifPatcher.patch(file.bytes, fields, values)
        val space = HeicExifPatcher.patch(file.bytes, fields, values.copy(padding = Padding.SPACE))
        assertTrue(!nul.contentEquals(space))
        assertEquals(text(nul, fields.make), text(space, fields.make))
        assertEquals(text(nul, fields.model), text(space, fields.model))
    }

    @Test
    fun `a variant longer than its field is refused`() {
        val file = SyntheticHeifBuilder.build()
        assertFailsWith<IllegalArgumentException> { HeicExifPatcher.patch(file.bytes, found(file), values.copy(make = "x".repeat(31))) }
        HeicExifPatcher.patch(file.bytes, found(file), values.copy(make = "x".repeat(30)))
    }

    @Test
    fun `nothing outside the three fields changes`() {
        val file = SyntheticHeifBuilder.build(HeifLayout(splitAt = 90))
        val fields = found(file)
        val patched = HeicExifPatcher.patch(file.bytes, fields, values)
        val inside = (fields.dateTimeOriginal.pieces + fields.make.pieces + fields.model.pieces).flatMap { it.toList() }.toSet()
        val changedOutside = file.bytes.indices.filter { file.bytes[it] != patched[it] && it.toLong() !in inside }
        assertContentEquals(emptyList(), changedOutside)
    }
}
