package photopher.media.decode

import photopher.core.photo.Orientation
import photopher.core.photo.PixelSize

/**
 * Row-major 3x3 affine matrix `[scaleX, skewX, transX, skewY, scaleY, transY]` (the bottom row is
 * always 0, 0, 1). Kept free of Skia; converted to Skia's matrix where it is drawn.
 */
data class AffineTransform(
    val scaleX: Float,
    val skewX: Float,
    val transX: Float,
    val skewY: Float,
    val scaleY: Float,
    val transY: Float,
) {
    /** The position this transform sends the point ([x], [y]) to. */
    fun map(x: Float, y: Float): Pair<Float, Float> =
        Pair(scaleX * x + skewX * y + transX, skewY * x + scaleY * y + transY)
}

/** What each EXIF orientation does to the stored pixels. */
object OrientationMath {
    /** The size of the picture once it is the right way up. */
    fun orientedSize(width: Int, height: Int, orientation: Orientation): PixelSize =
        if (orientation.swapsWidthAndHeight) PixelSize(height, width) else PixelSize(width, height)

    /**
     * Maps stored pixel coordinates (in a [width] x [height] picture) to upright coordinates, as
     * defined by the EXIF orientation table (for example code 6, "rotate 90 clockwise to be upright",
     * sends (x, y) to (height - y, x)).
     */
    fun transform(orientation: Orientation, width: Int, height: Int): AffineTransform {
        val w = width.toFloat()
        val h = height.toFloat()
        return when (orientation) {
            Orientation.NORMAL -> AffineTransform(1f, 0f, 0f, 0f, 1f, 0f)
            Orientation.MIRROR_HORIZONTAL -> AffineTransform(-1f, 0f, w, 0f, 1f, 0f)
            Orientation.ROTATE_180 -> AffineTransform(-1f, 0f, w, 0f, -1f, h)
            Orientation.MIRROR_VERTICAL -> AffineTransform(1f, 0f, 0f, 0f, -1f, h)
            Orientation.TRANSPOSE -> AffineTransform(0f, 1f, 0f, 1f, 0f, 0f)
            Orientation.ROTATE_90_CW -> AffineTransform(0f, -1f, h, 1f, 0f, 0f)
            Orientation.TRANSVERSE -> AffineTransform(0f, -1f, h, -1f, 0f, w)
            Orientation.ROTATE_270_CW -> AffineTransform(0f, 1f, 0f, -1f, 0f, w)
        }
    }
}
