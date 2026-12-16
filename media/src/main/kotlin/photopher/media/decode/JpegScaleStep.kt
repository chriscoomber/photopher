package photopher.media.decode

import photopher.core.photo.PixelSize

/** libjpeg-turbo's scaled sizes: a JPEG can be decoded at k/8 of its size, k from 1 to 8. Pure. */
internal object JpegScaleStep {
    /**
     * The smallest k in 1..8 with `ceil(width*k/8) >= minWidth` and `ceil(height*k/8) >= minHeight`;
     * 8 (full size) when no smaller one does, which includes a picture already smaller than the minimum.
     */
    fun eighths(width: Int, height: Int, minWidth: Int, minHeight: Int): Int =
        (1..7).firstOrNull { k ->
            scaledSize(width, height, k).let { it.width >= minWidth && it.height >= minHeight }
        } ?: 8

    /** `(ceil(width*k/8), ceil(height*k/8))`. */
    fun scaledSize(width: Int, height: Int, k: Int): PixelSize =
        PixelSize(ceilEighths(width, k), ceilEighths(height, k))

    private fun ceilEighths(length: Int, k: Int): Int = ((length.toLong() * k + 7) / 8).toInt()
}
