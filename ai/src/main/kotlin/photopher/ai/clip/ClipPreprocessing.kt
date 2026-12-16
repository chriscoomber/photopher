package photopher.ai.clip

import photopher.core.ports.RgbaPicture
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** CLIP's image preprocessing. Pure. */
object ClipPreprocessing {
    /** The side of the square CLIP's image encoder takes. */
    const val EDGE = 224

    /** CLIP's per-channel mean, in the order red, green, blue. */
    val MEAN = floatArrayOf(0.48145466f, 0.4578275f, 0.40821073f)

    /** CLIP's per-channel standard deviation, in the order red, green, blue. */
    val STD = floatArrayOf(0.26862954f, 0.26130258f, 0.27577711f)

    /**
     * 3 x 224 x 224 floats, channel planes red, green, blue, each row by row. The picture is scaled so its
     * short side is 224 (bilinear, sampled at pixel centres, aspect kept, long side rounded to nearest), the
     * centre 224 x 224 is cut out (offsets by integer division) and each value becomes
     * `((value / 255) - mean) / std`. Alpha is ignored.
     */
    fun toInput(picture: RgbaPicture): FloatArray {
        val scaledWidth = scaledSide(picture.width, picture.height)
        val scaledHeight = scaledSide(picture.height, picture.width)
        val offsetX = (scaledWidth - EDGE) / 2
        val offsetY = (scaledHeight - EDGE) / 2
        val stepX = picture.width.toFloat() / scaledWidth
        val stepY = picture.height.toFloat() / scaledHeight
        val plane = EDGE * EDGE
        val out = FloatArray(3 * plane)
        for (y in 0 until EDGE) {
            val sourceY = (y + offsetY + 0.5f) * stepY - 0.5f
            for (x in 0 until EDGE) {
                val sourceX = (x + offsetX + 0.5f) * stepX - 0.5f
                for (channel in 0 until 3) {
                    val value = bilinear(picture, sourceX, sourceY, channel)
                    out[channel * plane + y * EDGE + x] = (value / 255f - MEAN[channel]) / STD[channel]
                }
            }
        }
        return out
    }

    /** The scaled length of the side [length] when the other side [other] is scaled to [EDGE] if it is the short one. */
    private fun scaledSide(length: Int, other: Int): Int =
        if (length <= other) EDGE else max(EDGE, (length.toDouble() * EDGE / other).roundToInt())

    private fun bilinear(picture: RgbaPicture, x: Float, y: Float, channel: Int): Float {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = x - x0
        val fy = y - y0
        fun at(px: Int, py: Int): Float =
            (picture.rgba[(min(max(py, 0), picture.height - 1) * picture.width + min(max(px, 0), picture.width - 1)) * 4 + channel].toInt() and 0xFF).toFloat()
        val top = at(x0, y0) * (1 - fx) + at(x0 + 1, y0) * fx
        val bottom = at(x0, y0 + 1) * (1 - fx) + at(x0 + 1, y0 + 1) * fx
        return top * (1 - fy) + bottom * fy
    }
}

/** One run of the image encoder. [Embedded] compares by content. */
sealed interface ClipRunResult {
    /** The picture's embedding. */
    data class Embedded(val vector: FloatArray) : ClipRunResult {
        override fun equals(other: Any?): Boolean = other is Embedded && vector.contentEquals(other.vector)

        override fun hashCode(): Int = vector.contentHashCode()
    }

    /** The run could not be made; [reason] is for a developer. */
    data class Failed(val reason: String) : ClipRunResult
}

/** What the embedder needs from the model; [ClipModel] implements it and tests fake it. */
interface ClipImageEncoder : AutoCloseable {
    /** Opens the model; see [ClipOpenResult]. Blocking. */
    fun open(): ClipOpenResult

    /** Runs the encoder on one preprocessed input (150,528 floats). Blocking. Failed when the model is not open. */
    fun imageEmbedding(input: FloatArray): ClipRunResult
}
