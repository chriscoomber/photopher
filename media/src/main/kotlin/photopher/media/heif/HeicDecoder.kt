package photopher.media.heif

import photopher.core.photo.PixelSize
import photopher.core.ports.RgbaPicture

/** Which image of a HEIC file a decode used. */
enum class HeicSource { THUMBNAIL, PRIMARY }

/** The result of decoding a HEIC file. */
sealed interface HeicDecodeResult {
    /** [pixels] are upright: the container's rotation and mirroring are already applied. [source] says which image was decoded. */
    data class Decoded(val pixels: RgbaPicture, val source: HeicSource) : HeicDecodeResult

    /** The file is cut off, unreadable, or has no decodable picture. */
    data object Damaged : HeicDecodeResult
}

/**
 * The HEIC boundary: decodes a HEIC file from its bytes (never a path). Blocking, so call it on the
 * CPU context. The container's transformations (rotation, mirroring) are applied, never the EXIF
 * orientation. Never throws for bad input.
 */
interface HeicDecoder {
    /**
     * Decodes the picture. [minShortSide]: use the smallest embedded thumbnail whose short side is at
     * least this; null means the primary image.
     */
    fun decode(bytes: ByteArray, minShortSide: Int?): HeicDecodeResult

    /** True when an HEVC decoder is present. */
    fun hasHevcDecoder(): Boolean

    /** True when an HEVC encoder is present. The shipped build has none; this proves it. */
    fun hasHevcEncoder(): Boolean
}

/** Chooses which embedded thumbnail to decode. */
internal object ThumbnailChoice {
    /**
     * The index of the smallest thumbnail (by area) whose short side is at least [minShortSide]; the
     * first one when sizes tie; null when none is big enough.
     */
    fun choose(sizes: List<PixelSize>, minShortSide: Int): Int? =
        sizes.withIndex()
            .filter { minOf(it.value.width, it.value.height) >= minShortSide }
            .minByOrNull { it.value.width.toLong() * it.value.height }
            ?.index
}
