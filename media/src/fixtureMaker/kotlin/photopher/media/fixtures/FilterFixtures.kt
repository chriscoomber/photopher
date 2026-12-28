package photopher.media.fixtures

import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Surface
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime

/**
 * Writes the images the photo filter is tested on, named, sized and marked as real cameras, phones, computers and
 * programs do, in three folders: `camera` (always photos), `clear` (icons, interface graphics and marked screenshots)
 * and `doubt` (no camera details and no clear sign, or a sign a real photo can carry too). The pictures are shapes.
 */
internal object FilterFixtures {
    private val taken = LocalDateTime.of(2024, 1, 2, 10, 15, 30)
    private val camera = RecordedDetails(taken, "Photopher", "Fixture One")

    fun write(root: Path) {
        fun put(path: String, bytes: ByteArray) {
            val file = root.resolve(path)
            Files.createDirectories(file.parent)
            Files.write(file, bytes)
            println("wrote filter/$path (${bytes.size} bytes)")
        }

        // Tiny and see-through, so only the recorded camera makes them photos.
        put("camera/small.jpg", jpeg(48, 48, camera))
        put("camera/small.png", PngParts.withExif(shapes(48, 48, EncodedImageFormat.PNG, seeThrough = true), ExifBlock.tiff(camera)))
        put("camera/small.webp", WebpParts.withExif(shapes(48, 48, EncodedImageFormat.WEBP), 48, 48, ExifBlock.tiff(camera)))
        // Some older cameras' and programs' files keep the exposure but no make or model.
        put("camera/aperture-only.jpg", jpeg(48, 48, RecordedDetails(apertureTenths = 28)))

        put("clear/favicon.png", shapes(32, 32, EncodedImageFormat.PNG))
        put("clear/toolbar-icon.png", shapes(48, 48, EncodedImageFormat.PNG, seeThrough = true))
        put("clear/button.webp", shapes(88, 31, EncodedImageFormat.WEBP))
        put("clear/divider.jpg", jpeg(900, 4))
        put("clear/icon-128.png", shapes(128, 128, EncodedImageFormat.PNG, seeThrough = true))
        put("clear/icon-few-colours.png", PngParts.withPalette(192, 192))
        put("clear/STK-20240102-WA0003.webp", shapes(512, 512, EncodedImageFormat.WEBP, seeThrough = true))
        // An iPhone dates its screenshots and marks them in the comment; the name is any photo's.
        put("clear/IMG_0042.PNG", PngParts.withExif(shapes(1170, 2532, EncodedImageFormat.PNG), ExifBlock.tiff(RecordedDetails(taken, comment = "Screenshot"))))
        put("clear/plan of the garden.png", PngParts.withXmp(shapes(1440, 900, EncodedImageFormat.PNG), MAC_SCREENSHOT))
        put("clear/Screenshot (12).png", shapes(1920, 1080, EncodedImageFormat.PNG))
        put("clear/Screenshot_20240102-101530.jpg", jpeg(1080, 2340))

        put("doubt/IMG-20240102-WA0001.jpg", jpeg(1600, 1200))
        put("doubt/signal-2024-01-02-101530.jpeg", jpeg(1536, 2048))
        put("doubt/scan0001.jpg", jpeg(1240, 1754))
        put("doubt/scan0002.png", PngParts.withPalette(1240, 1754))
        put("doubt/holiday-edited.png", shapes(1600, 1200, EncodedImageFormat.PNG, seeThrough = true))
        put("doubt/holiday-cropped.jpg", jpeg(700, 700))
        put("doubt/IMG_0043.PNG", shapes(1170, 2532, EncodedImageFormat.PNG))
        put("doubt/Bildschirmfoto 2024-01-02 101530.png", shapes(1920, 1080, EncodedImageFormat.PNG))
        put("doubt/logo.png", shapes(800, 600, EncodedImageFormat.PNG, seeThrough = true))
        put("doubt/banner.jpg", jpeg(728, 90))
        put("doubt/round-portrait.png", shapes(200, 200, EncodedImageFormat.PNG, seeThrough = true))
        put("doubt/cut-out.png", shapes(500, 500, EncodedImageFormat.PNG, seeThrough = true))
        put("doubt/icon-512.png", shapes(512, 512, EncodedImageFormat.PNG, seeThrough = true))
        // Solid photos saved by a program that always writes the transparency channel.
        put("doubt/holiday-square.png", shapes(400, 400, EncodedImageFormat.PNG, solidWithAlpha = true))
        put("doubt/holiday-small.png", shapes(250, 180, EncodedImageFormat.PNG, solidWithAlpha = true))
        put("doubt/holiday-thumbnail.png", shapes(200, 200, EncodedImageFormat.PNG, solidWithAlpha = true))
    }

    private fun jpeg(width: Int, height: Int, details: RecordedDetails = RecordedDetails()): ByteArray {
        val plain = shapes(width, height, EncodedImageFormat.JPEG)
        return ExifBlock.jpegSegment(details)?.let { ExifBlock.insertIntoJpeg(plain, it) } ?: plain
    }

    /**
     * A disc on a plain ground, or on nothing when [seeThrough]. [solidWithAlpha] keeps the plain ground but writes the
     * file with a transparency channel, every pixel of it solid.
     */
    private fun shapes(width: Int, height: Int, format: EncodedImageFormat, seeThrough: Boolean = false, solidWithAlpha: Boolean = false): ByteArray {
        val alpha = if (seeThrough || solidWithAlpha) ColorAlphaType.PREMUL else ColorAlphaType.OPAQUE
        return Surface.makeRaster(ImageInfo(width, height, ColorType.N32, alpha)).use { surface ->
            surface.canvas.clear(if (seeThrough) Color.TRANSPARENT else Color.makeRGB(100, 160, 230))
            disc(surface.canvas, width / 2f, height / 2f, minOf(width, height) / 3f)
            surface.makeImageSnapshot().use { checkNotNull(it.encodeToData(format, 90)) { "Skia could not encode $format" }.bytes }
        }
    }

    private fun disc(canvas: Canvas, x: Float, y: Float, radius: Float) = Paint().use { paint ->
        paint.color = Color.makeRGB(250, 220, 40)
        canvas.drawCircle(x, y, radius, paint)
    }

    /** The block a Mac writes in its screenshots, cut down to the comment. */
    private val MAC_SCREENSHOT = """
        <x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="XMP Core 6.0.0">
         <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
          <rdf:Description rdf:about="" xmlns:exif="http://ns.adobe.com/exif/1.0/">
           <exif:UserComment>Screenshot</exif:UserComment>
          </rdf:Description>
         </rdf:RDF>
        </x:xmpmeta>
    """.trimIndent()
}
