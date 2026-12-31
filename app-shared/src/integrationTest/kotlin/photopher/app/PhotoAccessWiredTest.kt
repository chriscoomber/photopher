package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.PhotoId
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.TargetSize
import photopher.services.photo.CopyResult
import photopher.services.photo.ImageResult
import photopher.services.photo.PhotoAccess
import photopher.services.photo.PictureReader
import photopher.services.photo.Share
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The photo view's picture loading and copying as the app wires them: the real file port behind its guard, the real
 * metadata reader and decoders (libheif included), over photos a real scan put in the catalog.
 */
class PhotoAccessWiredTest {
    @TempDir
    lateinit var temp: Path

    private val scope = CoroutineScope(SupervisorJob())
    private val view = TargetSize.FitWithin(1920, 1080)

    @AfterEach
    fun stop() = scope.cancel()

    private fun fixture(name: String): ByteArray =
        checkNotNull(PhotoAccessWiredTest::class.java.getResourceAsStream("/fixtures/$name")) { "fixture $name is missing" }.use { it.readAllBytes() }

    private fun copyFixture(name: String, into: Path, asName: String = name.substringAfterLast('/')): Path {
        Files.createDirectories(into)
        return into.resolve(asName).also { Files.write(it, fixture(name)) }
    }

    /** A clipboard that keeps what was put on it. */
    private class KeepingClipboard : Clipboard {
        val pictures = mutableListOf<RgbaPicture>()

        override suspend fun putImage(picture: RgbaPicture): ClipboardResult {
            pictures += picture
            return ClipboardResult.Put
        }
    }

    /** Scans [root] with the wired scan, then gives [body] the wired photo access and each photo's id by file name. */
    private fun <T> scanned(root: Path, body: (ScanRig, PhotoAccess, Map<String, PhotoId>) -> T): T =
        ScanRig(temp.resolve("appdata"), listOf(root)).use { rig ->
            rig.firstScan(rig.track(root))
            val library = runBlocking { rig.catalog.loadLibrary() }
            val ids = runBlocking {
                library.photos.associate { summary -> checkNotNull(rig.catalog.image(summary.id)).location.fileName to summary.id }
            }
            body(rig, PhotoAccess(PictureReader(rig.catalog, rig.files, rig.assembly.metadata, rig.assembly.decoder), rig.files, scope), ids)
        }

    private fun RgbaPicture.rgbAt(x: Int, y: Int): Triple<Int, Int, Int> {
        val at = (y * width + x) * 4
        return Triple(rgba[at].toInt() and 0xFF, rgba[at + 1].toInt() and 0xFF, rgba[at + 2].toInt() and 0xFF)
    }

    /** The colours at the centres of the four quadrants, each channel within [tolerance] of [expected]'s. */
    private fun assertSameQuadrants(expected: RgbaPicture, actual: RgbaPicture, what: String, tolerance: Int = 40) {
        assertEquals(expected.width to expected.height, actual.width to actual.height, "$what: size")
        for ((fx, fy) in listOf(1 to 1, 3 to 1, 1 to 3, 3 to 3)) {
            val x = expected.width * fx / 4
            val y = expected.height * fy / 4
            val (er, eg, eb) = expected.rgbAt(x, y)
            val (ar, ag, ab) = actual.rgbAt(x, y)
            assertTrue(abs(er - ar) <= tolerance && abs(eg - ag) <= tolerance && abs(eb - ab) <= tolerance, "$what: quadrant at $x,$y is ($ar,$ag,$ab), expected ($er,$eg,$eb)")
        }
    }

    private fun PhotoAccess.picture(id: PhotoId?, target: TargetSize = view): RgbaPicture =
        assertIs<ImageResult.Loaded>(runBlocking { load(checkNotNull(id), target) }).picture

    @Test
    fun `every orientation of the same picture opens the right way up, the HEIC with container rotation too`() {
        val root = temp.resolve("library")
        for (n in 1..8) copyFixture("orientation/orientation-$n.jpg", root)
        copyFixture("orientation/heic-container-rotation.heic", root)
        scanned(root) { _, access, ids ->
            val upright = access.picture(ids["orientation-1.jpg"])
            for (n in 2..8) assertSameQuadrants(upright, access.picture(ids["orientation-$n.jpg"]), "orientation $n")
            assertSameQuadrants(upright, access.picture(ids["heic-container-rotation.heic"]), "the rotated HEIC")
        }
    }

    @Test
    fun `a HEIC with a small thumbnail opens from its full picture, the right way up`() {
        val root = temp.resolve("library")
        copyFixture("heic/with-thumbnail.heic", root)
        copyFixture("heic/rotated-with-thumbnail.heic", root)
        scanned(root) { _, access, ids ->
            val plain = access.picture(ids["with-thumbnail.heic"])
            assertTrue(maxOf(plain.width, plain.height) > 320, "the thumbnail was shown: ${plain.width} x ${plain.height}")
            assertSameQuadrants(plain, access.picture(ids["rotated-with-thumbnail.heic"]), "the rotated HEIC")
        }
    }

    @Test
    fun `a photo changed since the scan opens as it is now`() {
        val root = temp.resolve("library")
        val file = root.resolve("changing.jpg")
        writePicture(file, 320, 240, colour = 0xFF2060C0.toInt())
        scanned(root) { _, access, ids ->
            access.picture(ids["changing.jpg"])
            writePicture(file, 320, 240, colour = 0xFFC03020.toInt())
            val (red, _, blue) = access.picture(ids["changing.jpg"]).rgbAt(160, 120)
            assertTrue(red > 150 && blue < 100, "the old picture was shown")
        }
    }

    @Test
    fun `a photo whose file has gone, and one whose bytes are no longer a picture, can't be shown and can't be copied, and are told apart`() {
        val root = temp.resolve("library")
        writePicture(root.resolve("gone.jpg"))
        writePicture(root.resolve("spoilt.jpg"))
        scanned(root) { _, access, ids ->
            Files.delete(root.resolve("gone.jpg"))
            Files.write(root.resolve("spoilt.jpg"), fixture("problems/random-bytes.jpg"))
            val share = Share(access, KeepingClipboard())
            val spoilt = checkNotNull(ids["spoilt.jpg"])
            assertEquals(ImageResult.Damaged, runBlocking { access.load(spoilt, view) })
            assertEquals(CopyResult.Damaged, runBlocking { share.copy(spoilt) })
            val gone = checkNotNull(ids["gone.jpg"])
            assertEquals(ImageResult.NotThere, runBlocking { access.load(gone, view) })
            assertEquals(CopyResult.NotThere, runBlocking { share.copy(gone) })
        }
    }

    @Test
    fun `a copy of a very big photo is at most 24 megapixels, its shape kept`() {
        val root = temp.resolve("library")
        // 8000 x 4000 is 32 megapixels; a solid colour keeps the file small.
        writePicture(root.resolve("big.jpg"), 8000, 4000)
        scanned(root) { _, access, ids ->
            val clipboard = KeepingClipboard()
            assertEquals(CopyResult.Copied, runBlocking { Share(access, clipboard).copy(checkNotNull(ids["big.jpg"])) })
            val copied = clipboard.pictures.single()
            assertTrue(copied.width.toLong() * copied.height <= 24_000_000L, "${copied.width} x ${copied.height}")
            assertTrue(copied.width.toLong() * copied.height > 23_000_000L, "scaled down further than needed: ${copied.width} x ${copied.height}")
            assertEquals(2.0, copied.width.toDouble() / copied.height, 0.01)
        }
    }
}
