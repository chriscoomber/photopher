package photopher.media.decode

import photopher.core.photo.PixelSize
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A square inside a picture: its top-left corner and its side length, in pixels. */
data class IntSquare(val left: Int, val top: Int, val side: Int)

/** The arithmetic of "cover" scaling: scale until the short side fits, then crop the centre square. */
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

    /** side = min(w, h); left and top are the margins halved with integer division (an odd margin rounds down). */
    fun centreSquare(width: Int, height: Int): IntSquare {
        val side = min(width, height)
        return IntSquare((width - side) / 2, (height - side) / 2, side)
    }
}
