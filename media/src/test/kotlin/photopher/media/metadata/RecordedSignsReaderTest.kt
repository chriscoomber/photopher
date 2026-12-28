package photopher.media.metadata

import com.adobe.internal.xmp.XMPMetaFactory
import com.drew.lang.Rational
import com.drew.metadata.Directory
import com.drew.metadata.Metadata
import com.drew.metadata.exif.ExifIFD0Directory
import com.drew.metadata.exif.ExifSubIFDDirectory
import com.drew.metadata.exif.GpsDirectory
import com.drew.metadata.xmp.XmpDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Color
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.photo.RecordedSigns
import photopher.core.ports.MetadataResult
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RecordedSignsReaderTest {
    private val noBytes = ByteArray(0)

    private fun signsOf(vararg directories: Directory): RecordedSigns =
        RecordedSignsReader.read(Metadata().apply { directories.forEach(::addDirectory) }, noBytes)

    private fun signsIn(bytes: ByteArray): RecordedSigns =
        assertIs<MetadataResult.Read>(runBlocking { ExifMetadataReader(Dispatchers.Default).read(bytes) }).signs

    private fun picture(format: EncodedImageFormat, alpha: ColorAlphaType): ByteArray =
        Surface.makeRaster(ImageInfo(100, 80, ColorType.N32, alpha)).use { surface ->
            surface.canvas.clear(if (alpha == ColorAlphaType.OPAQUE) Color.WHITE else Color.TRANSPARENT)
            surface.makeImageSnapshot().use { checkNotNull(it.encodeToData(format, 80)).bytes }
        }

    /** The start of a 100 x 80 simple lossless WebP, as the format's specification lays it out; Skia can't be asked for one. */
    private fun losslessWebpHeader(alphaUsed: Boolean): ByteArray {
        val size = (100 - 1) or ((80 - 1) shl 14) or (if (alphaUsed) 1 shl 28 else 0)
        val picture = ByteBuffer.allocate(10).order(ByteOrder.LITTLE_ENDIAN).put(0x2F).putInt(size).array()
        return ByteBuffer.allocate(20 + picture.size).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(12 + picture.size).put("WEBPVP8L".toByteArray()).putInt(picture.size).put(picture).array()
    }

    /** [png] with white named as see-through: a `tRNS` chunk (three 16-bit values) right after the 33 bytes of signature and header. */
    private fun withTransparentColour(png: ByteArray): ByteArray {
        val named = "tRNS".toByteArray() + byteArrayOf(0, -1, 0, -1, 0, -1)
        val checksum = CRC32().apply { update(named) }.value.toInt()
        val chunk = ByteBuffer.allocate(8 + named.size).putInt(6).put(named).putInt(checksum).array()
        return png.copyOf(33) + chunk + png.copyOfRange(33, png.size)
    }

    private fun comment(text: String) =
        ExifSubIFDDirectory().apply { setByteArray(ExifSubIFDDirectory.TAG_USER_COMMENT, "ASCII\u0000\u0000\u0000$text".toByteArray()) }

    private fun xmp(namespace: String, name: String, value: String) =
        XmpDirectory().apply { setXMPMeta(XMPMetaFactory.create().apply { setProperty(namespace, name, value) }) }

    // ---- Details only a camera records ----

    @ParameterizedTest
    @ValueSource(
        ints = [
            ExifSubIFDDirectory.TAG_EXPOSURE_TIME, ExifSubIFDDirectory.TAG_FNUMBER,
            ExifSubIFDDirectory.TAG_FOCAL_LENGTH, ExifSubIFDDirectory.TAG_ISO_EQUIVALENT,
        ],
    )
    fun `an exposure, aperture, focal length or ISO is a camera's detail`(tag: Int) {
        assertTrue(signsOf(ExifSubIFDDirectory().apply { setRational(tag, Rational(1, 60)) }).hasCaptureDetails)
    }

    @Test
    fun `a lens name is a camera's detail, unless it is blank`() {
        assertTrue(signsOf(ExifSubIFDDirectory().apply { setString(ExifSubIFDDirectory.TAG_LENS_MODEL, "EF 50mm") }).hasCaptureDetails)
        assertFalse(signsOf(ExifSubIFDDirectory().apply { setString(ExifSubIFDDirectory.TAG_LENS_MODEL, "  ") }).hasCaptureDetails)
    }

    @Test
    fun `a recorded position is a camera's detail`() {
        val gps = GpsDirectory().apply {
            setString(GpsDirectory.TAG_LATITUDE_REF, "N")
            setRationalArray(GpsDirectory.TAG_LATITUDE, arrayOf(Rational(51, 1), Rational(30, 1), Rational(0, 1)))
            setString(GpsDirectory.TAG_LONGITUDE_REF, "W")
            setRationalArray(GpsDirectory.TAG_LONGITUDE, arrayOf(Rational(0, 1), Rational(7, 1), Rational(0, 1)))
        }
        assertTrue(signsOf(gps).hasCaptureDetails)
        assertFalse(signsOf(GpsDirectory()).hasCaptureDetails)
    }

    @Test
    fun `a camera or exposure an editing program kept in its own block is a camera's detail`() {
        assertTrue(signsOf(xmp("http://ns.adobe.com/tiff/1.0/", "Make", "Canon")).hasCaptureDetails)
        assertTrue(signsOf(xmp("http://ns.adobe.com/exif/1.0/", "ExposureTime", "1/60")).hasCaptureDetails)
        assertFalse(signsOf(xmp("http://ns.adobe.com/tiff/1.0/", "Make", " ")).hasCaptureDetails)
    }

    @Test
    fun `a date, a turn or the program's name is not a camera's detail`() {
        val signs = signsOf(
            ExifIFD0Directory().apply {
                setInt(ExifIFD0Directory.TAG_ORIENTATION, 1)
                setString(ExifIFD0Directory.TAG_SOFTWARE, "17.1")
            },
            ExifSubIFDDirectory().apply { setString(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL, "2024:01:02 10:00:00") },
        )
        assertEquals(RecordedSigns.NONE, signs)
    }

    // ---- Marked as a screenshot ----

    @Test
    fun `the comment Screenshot marks a screenshot, in either block that can hold it`() {
        assertTrue(signsOf(comment("Screenshot")).markedAsScreenshot)
        assertTrue(signsOf(xmp("http://ns.adobe.com/exif/1.0/", "UserComment", "Screenshot")).markedAsScreenshot)
    }

    @Test
    fun `the comment of a Mac's screenshot, kept per language, marks a screenshot`() {
        val meta = XMPMetaFactory.create().apply { setLocalizedText("http://ns.adobe.com/exif/1.0/", "UserComment", null, "x-default", "Screenshot") }
        assertTrue(signsOf(XmpDirectory().apply { setXMPMeta(meta) }).markedAsScreenshot)
    }

    @Test
    fun `any other comment does not mark a screenshot`() {
        assertFalse(signsOf(comment("Screenshot of the beach we saw")).markedAsScreenshot)
        assertFalse(signsOf(comment("")).markedAsScreenshot)
    }

    // ---- What the header says of the picture ----

    @Test
    fun `reads from a PNG's header whether it can be see-through`() {
        assertTrue(signsIn(picture(EncodedImageFormat.PNG, ColorAlphaType.PREMUL)).hasTransparency)
        assertEquals(RecordedSigns.NONE, signsIn(picture(EncodedImageFormat.PNG, ColorAlphaType.OPAQUE)))
    }

    @Test
    fun `a solid PNG saved with a transparency channel reads as one that may be see-through`() {
        val solid = Surface.makeRaster(ImageInfo(100, 80, ColorType.N32, ColorAlphaType.PREMUL)).use { surface ->
            surface.canvas.clear(Color.WHITE)
            surface.makeImageSnapshot().use { checkNotNull(it.encodeToData(EncodedImageFormat.PNG)).bytes }
        }
        assertTrue(signsIn(solid).hasTransparency)
    }

    @Test
    fun `a PNG that names one of its colours see-through, with no transparency channel, may be see-through`() {
        val opaque = picture(EncodedImageFormat.PNG, ColorAlphaType.OPAQUE)
        assertEquals(RecordedSigns(hasTransparency = true), signsIn(withTransparentColour(opaque)))
    }

    @Test
    fun `reads from a WebP's header whether it can be see-through`() {
        assertTrue(signsIn(picture(EncodedImageFormat.WEBP, ColorAlphaType.PREMUL)).hasTransparency)
        assertEquals(RecordedSigns.NONE, signsIn(picture(EncodedImageFormat.WEBP, ColorAlphaType.OPAQUE)))
    }

    @Test
    fun `reads the see-through mark of a simple lossless WebP, which has no extended header`() {
        assertFalse(signsIn(losslessWebpHeader(alphaUsed = false)).hasTransparency)
        assertTrue(signsIn(losslessWebpHeader(alphaUsed = true)).hasTransparency)
    }

    @Test
    fun `a JPEG has none of the header signs`() {
        assertEquals(RecordedSigns.NONE, signsIn(picture(EncodedImageFormat.JPEG, ColorAlphaType.OPAQUE)))
    }
}
