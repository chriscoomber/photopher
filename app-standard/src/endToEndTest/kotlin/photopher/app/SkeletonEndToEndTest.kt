package photopher.app

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.app.skeleton.BundledSample
import photopher.app.skeleton.SampleOutcome
import photopher.app.skeleton.SkeletonState
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.data.AppDirs
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Wires the app as the app does at start-up: real stores in a temporary app data folder, the real natives from
 * the shipped layout, production contexts, no window. Each test is a fresh start of the app.
 */
class SkeletonEndToEndTest {
    @TempDir
    lateinit var appData: Path

    private val dispatchers = ProductionDispatchers.create()

    /** One start of the skeleton: opens the stores, takes both samples in, waits for the result, closes. */
    private fun <T> start(inspect: (AppDirs, SkeletonState.Done) -> T): T {
        val dirs = assertNotNull(AppDirs.of(appData, System::getProperty))
        NativeLibraryPaths.configure(dirs.nativeDir)
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val root = AppRoot(dirs, dispatchers, UpperCaseUtf16PathKeys, ProductionOpeners(UpperCaseUtf16PathKeys, dispatchers))
        try {
            val holder = assertIs<RootOpenResult.Opened>(root.open(scope)).skeleton
            holder.start()
            val done = runBlocking { withTimeout(60.seconds) { holder.state.first { it is SkeletonState.Done } } }
            return inspect(dirs, assertIs<SkeletonState.Done>(done))
        } finally {
            scope.cancel()
            root.close()
        }
    }

    @Test
    fun `takes in both samples and shows them read back from the stores`() {
        start { dirs, done ->
            val shown = done.samples.map { assertIs<SampleOutcome.Shown>(it) }
            assertEquals(listOf(LocalDateTime.of(2024, 5, 18, 10, 30), LocalDateTime.of(2023, 8, 2, 16, 45)), shown.map { it.takenAt })
            assertEquals(listOf("Sample JPEG", "Sample HEIC"), shown.map { it.camera.model })
            assertTrue(Files.exists(dirs.catalogFile))
            assertTrue(Files.exists(dirs.previewFile))
        }
    }

    @Test
    fun `shows each sample's preview the right way up`() {
        start { _, done ->
            done.samples.map { assertIs<SampleOutcome.Shown>(it) }.forEach { shown ->
                val pixels = shown.preview.toPixels()
                // The sun is top-left, the sky to its right, the ground at the bottom.
                assertNear(SUN, pixels.colourAt(40, 60), "sun in ${shown.sample}")
                assertNear(SKY, pixels.colourAt(200, 40), "sky in ${shown.sample}")
                assertNear(SKY, pixels.colourAt(200, 60), "sky beside the sun in ${shown.sample}")
                assertNear(GROUND, pixels.colourAt(120, 220), "ground in ${shown.sample}")
            }
        }
    }

    @Test
    fun `a second start keeps the same rows and ids`() {
        val firstIds = start { dirs, _ -> idsIn(dirs) }
        val secondIds = start { dirs, _ -> idsIn(dirs) }

        assertEquals(2, firstIds.catalogIds.size)
        assertEquals(firstIds, secondIds)
        assertEquals(firstIds.catalogIds.toSet(), secondIds.previewIds.toSet())
        assertEquals(2, secondIds.previewIds.size)
    }

    @Test
    fun `nothing native is unpacked into the temporary folder`() {
        start { _, _ -> }

        val temp = Path.of(System.getProperty("java.io.tmpdir"))
        val libraries = Files.walk(temp).use { paths -> paths.filter { it.fileName.toString().endsWith(".dll", ignoreCase = true) }.toList() }
        assertEquals(emptyList(), libraries)
    }

    private data class StoredIds(val catalogIds: List<Long>, val previewIds: List<Long>)

    /** Reads the two stores with plain SQL, so the check does not depend on the classes under test. */
    private fun idsIn(dirs: AppDirs): StoredIds {
        fun ids(file: Path, sql: String) = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery(sql).use { rows -> buildList { while (rows.next()) add(rows.getLong(1)) } }
            }
        }
        return StoredIds(ids(dirs.catalogFile, "SELECT id FROM image_file ORDER BY id"), ids(dirs.previewFile, "SELECT photo_id FROM preview ORDER BY photo_id"))
    }

    private class Rgb(val r: Int, val g: Int, val b: Int)

    /** The picture's colours as plain ARGB numbers, read straight from the bitmap. */
    private class Pixels(private val width: Int, private val argb: IntArray) {
        fun colourAt(x: Int, y: Int): Rgb {
            val value = argb[y * width + x]
            return Rgb((value shr 16) and 0xFF, (value shr 8) and 0xFF, value and 0xFF)
        }
    }

    private fun ImageBitmap.toPixels(): Pixels {
        val argb = IntArray(width * height)
        readPixels(argb)
        return Pixels(width, argb)
    }

    private fun assertNear(expected: Rgb, actual: Rgb, what: String) {
        // Preview JPEGs are lossy and resampled, so each channel may drift a little.
        val ok = listOf(expected.r - actual.r, expected.g - actual.g, expected.b - actual.b).all { kotlin.math.abs(it) <= 40 }
        assertTrue(ok, "$what: expected (${expected.r},${expected.g},${expected.b}) but was (${actual.r},${actual.g},${actual.b})")
    }

    private companion object {
        val SUN = Rgb(250, 220, 40)
        val SKY = Rgb(100, 160, 230)
        val GROUND = Rgb(70, 150, 60)
    }
}
