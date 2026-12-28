package photopher.media.fixtures

import org.jetbrains.skia.EncodedImageFormat
import photopher.core.photo.Orientation
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * Development-only tool, run by hand with `.\gradlew :media:makeFixtures`: draws known pictures and
 * writes the committed test fixtures and the two sample photos. The output is deterministic. Never
 * shipped and never on a test classpath. See the SOURCES.md files beside the images.
 *
 * Arguments: the fixtures folder, then the samples folder.
 */
fun main(args: Array<String>) {
    require(args.size == 2) { "Usage: MakeFixtures <fixtures folder> <samples folder>" }
    val maker = FixtureMaker(HeicWriter.load())
    maker.makeFixtures(Path.of(args[0]))
    FilterFixtures.write(Path.of(args[0]).resolve("filter"))
    maker.makeSamples(Path.of(args[1]))
}

/** Writes each fixture file as the design's file tables say. */
internal class FixtureMaker(private val heic: HeicWriter) {
    private val oneDetails = RecordedDetails(LocalDateTime.of(2021, 6, 15, 14, 30, 0), "Photopher", "Fixture One", orientation = null)
    private val twoDetails = RecordedDetails(LocalDateTime.of(2022, 3, 1, 9, 0, 0), "Photopher", "Fixture Two", orientation = null)

    fun makeFixtures(root: Path) {
        val pattern = Pictures.quadrantPattern()
        val scene = Pictures.scene()
        val upright = Pictures.pixelsOf(pattern)

        // formats/: every format, lower and upper case extensions
        val jpeg = jpegBytes(upright, oneDetails.copy(orientation = 1))
        for (name in listOf("pattern-lower.jpg", "pattern-upper.JPG")) write(root, "formats/$name", jpeg)
        val png = Pictures.encode(upright, EncodedImageFormat.PNG, 100)
        for (name in listOf("pattern-lower.png", "pattern-upper.PNG")) write(root, "formats/$name", png)
        val webp = Pictures.encode(upright, EncodedImageFormat.WEBP, 90)
        for (name in listOf("pattern-lower.webp", "pattern-upper.WEBP")) write(root, "formats/$name", webp)
        val patternHeic = heicBytes(upright, 1, oneDetails.copy(orientation = 1), thumbnailBox = null)
        for (name in listOf("pattern-lower.heic", "pattern-upper.HEIC")) write(root, "formats/$name", patternHeic)
        write(root, "formats/png-named-as.jpg", png)

        // orientation/: the quadrant pattern stored for each EXIF orientation
        for (orientation in Orientation.entries) {
            val stored = Pictures.storedFor(pattern, orientation)
            write(root, "orientation/orientation-${orientation.exifCode}.jpg", jpegBytes(stored, oneDetails.copy(orientation = orientation.exifCode)))
        }
        val rotatedPattern = Pictures.storedFor(pattern, Orientation.ROTATE_90_CW)
        write(root, "orientation/heic-container-rotation.heic", heicBytes(rotatedPattern, 6, oneDetails.copy(orientation = 6), thumbnailBox = null))

        // heic/: embedded thumbnails
        write(root, "heic/with-thumbnail.heic", heicBytes(Pictures.pixelsOf(scene), 1, twoDetails.copy(orientation = 1), thumbnailBox = 320))
        val rotatedScene = Pictures.storedFor(scene, Orientation.ROTATE_90_CW)
        write(root, "heic/rotated-with-thumbnail.heic", heicBytes(rotatedScene, 6, twoDetails.copy(orientation = 6), thumbnailBox = 320))

        // problems/: damaged files
        write(root, "problems/truncated.jpg", jpeg.copyOf(jpeg.size * 60 / 100))
        write(root, "problems/empty.jpg", ByteArray(0))
        val random = Random(20261215).nextBytes(4096).also { it[0] = 0x00 }
        write(root, "problems/random-bytes.jpg", random)
        write(root, "problems/broken.heic", patternHeic.copyOf(patternHeic.size * 50 / 100))

        // details/: missing details
        write(root, "details/no-date.jpg", jpegBytes(upright, oneDetails.copy(takenAt = null, orientation = 1)))
        write(root, "details/make-without-model.jpg", jpegBytes(upright, oneDetails.copy(model = null, orientation = 1)))
    }

    /** The two photos the skeleton window shows: the scene stored for orientation 6, rotated by Exif (JPEG) and by the container (HEIC). */
    fun makeSamples(root: Path) {
        val stored = Pictures.storedFor(Pictures.scene(), Orientation.ROTATE_90_CW)
        write(root, "sample-jpeg.jpg", jpegBytes(stored, RecordedDetails(LocalDateTime.of(2024, 5, 18, 10, 30, 0), "Photopher", "Sample JPEG", 6)))
        write(root, "sample-heic.heic", heicBytes(stored, 6, RecordedDetails(LocalDateTime.of(2023, 8, 2, 16, 45, 0), "Photopher", "Sample HEIC", 6), thumbnailBox = null))
    }

    private fun jpegBytes(pixels: Pixels, details: RecordedDetails): ByteArray {
        val jpeg = Pictures.encode(pixels, EncodedImageFormat.JPEG, 90)
        val segment = ExifBlock.jpegSegment(details) ?: return jpeg
        return ExifBlock.insertIntoJpeg(jpeg, segment)
    }

    private fun heicBytes(pixels: Pixels, containerOrientation: Int, details: RecordedDetails, thumbnailBox: Int?): ByteArray {
        val temp = Files.createTempFile("photopher-fixture", ".heic")
        try {
            heic.write(pixels, HeicWriter.Options(containerOrientation, ExifBlock.tiff(details), thumbnailBox), temp)
            return Files.readAllBytes(temp)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    private fun write(root: Path, relative: String, bytes: ByteArray) {
        val file = root.resolve(relative)
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
        println("wrote ${root.fileName}/$relative (${bytes.size} bytes)")
    }
}
