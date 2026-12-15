package photopher.media.metadata

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import photopher.core.photo.Camera
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PixelSize
import photopher.core.ports.MetadataResult
import photopher.media.Fixtures
import photopher.media.cpu
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributeView
import java.nio.file.attribute.FileTime
import java.time.Instant
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class MetadataFixturesTest {
    @TempDir
    lateinit var dir: Path

    private val reader = ExifMetadataReader(cpu)
    private val recorded = LocalDateTime.of(2021, 6, 15, 14, 30, 0)

    private fun read(bytes: ByteArray) = runBlocking { reader.read(bytes) }

    private fun details(path: String): PhotoDetails = assertIs<MetadataResult.Read>(read(Fixtures.bytes(path))).details

    @Test
    fun `reads date taken, make, model and orientation from a JPEG`() {
        val result = assertIs<MetadataResult.Read>(read(Fixtures.bytes("formats/pattern-lower.jpg")))
        assertEquals(ImageFormat.JPEG, result.format)
        assertEquals(recorded, result.details.takenAt)
        assertEquals(Camera("Photopher", "Fixture One"), result.details.camera)
        assertEquals(Orientation.NORMAL, result.details.orientation)
    }

    @Test
    fun `reads date taken, make and model from a HEIC`() {
        val result = assertIs<MetadataResult.Read>(read(Fixtures.bytes("formats/pattern-lower.heic")))
        assertEquals(ImageFormat.HEIC, result.format)
        assertEquals(recorded, result.details.takenAt)
        assertEquals(Camera("Photopher", "Fixture One"), result.details.camera)
    }

    @ParameterizedTest
    @ValueSource(ints = [1, 2, 3, 4, 5, 6, 7, 8])
    fun `reads each orientation fixture's recorded orientation`(code: Int) {
        val details = details("orientation/orientation-$code.jpg")
        assertEquals(Orientation.fromExifCode(code), details.orientation)
        assertEquals(recorded, details.takenAt)
        assertEquals(Camera("Photopher", "Fixture One"), details.camera)
    }

    @ParameterizedTest
    @CsvSource(
        "formats/pattern-lower.jpg,512,256", "formats/pattern-lower.png,512,256",
        "formats/pattern-lower.webp,512,256", "formats/pattern-lower.heic,512,256",
        "orientation/orientation-6.jpg,256,512",
    )
    fun `reads the pixel size of each format`(path: String, width: Int, height: Int) {
        assertEquals(PixelSize(width, height), details(path).pixelSize)
    }

    private fun copyWithOldFileDates(fixture: String): ByteArray {
        val file = dir.resolve("copy.jpg")
        Files.write(file, Fixtures.bytes(fixture))
        val old = FileTime.from(Instant.parse("2020-01-01T00:00:00Z"))
        Files.getFileAttributeView(file, BasicFileAttributeView::class.java).setTimes(old, old, old)
        return Files.readAllBytes(file)
    }

    @Test
    fun `reads no date for a photo with none recorded, whatever its file dates`() {
        val result = assertIs<MetadataResult.Read>(read(copyWithOldFileDates("details/no-date.jpg")))
        assertNull(result.details.takenAt)
        assertEquals(Camera("Photopher", "Fixture One"), result.details.camera)
    }

    @Test
    fun `keeps the recorded date when the file dates differ`() {
        val result = assertIs<MetadataResult.Read>(read(copyWithOldFileDates("formats/pattern-lower.jpg")))
        assertEquals(recorded, result.details.takenAt)
    }

    @Test
    fun `reads a make without a model`() {
        assertEquals(Camera("Photopher", null), details("details/make-without-model.jpg").camera)
    }

    @Test
    fun `reports Damaged for an empty file and for random bytes`() {
        assertEquals(MetadataResult.Damaged, read(Fixtures.bytes("problems/empty.jpg")))
        assertEquals(MetadataResult.Damaged, read(Fixtures.bytes("problems/random-bytes.jpg")))
    }

    @Test
    fun `reads the details of a truncated JPEG whose header is whole`() {
        val result = assertIs<MetadataResult.Read>(read(Fixtures.bytes("problems/truncated.jpg")))
        assertEquals(recorded, result.details.takenAt)
        assertEquals(Camera("Photopher", "Fixture One"), result.details.camera)
    }
}
