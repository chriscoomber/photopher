package photopher.tools.perfdata.make

import org.apache.commons.imaging.formats.jpeg.exif.ExifRewriter
import org.apache.commons.imaging.formats.tiff.constants.ExifTagConstants
import org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import photopher.core.photo.PixelSize
import photopher.tools.perfdata.heic.ExifFields
import photopher.tools.perfdata.heic.ExifValues
import photopher.tools.perfdata.heic.HeicExifPatcher
import photopher.tools.perfdata.heic.LocateResult
import photopher.tools.perfdata.heic.Padding
import photopher.tools.perfdata.plan.PictureKind
import photopher.tools.perfdata.plan.PlannedFile
import photopher.tools.texture.PhotoTexture
import java.io.ByteArrayOutputStream
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/** Makes the bytes of one planned file. Each picture kind has one maker; the same plan entry always gives the same bytes. */
internal class PictureMakers(private val photoSize: PixelSize, private val template: () -> ByteArray = HeicTemplate::bytes) {
    private val jpeg = JpegPhotoMaker(photoSize)
    private val png = PngMaker()
    private val damaged = DamagedMaker(photoSize)
    private val heic by lazy { HeicCopier(template()) }

    /** The file's bytes. */
    fun make(file: PlannedFile): ByteArray = when (file.picture) {
        PictureKind.JPEG_PHOTO -> jpeg.make(file)
        PictureKind.HEIC_PHOTO -> heic.make(file)
        PictureKind.ICON_PNG, PictureKind.SCREENSHOT_PNG, PictureKind.GRAPHIC_PNG -> png.make(file)
        PictureKind.DAMAGED_JPEG -> damaged.make(file)
    }
}

/** A JPEG photo: the seeded texture encoded at quality 90, with the plan's details written losslessly as Exif. */
internal class JpegPhotoMaker(private val photoSize: PixelSize) {
    private val dateFormat = DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss")

    /** The encoded picture with its Exif block. */
    fun make(file: PlannedFile): ByteArray = withExif(encode(file.pictureSeed), file)

    /** The picture alone, for the damaged files. */
    fun encode(pictureSeed: Long): ByteArray =
        PhotoTexture.draw(photoSize.width, photoSize.height, pictureSeed).use { image ->
            image.encodeToData(EncodedImageFormat.JPEG, 90)!!.bytes
        }

    private fun withExif(jpeg: ByteArray, file: PlannedFile): ByteArray {
        val details = file.details
        val set = TiffOutputSet()
        val root = set.orCreateRootDirectory
        details.camera.make?.let { root.add(TiffTagConstants.TIFF_TAG_MAKE, it) }
        details.camera.model?.let { root.add(TiffTagConstants.TIFF_TAG_MODEL, it) }
        root.add(TiffTagConstants.TIFF_TAG_ORIENTATION, details.orientation.exifCode.toShort())
        details.takenAt?.let { set.orCreateExifDirectory.add(ExifTagConstants.EXIF_TAG_DATE_TIME_ORIGINAL, it.format(dateFormat)) }
        details.gps?.let { set.setGpsInDegrees(it.longitude, it.latitude) }
        val out = ByteArrayOutputStream(jpeg.size + 4096)
        ExifRewriter().updateExifMetadataLossless(jpeg, out, set)
        return out.toByteArray()
    }
}

/** A JPEG cut off at 60% of its length, so it cannot be decoded. */
internal class DamagedMaker(photoSize: PixelSize) {
    private val jpeg = JpegPhotoMaker(photoSize)

    /** The truncated bytes. */
    fun make(file: PlannedFile): ByteArray = jpeg.encode(file.pictureSeed).let { it.copyOf(it.size * 60 / 100) }
}

