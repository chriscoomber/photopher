package photopher.media.decode

import photopher.core.photo.PixelSize
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A square inside a picture: its top-left corner and its side length, in pixels. */
data class IntSquare(val left: Int, val top: Int, val side: Int)

/** The arithmetic of scaling: "cover" (scale until the short side fits, then crop the centre square), fit-within and at-most-pixels. */
object CoverScaling {
    /** Size with the short side exactly [edge], aspect kept, each side rounded to nearest and at least 1. */
    fun coverSize(width: Int, height: Int, edge: Int): PixelSize {
        val scale = edge.toDouble() / min(width, height)
        return PixelSize(max(1, (width * scale).roundToInt()), max(1, (height * scale).roundToInt()))
    }

    /**
     * The largest size with the aspect kept that fits [maxWidth] x [maxHeight], never larger than the
     * picture; each side rounded to nearest and at least 1.
     */
    fun fitWithin(width: Int, height: Int, maxWidth: Int, maxHeight: Int): PixelSize {
        val scale = min(1.0, min(maxWidth.toDouble() / width, maxHeight.toDouble() / height))
        return PixelSize(
            min(width, max(1, (width * scale).roundToInt())),
            min(height, max(1, (height * scale).roundToInt())),
        )
    }

    /**
     * The largest size with the aspect kept whose width x height is at most [maxPixels], never larger than
     * the picture; each side rounded down (so the count is never exceeded) and at least 1.
     */
    fun atMostPixels(width: Int, height: Int, maxPixels: Long): PixelSize {
        val pixels = width.toLong() * height
        if (pixels <= maxPixels) return PixelSize(width, height)
        val scale = sqrt(maxPixels.toDouble() / pixels)
        var w = max(1, floor(width * scale).toInt())
        var h = max(1, floor(height * scale).toInt())
        // A very thin picture can't keep its shape at one pixel thick: the long side gives way instead.
        if (w.toLong() * h > maxPixels) {
            if (w >= h) w = max(1L, maxPixels / h).toInt() else h = max(1L, maxPixels / w).toInt()
        }
        return PixelSize(w, h)
    }

    /** side = min(w, h); left and top are the margins halved with integer division (an odd margin rounds down). */
    fun centreSquare(width: Int, height: Int): IntSquare {
        val side = min(width, height)
        return IntSquare((width - side) / 2, (height - side) / 2, side)
    }
}
