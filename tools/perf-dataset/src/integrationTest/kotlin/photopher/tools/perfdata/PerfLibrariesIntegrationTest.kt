package photopher.tools.perfdata

import com.drew.imaging.ImageMetadataReader
import com.drew.metadata.exif.GpsDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.Camera
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.ports.DecodeResult
import photopher.core.ports.MetadataResult
import photopher.core.ports.TargetSize
import photopher.media.decode.PictureDecoder
import photopher.media.heif.HeifLoadResult
import photopher.media.heif.LibheifLoader
import photopher.media.metadata.ExifMetadataReader
import photopher.platform.files.RawAttributeReader
import photopher.platform.files.RawAttributesResult
import photopher.tools.perfdata.heic.HeicExifPatcher
import photopher.tools.perfdata.heic.LocateResult
import photopher.tools.perfdata.make.HeicCopier
import photopher.tools.perfdata.make.HeicTemplate
import photopher.tools.perfdata.plan.FileKind
import photopher.tools.perfdata.plan.LibraryPlan
import photopher.tools.perfdata.plan.PictureKind
import photopher.tools.perfdata.plan.PlannedDetails
import photopher.tools.perfdata.plan.PlannedFile
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PerfLibrariesIntegrationTest {
    @TempDir
    lateinit var temp: Path

    private val reader = ExifMetadataReader(Dispatchers.Default)
    private val support by lazy { LibraryTestSupport(temp) }

    private fun read(bytes: ByteArray) = assertIs<MetadataResult.Read>(runBlocking { reader.read(bytes) })

    private val library by lazy { support.ready(count = 300).library }

    private fun jpegEntries() = library.manifest.filter { it.format == ImageFormat.JPEG && it.kind == FileKind.PHOTO }

    @Test
    fun `generated JPEGs read back their date, make, model and orientation through the metadata reader`() {
        val jpegs = jpegEntries()
        assertTrue(jpegs.size > 100)
        for (entry in jpegs) {
            val result = read(Files.readAllBytes(library.libraryDir.resolve(entry.relativePath)))
            assertEquals(ImageFormat.JPEG, result.format)
            assertEquals(entry.takenAt, result.details.takenAt, entry.relativePath)
            assertEquals(entry.camera, result.details.camera, entry.relativePath)
            assertEquals(entry.orientation, result.details.orientation, entry.relativePath)
        }
    }

    @Test
    fun `generated JPEGs carry their position`() {
        val withPosition = jpegEntries().filter { it.gps != null }
        assertTrue(withPosition.isNotEmpty())
        for (entry in jpegEntries()) {
            val bytes = Files.readAllBytes(library.libraryDir.resolve(entry.relativePath))
            val location = ImageMetadataReader.readMetadata(ByteArrayInputStream(bytes)).getFirstDirectoryOfType(GpsDirectory::class.java)?.geoLocation
            if (entry.gps == null) assertNull(location, entry.relativePath)
            else {
                assertNotNull(location, entry.relativePath)
                assertTrue(abs(location.latitude - entry.gps!!.latitude) < 0.0001 && abs(location.longitude - entry.gps!!.longitude) < 0.0001, entry.relativePath)
            }
        }
    }

    @Test
    fun `the committed template has its three Exif fields with room for every camera`() {
        val fields = assertIs<LocateResult.Found>(HeicExifPatcher.locate(HeicTemplate.bytes())).fields
        assertEquals(listOf(20, 32, 32), listOf(fields.dateTimeOriginal.length, fields.make.length, fields.model.length))
        for (camera in LibraryPlan.CAMERAS) {
            assertTrue(camera.make!!.length <= fields.make.length - 2 && camera.model!!.length <= fields.model.length - 2, "$camera")
        }
    }

    private fun heicFile(takenAt: LocalDateTime?, camera: Camera, spacePadded: Boolean = false) = PlannedFile(
        0, "iPhone/DCIM/100APPLE/IMG_000000.HEIC", emptyList(), FileKind.PHOTO, PictureKind.HEIC_PHOTO,
        PlannedDetails(takenAt, camera, Orientation.NORMAL, null), 0, 1, spacePadded,
    )

    @Test
    fun `a patched HEIC copy reads back its date, make and model`() {
        val bytes = HeicCopier(HeicTemplate.bytes()).make(heicFile(LocalDateTime.of(2011, 8, 9, 10, 11, 12), Camera("samsung", "SM-G991B")))
        val result = read(bytes)
        assertEquals(ImageFormat.HEIC, result.format)
        assertEquals(LocalDateTime.of(2011, 8, 9, 10, 11, 12), result.details.takenAt)
        assertEquals(Camera("samsung", "SM-G991B"), result.details.camera)
        val spaced = read(HeicCopier(HeicTemplate.bytes()).make(heicFile(LocalDateTime.of(2011, 8, 9, 10, 11, 12), Camera("samsung", "SM-G991B"), spacePadded = true)))
        assertEquals(result.details, spaced.details)
    }

    @Test
    fun `an undated HEIC copy reads back no date`() {
        assertNull(read(HeicCopier(HeicTemplate.bytes()).make(heicFile(null, Camera("Apple", "iPhone 8")))).details.takenAt)
    }

    @Test
    fun `a patched HEIC copy decodes with the shipped decoder`() {
        val heif = assertIs<HeifLoadResult.Loaded>(LibheifLoader().load(Path.of(requireNotNull(System.getProperty("photopher.nativeDir"))))).decoder
        val bytes = HeicCopier(HeicTemplate.bytes()).make(heicFile(LocalDateTime.of(2011, 8, 9, 10, 11, 12), Camera("Apple", "iPhone 12")))
        val decoded = assertIs<DecodeResult.Decoded>(runBlocking { PictureDecoder(heif, Dispatchers.Default).decode(bytes, Orientation.NORMAL, TargetSize.Cover(240)) })
        assertEquals(240, minOf(decoded.picture.width, decoded.picture.height))
    }

    @Test
    fun `the generator refuses a target inside the repository`() {
        val output = mutableListOf<String>()
        val exit = runGenerator(
            arrayOf("--target", support.repo.resolve("perf").toString()), support.repo,
            RawAttributeReader { RawAttributesResult.Absent }, { null }, { output += it }, support.photoSize,
        )
        assertEquals(2, exit)
        assertTrue(!Files.exists(support.repo.resolve("perf")))
    }
}