/** Icons, screenshots and graphics: flat colours and simple shapes, so they are small and look nothing like photos. */
internal class PngMaker {
    /** The PNG bytes, no Exif. */
    fun make(file: PlannedFile): ByteArray {
        val random = Random(file.pictureSeed)
        val (width, height) = when (file.picture) {
            PictureKind.ICON_PNG -> 256 to 256
            PictureKind.SCREENSHOT_PNG -> 1920 to 1080
            else -> 800 to 600
        }
        Surface.makeRasterN32Premul(width, height).use { surface ->
            val canvas = surface.canvas
            when (file.picture) {
                PictureKind.ICON_PNG -> drawIcon(canvas, random)
                PictureKind.SCREENSHOT_PNG -> drawScreenshot(canvas, random, width, height)
                else -> drawGraphic(canvas, random, width, height)
            }
            return surface.makeImageSnapshot().use { image: Image -> image.encodeToData(EncodedImageFormat.PNG)!!.bytes }
        }
    }

    private fun colour(random: Random, low: Int = 40, high: Int = 230): Int =
        (0xFF shl 24) or (random.nextInt(low, high) shl 16) or (random.nextInt(low, high) shl 8) or random.nextInt(low, high)

    private fun fill(canvas: Canvas, rect: Rect, argb: Int) = Paint().use { paint -> paint.color = argb; canvas.drawRect(rect, paint) }

    private fun drawIcon(canvas: Canvas, random: Random) {
        canvas.clear(0xFFFFFFFF.toInt())
        Paint().use { paint ->
            paint.color = colour(random)
            canvas.drawRRect(RRect.makeXYWH(16f, 16f, 224f, 224f, 48f), paint)
            paint.color = 0xFFFFFFFF.toInt()
            canvas.drawCircle(128f, 128f, 60f + random.nextInt(0, 30), paint)
            paint.color = colour(random)
            canvas.drawRect(Rect.makeXYWH(108f, 108f, 40f, 40f), paint)
        }
    }

    private fun drawScreenshot(canvas: Canvas, random: Random, width: Int, height: Int) {
        canvas.clear(0xFFF4F4F4.toInt())
        fill(canvas, Rect.makeXYWH(0f, 0f, width.toFloat(), 48f), colour(random, 30, 120))
        fill(canvas, Rect.makeXYWH(0f, 48f, 280f, height - 48f), 0xFFE0E0E0.toInt())
        var y = 80f
        while (y < height - 40) {
            val grey = random.nextInt(170, 235)
            fill(canvas, Rect.makeXYWH(320f, y, random.nextInt(400, 1500).toFloat(), 28f), (0xFF shl 24) or (grey shl 16) or (grey shl 8) or grey)
            y += 56f
        }
    }

    private fun drawGraphic(canvas: Canvas, random: Random, width: Int, height: Int) {
        canvas.clear(colour(random, 200, 255))
        Paint().use { paint ->
            repeat(4) {
                paint.color = colour(random)
                val w = random.nextInt(width / 4, width / 2).toFloat()
                val h = random.nextInt(height / 4, height / 2).toFloat()
                val x = random.nextInt(0, width - w.toInt()).toFloat()
                val y = random.nextInt(0, height - h.toInt()).toFloat()
                if (random.nextBoolean()) canvas.drawOval(Rect.makeXYWH(x, y, w, h), paint) else canvas.drawRect(Rect.makeXYWH(x, y, w, h), paint)
            }
        }
    }
}

/** A HEIC photo: the committed template with its date, make and model patched in place. */
internal class HeicCopier(private val template: ByteArray) {
    private val fields: ExifFields = when (val found = HeicExifPatcher.locate(template)) {
        is LocateResult.Found -> found.fields
        is LocateResult.NotFound -> error("The HEIC template cannot be patched: ${found.reason}")
    }

    /** The template's bytes with the plan's details. */
    fun make(file: PlannedFile): ByteArray =
        HeicExifPatcher.patch(
            template, fields,
            ExifValues(file.details.takenAt, file.details.camera.make.orEmpty(), file.details.camera.model.orEmpty(), if (file.spacePadded) Padding.SPACE else Padding.NUL),
        )
}

/** The committed HEIC template, read from this tool's resources. */
internal object HeicTemplate {
    private const val RESOURCE = "/photopher/tools/perfdata/heic-template.heic"

    /** The template's bytes; fails plainly when the resource is missing. */
    fun bytes(): ByteArray =
        (HeicTemplate::class.java.getResourceAsStream(RESOURCE) ?: error("The HEIC template is missing from the tool's resources ($RESOURCE); run :media:makeHeicTemplate."))
            .use { it.readBytes() }
}
