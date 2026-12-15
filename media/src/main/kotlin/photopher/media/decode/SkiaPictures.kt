package photopher.media.decode

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import photopher.core.ports.RgbaPicture

/**
 * Converts between the library-free [RgbaPicture] and Skia images. Both directions copy, so no Skia
 * object ever has to cross the decoder's boundary. The caller closes the returned [Image].
 */
internal object SkiaPictures {
    private fun rgbaInfo(width: Int, height: Int) =
        ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)

    /** RGBA_8888, unpremultiplied, like the picture. */
    fun toImage(picture: RgbaPicture): Image =
        Image.makeRaster(rgbaInfo(picture.width, picture.height), picture.rgba, picture.width * 4)

    /** Reads every pixel as RGBA_8888, unpremultiplied, rows packed. */
    fun toRgba(image: Image): RgbaPicture {
        val info = rgbaInfo(image.width, image.height)
        Bitmap().use { bitmap ->
            check(bitmap.allocPixels(info)) { "Could not allocate ${image.width} x ${image.height} pixels" }
            check(image.readPixels(bitmap)) { "Could not read the pixels of the image" }
            val bytes = checkNotNull(bitmap.readPixels(info, image.width * 4, 0, 0)) { "Could not copy the pixels out" }
            return RgbaPicture(image.width, image.height, bytes)
        }
    }
}
