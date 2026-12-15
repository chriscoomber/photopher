package photopher.media.decode

import photopher.core.photo.ImageFormat

/**
 * Decides whether an image's structure ends properly. Skia can paint part of a cut-off JPEG, PNG or
 * WebP, but a cut-off photo is damaged, so this makes the verdict the same every time.
 */
internal object CompletenessCheck {
    fun isComplete(bytes: ByteArray, format: ImageFormat): Boolean = when (format) {
        ImageFormat.JPEG -> jpegIsComplete(bytes)
        ImageFormat.PNG -> pngIsComplete(bytes)
        ImageFormat.WEBP -> webpIsComplete(bytes)
        // libheif reports truncation itself.
        ImageFormat.HEIC -> true
    }

    private fun u8(bytes: ByteArray, at: Int): Int = bytes[at].toInt() and 0xFF

    private fun jpegIsComplete(bytes: ByteArray): Boolean {
        var pos = 2 // after SOI (FF D8)
        while (true) {
            // Find the next marker: FF followed by a non-FF, non-zero byte (FF FF is fill).
            while (pos < bytes.size && u8(bytes, pos) != 0xFF) pos++
            while (pos < bytes.size && u8(bytes, pos) == 0xFF) pos++
            if (pos >= bytes.size) return false
            val marker = u8(bytes, pos)
            pos++
            when {
                marker == 0xD9 -> return true // EOI; anything after the first EOI is ignored
                marker == 0x00 || marker == 0x01 || marker in 0xD0..0xD8 -> continue // no length: stuffed zero, TEM, RSTn, SOI
                else -> {
                    if (pos + 2 > bytes.size) return false
                    val length = (u8(bytes, pos) shl 8) or u8(bytes, pos + 1)
                    if (length < 2 || pos + length > bytes.size) return false
                    pos += length // skip the segment, including an embedded thumbnail inside APP1
                    // After a scan header, entropy-coded data follows; the loop above skips to the next real marker
                    // (stuffed FF00 and RSTn have no length and are passed over by the `continue` branch).
                }
            }
        }
    }

    private fun pngIsComplete(bytes: ByteArray): Boolean {
        var pos = 8 // after the signature
        while (pos + 8 <= bytes.size) {
            val length = ((u8(bytes, pos).toLong() shl 24) or (u8(bytes, pos + 1).toLong() shl 16) or
                (u8(bytes, pos + 2).toLong() shl 8) or u8(bytes, pos + 3).toLong())
            val end = pos + 8L + length + 4L // length, type, data, CRC
            if (end > bytes.size) return false
            val isIend = bytes[pos + 4] == 'I'.code.toByte() && bytes[pos + 5] == 'E'.code.toByte() &&
                bytes[pos + 6] == 'N'.code.toByte() && bytes[pos + 7] == 'D'.code.toByte()
            if (isIend) return true
            pos = end.toInt()
        }
        return false
    }

    private fun webpIsComplete(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val riffSize = u8(bytes, 4).toLong() or (u8(bytes, 5).toLong() shl 8) or
            (u8(bytes, 6).toLong() shl 16) or (u8(bytes, 7).toLong() shl 24)
        return 8 + riffSize <= bytes.size
    }
}
