package photopher.media.decode

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Codec
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Data
import org.jetbrains.skia.ImageInfo
import photopher.core.photo.ImageFormats
import photopher.core.ports.SeeThroughCheck
import photopher.core.ports.SeeThroughLook

/**
 * Looks for see-through pixels with Skia, on [cpu]. Separate from [PictureDecoder], whose pictures are always drawn on
 * white and so no longer show it. PNG and WebP; HEIC, whose header never says it may be see-through, is unreadable here.
 */
class PixelSeeThroughCheck(private val cpu: CoroutineDispatcher) : SeeThroughCheck {
    override suspend fun look(bytes: ByteArray): SeeThroughLook = withContext(cpu) { lookNow(bytes) }

    private fun lookNow(bytes: ByteArray): SeeThroughLook {
        val format = ImageFormats.detect(bytes) ?: return SeeThroughLook.UNREADABLE
        // Skia leaves the missing part of a cut-off picture see-through.
        if (!CompletenessCheck.isComplete(bytes, format)) return SeeThroughLook.UNREADABLE
        return try {
            if (hasSeeThroughPixel(rgbaOf(bytes))) SeeThroughLook.SEE_THROUGH else SeeThroughLook.SOLID
        } catch (_: Exception) {
            // Skia reports pictures it can't decode by throwing.
            SeeThroughLook.UNREADABLE
        }
    }

    private fun rgbaOf(bytes: ByteArray): ByteArray = Data.makeFromBytes(bytes).use { data ->
        Codec.makeFromData(data).use { codec ->
            codec.readPixels().use { bitmap ->
                val info = ImageInfo(bitmap.width, bitmap.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
                checkNotNull(bitmap.readPixels(info, bitmap.width * RGBA_BYTES, 0, 0)) { "Could not copy the pixels out" }
            }
        }
    }

    private fun hasSeeThroughPixel(rgba: ByteArray): Boolean =
        (RGBA_BYTES - 1 until rgba.size step RGBA_BYTES).any { alpha -> (rgba[alpha].toInt() and 0xFF) < HALF_SOLID }

    private companion object {
        const val RGBA_BYTES = 4

        /** Resizing and cropping can leave a photo's outermost pixels a little see-through; an icon's surround is wholly so. */
        const val HALF_SOLID = 128
    }
}
