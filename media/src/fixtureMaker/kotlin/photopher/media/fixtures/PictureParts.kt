package photopher.media.fixtures

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream

/** Adds the parts of a PNG that Skia's encoder can't be asked for. */
internal object PngParts {
    private const val SIGNATURE_BYTES = 8

    /** The signature and the header chunk, which comes first in every PNG: length, type, 13 bytes, checksum. */
    private const val HEADER_END = SIGNATURE_BYTES + 25

    /** [png] with a TIFF block in an `eXIf` chunk. */
    fun withExif(png: ByteArray, tiff: ByteArray): ByteArray = insert(png, chunk("eXIf", tiff))

    /** [png] with [xmp] in the text chunk programs keep it in: keyword, not compressed, no language. */
    fun withXmp(png: ByteArray, xmp: String): ByteArray =
        insert(png, chunk("iTXt", "XML:com.adobe.xmp".toByteArray() + ByteArray(5) + xmp.toByteArray()))

    /** A picture of stripes drawn from a palette of four colours. */
    fun withPalette(width: Int, height: Int): ByteArray {
        val header = ByteBuffer.allocate(13).putInt(width).putInt(height).put(8).put(3).put(0).put(0).put(0).array()
        val palette = byteArrayOf(-1, -1, -1, 40, 40, 40, 120, 120, -56, -56, 60, 60)
        val pixels = ByteArrayOutputStream()
        DeflaterOutputStream(pixels).use { out ->
            for (y in 0 until height) out.write(ByteArray(width + 1) { x -> if (x == 0) 0 else (y / 16 % 4).toByte() })
        }
        val signature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        return signature + chunk("IHDR", header) + chunk("PLTE", palette) + chunk("IDAT", pixels.toByteArray()) + chunk("IEND", ByteArray(0))
    }

    private fun insert(png: ByteArray, chunk: ByteArray): ByteArray = png.copyOf(HEADER_END) + chunk + png.copyOfRange(HEADER_END, png.size)

    private fun chunk(type: String, data: ByteArray): ByteArray {
        val named = type.toByteArray(Charsets.US_ASCII) + data
        val checksum = CRC32().apply { update(named) }.value.toInt()
        return ByteBuffer.allocate(8 + named.size).putInt(data.size).put(named).putInt(checksum).array()
    }
}

/** Adds details to a WebP: they need the format's extended header, which Skia writes only for see-through pictures. */
internal object WebpParts {
    private const val RIFF_HEADER_BYTES = 12
    private const val HAS_EXIF = 0x08

    /** The simple [webp] of [width] x [height] as an extended one with a TIFF block in its `EXIF` chunk. */
    fun withExif(webp: ByteArray, width: Int, height: Int, tiff: ByteArray): ByteArray {
        val extended = little(10).putInt(HAS_EXIF).put(threeBytes(width - 1)).put(threeBytes(height - 1)).array()
        val body = "WEBP".toByteArray() + chunk("VP8X", extended) + webp.copyOfRange(RIFF_HEADER_BYTES, webp.size) + chunk("EXIF", tiff)
        return "RIFF".toByteArray() + little(4).putInt(body.size).array() + body
    }

    /** A chunk with its padding byte when its data has an odd length. */
    private fun chunk(type: String, data: ByteArray): ByteArray =
        type.toByteArray(Charsets.US_ASCII) + little(4).putInt(data.size).array() + data + ByteArray(data.size % 2)

    private fun little(size: Int) = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
    private fun threeBytes(value: Int) = byteArrayOf(value.toByte(), (value shr 8).toByte(), (value shr 16).toByte())
}
