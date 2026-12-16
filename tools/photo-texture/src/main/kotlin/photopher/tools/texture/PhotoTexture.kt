package photopher.tools.texture

import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Color
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Point
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Photo-like texture: gradients, shapes and noise at several scales, so a JPEG of it is about as big as a
 * real photo's and a small preview of it is about as big as a real photo's preview. Deterministic per seed.
 *
 * Changing anything here changes the pictures of every generated library, so the committed HEIC template and
 * the generator's version number must change with it.
 */
object PhotoTexture {
    private const val SHAPES = 40

    /** Noise amplitudes (levels either way before blending) for cells of 1/32 of the short side, 1/256, and one pixel; tuned so a 12 MP JPEG is 2 to 4 MB and its preview about 12 to 18 KB. */
    private const val COARSE_LEVELS = 60
    private const val FINE_LEVELS = 25
    private const val PIXEL_LEVELS = 10

    private val sampling = FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE)

    /** A [width] x [height] picture decided only by [seed]. The caller closes the Image. */
    fun draw(width: Int, height: Int, seed: Long): Image {
        require(width > 0 && height > 0) { "The picture needs a size" }
        val random = Random(seed)
        val short = minOf(width, height).toFloat()
        Surface.makeRasterN32Premul(width, height).use { surface ->
            val canvas = surface.canvas
            drawGradient(canvas, width, height, random)
            repeat(SHAPES) { drawShape(canvas, width, height, short, random) }
            addNoise(canvas, width, height, short.toInt(), (short / 32).toInt().coerceAtLeast(2), COARSE_LEVELS, random)
            addNoise(canvas, width, height, short.toInt(), (short / 256).toInt().coerceAtLeast(2), FINE_LEVELS, random)
            addPixelNoise(canvas, width, height, random)
            return surface.makeImageSnapshot()
        }
    }

    private fun randomColour(random: Random, alpha: Int = 255) =
        Color.makeARGB(alpha, random.nextInt(40, 230), random.nextInt(40, 230), random.nextInt(40, 230))

    private fun drawGradient(canvas: org.jetbrains.skia.Canvas, width: Int, height: Int, random: Random) {
        val angle = random.nextDouble(0.0, Math.PI * 2)
        val centre = Point(width / 2f, height / 2f)
        val reach = (max(width, height) / 2f)
        val dx = (cos(angle) * reach).toFloat()
        val dy = (sin(angle) * reach).toFloat()
        Paint().use { paint ->
            paint.shader = Shader.makeLinearGradient(
                centre.x - dx, centre.y - dy, centre.x + dx, centre.y + dy,
                Gradient(Gradient.Colors(arrayOf(Color4f(randomColour(random)), Color4f(randomColour(random))), null, FilterTileMode.CLAMP, null), Gradient.Interpolation()),
            )
            canvas.drawRect(Rect.makeWH(width.toFloat(), height.toFloat()), paint)
        }
    }

    private fun drawShape(canvas: org.jetbrains.skia.Canvas, width: Int, height: Int, short: Float, random: Random) {
        val alpha = (random.nextDouble(0.3, 0.9) * 255).toInt()
        val shapeWidth = short * random.nextDouble(0.02, 0.40).toFloat()
        val shapeHeight = short * random.nextDouble(0.02, 0.40).toFloat()
        val ellipse = random.nextBoolean()
        val x = random.nextFloat() * width
        val y = random.nextFloat() * height
        val turn = random.nextFloat() * 360f
        Paint().use { paint ->
            paint.color = randomColour(random, alpha)
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(turn)
            val bounds = Rect.makeXYWH(-shapeWidth / 2, -shapeHeight / 2, shapeWidth, shapeHeight)
            if (ellipse) canvas.drawOval(bounds, paint) else canvas.drawRect(bounds, paint)
            canvas.restore()
        }
    }

    /** Grey cells of random brightness around the middle, stretched over the picture with smooth edges. */
    private fun addNoise(canvas: org.jetbrains.skia.Canvas, width: Int, height: Int, short: Int, cell: Int, levels: Int, random: Random) {
        val cellsX = max(2, width / cell)
        val cellsY = max(2, height / cell)
        noiseImage(cellsX, cellsY, levels, random).use { image ->
            Paint().use { paint ->
                paint.blendMode = BlendMode.OVERLAY
                canvas.drawImageRect(image, Rect.makeWH(cellsX.toFloat(), cellsY.toFloat()), Rect.makeWH(width.toFloat(), height.toFloat()), sampling, paint, true)
            }
        }
    }

    /** One-pixel noise from a tile that repeats over the picture. */
    private fun addPixelNoise(canvas: org.jetbrains.skia.Canvas, width: Int, height: Int, random: Random) {
        val tile = 512
        noiseImage(tile, tile, PIXEL_LEVELS, random).use { image ->
            Paint().use { paint ->
                paint.blendMode = BlendMode.OVERLAY
                paint.shader = image.makeShader(FilterTileMode.REPEAT, FilterTileMode.REPEAT, FilterMipmap(FilterMode.NEAREST, MipmapMode.NONE))
                canvas.drawRect(Rect.makeWH(width.toFloat(), height.toFloat()), paint)
            }
        }
    }

    private fun noiseImage(width: Int, height: Int, levels: Int, random: Random): Image {
        val rgba = ByteArray(width * height * 4)
        for (i in 0 until width * height) {
            val grey = (128 + random.nextInt(-levels, levels + 1)).coerceIn(0, 255).toByte()
            rgba[i * 4] = grey; rgba[i * 4 + 1] = grey; rgba[i * 4 + 2] = grey; rgba[i * 4 + 3] = 0xFF.toByte()
        }
        return Image.makeRaster(ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL), rgba, width * 4)
    }
}
