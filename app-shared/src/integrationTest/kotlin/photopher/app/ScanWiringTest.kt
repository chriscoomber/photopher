package photopher.app

import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.PlaceList
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AnalysisResult
import photopher.core.ports.AnalyzerReadiness
import photopher.core.ports.PhotoAnalyzer
import photopher.core.ports.RgbaPicture
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.previews.ThumbStore
import photopher.media.heif.HeifLoadResult
import photopher.media.heif.LibheifLoader
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import photopher.platform.files.PlatformFiles
import photopher.services.scan.PipelineResult
import photopher.services.scan.ScanRoot
import photopher.services.scan.ScanScope
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/**
 * The scan wired as the app wires it: real stores in a temp folder, the real natives, the real Windows
 * lister and decoders, pictures made with Skia in a temp tree. Nothing touches a user folder.
 */
@EnabledOnOs(OS.WINDOWS)
class ScanWiringTest {
    @TempDir
    lateinit var temp: Path

    private val dispatchers = ProductionDispatchers.create()
    private val workers = ProductionDispatchers.workerCounts()
    private val drive = DriveIdentity("wiring-test")

    private class CountingAnalyzer : PhotoAnalyzer {
        val seen = AtomicInteger()
        override suspend fun prepare() = AnalyzerReadiness.Ready
        override suspend fun analyze(picture: RgbaPicture): AnalysisResult = AnalysisResult.Done.also { seen.incrementAndGet() }
        override fun close() {}
    }

    private fun picture(path: Path, width: Int, height: Int, format: EncodedImageFormat) {
        Files.createDirectories(path.parent)
        Surface.makeRasterN32Premul(width, height).use { surface ->
            surface.canvas.clear(0xFF3070C0.toInt())
            surface.makeImageSnapshot().use { Files.write(path, checkNotNull(it.encodeToData(format, 90)).bytes) }
        }
    }

    private fun makeTree(): Path {
        val root = temp.resolve("library")
        picture(root.resolve("a.jpg"), 640, 480, EncodedImageFormat.JPEG)
        picture(root.resolve("sub").resolve("b.png"), 300, 200, EncodedImageFormat.PNG)
        picture(root.resolve("sub").resolve("c.jpg"), 480, 640, EncodedImageFormat.JPEG)
        Files.writeString(root.resolve("notes.txt"), "not a picture")
        return root
    }

    private fun <T> withParts(analyzers: List<PhotoAnalyzer> = emptyList(), body: (RootParts, ScanAssembly) -> T): T {
        val nativeDir = Path.of(requireNotNull(System.getProperty("photopher.nativeDir")))
        val appData = Files.createDirectories(temp.resolve("appdata"))
        val catalog = (CatalogDb.open(appData.resolve("catalog.db"), UpperCaseUtf16PathKeys, dispatchers) as StoreOpenResult.Opened).store
        val previews = (ThumbStore.open(appData.resolve("previews.db"), catalog.identity, dispatchers) as StoreOpenResult.Opened).store
        val heic = assertIs<HeifLoadResult.Loaded>(LibheifLoader().load(nativeDir)).decoder
        RootParts(catalog, previews, heic).use { parts ->
            val files = PlatformFiles.forOs(OsFamily.WINDOWS, dispatchers.io, PlaceList(listOf(temp), UpperCaseUtf16PathKeys))
            val drives = PlatformPorts.drives(OsFamily.WINDOWS, dispatchers.io)
            val assembly = ScanWiring.build(parts, files, drives, EditionFeatures(analyzers), UpperCaseUtf16PathKeys, dispatchers, workers)
            return body(parts, assembly)
        }
    }

    private fun scope(root: Path) = ScanScope(listOf(ScanRoot(root, drive, TrackedFolderId(1))))

    @Test
    fun `the wired pipeline scans a temp tree into the catalog and the preview store`() {
        val root = makeTree()
        withParts { parts, assembly ->
            val result = assertIs<PipelineResult.Finished>(runBlocking { assembly.pipeline.run(scope(root)) })
            assertEquals(3, result.summary.rowsWritten)
            assertEquals(3, result.summary.previewsWritten)
            assertEquals(1, result.summary.walk.otherFilesPassed)
            val stored = runBlocking { parts.catalog.storedFilesIn(drive, root.toString()) }
            assertEquals(1, stored.size)
            val preview = assertNotNull(runBlocking { parts.previews.get(stored.single().id) })
            assertEquals(stored.single().fingerprint, preview.fingerprint)
        }
    }

    @Test
    fun `a second scan of the unchanged tree reads no file`() {
        val root = makeTree()
        withParts { _, assembly ->
            runBlocking { assembly.pipeline.run(scope(root)) }
            val second = assertIs<PipelineResult.Finished>(runBlocking { assembly.pipeline.run(scope(root)) })
            assertEquals(0, second.summary.process.processed)
            assertEquals(3, second.summary.walk.unchanged)
            assertEquals(emptyMap(), second.summary.walk.pending)
        }
    }

    @Test
    fun `a junction in the tree is not followed`() {
        val root = makeTree()
        val elsewhere = temp.resolve("elsewhere")
        picture(elsewhere.resolve("outside.jpg"), 100, 100, EncodedImageFormat.JPEG)
        val made = ProcessBuilder("cmd", "/c", "mklink", "/J", root.resolve("junction").toString(), elsewhere.toString())
            .redirectErrorStream(true).start().let { it.inputStream.readAllBytes(); it.waitFor() }
        assertEquals(0, made, "mklink /J failed")
        withParts { _, assembly ->
            val result = assertIs<PipelineResult.Finished>(runBlocking { assembly.pipeline.run(scope(root)) })
            assertEquals(1, result.summary.walk.linksPassed)
            assertEquals(3, result.summary.rowsWritten)
        }
    }

    @Test
    fun `the edition's analyzers run in the wired pipeline`() {
        val root = makeTree()
        val analyzer = CountingAnalyzer()
        withParts(listOf(analyzer)) { _, assembly ->
            runBlocking { assembly.pipeline.run(scope(root)) }
            assertEquals(3, analyzer.seen.get())
        }
    }

    // ---- The first scan as the scanner runs it: through the guard, with tracked folders in the catalog ----

    private fun scanRig(vararg allowed: Path) = ScanRig(temp.resolve("appdata-rig"), allowed.toList())

    @Test
    fun `a first scan through the wired scanner over a temp tree finds every photo and meets no refusal`() {
        val root = makeTree()
        scanRig(root).use { rig ->
            val done = rig.firstScan(rig.track(root))
            val finished = done.result
            assertEquals(3, finished.newPhotos)
            assertEquals(0, finished.skippedItems)
            assertEquals(emptyList(), finished.unreachable)
            assertEquals(emptyList(), finished.goneDuringScan)
            assertEquals(3, rig.photoCount())
            assertEquals(0, rig.files.refused)
        }
    }

    @Test
    fun `nothing outside the tracked folder is listed or read`() {
        val root = makeTree()
        val elsewhere = temp.resolve("elsewhere")
        picture(elsewhere.resolve("outside.jpg"), 100, 100, EncodedImageFormat.JPEG)
        makeJunction(root.resolve("junction"), elsewhere)
        scanRig(root).use { rig ->
            rig.firstScan(rig.track(root))
            val touched = rig.files.listed.toList() + rig.files.read.toList()
            assertEquals(emptyList(), touched.filterNot { it.startsWith(root) }, "paths outside the tracked folder were asked for")
            assertEquals(emptyList(), touched.filter { it.startsWith(root.resolve("junction")) }, "a junction was entered")
            assertEquals(3, rig.photoCount())
        }
    }

    @Test
    fun `hidden and system folders in a temp tree are skipped and not recorded`() {
        val root = temp.resolve("library")
        picture(root.resolve("a.jpg"), 320, 240, EncodedImageFormat.JPEG)
        picture(root.resolve("hidden-folder").resolve("b.jpg"), 320, 240, EncodedImageFormat.JPEG)
        picture(root.resolve("system-folder").resolve("c.jpg"), 320, 240, EncodedImageFormat.JPEG)
        Files.setAttribute(root.resolve("hidden-folder"), "dos:hidden", true)
        Files.setAttribute(root.resolve("system-folder"), "dos:system", true)
        scanRig(root).use { rig ->
            val finished = rig.firstScan(rig.track(root)).result
            assertEquals(1, finished.newPhotos)
            assertEquals(0, finished.skippedItems)
            assertEquals(emptyList(), rig.skippedItems())
            assertEquals(emptyList(), rig.files.listed.filter { it.startsWith(root.resolve("hidden-folder")) || it.startsWith(root.resolve("system-folder")) })
            assertEquals(emptyList(), rig.files.read.filter { it.startsWith(root.resolve("hidden-folder")) || it.startsWith(root.resolve("system-folder")) })
        }
    }

    @Test
    fun `a hidden tracked folder is scanned itself`() {
        val root = temp.resolve(".hidden-library")
        picture(root.resolve("a.jpg"), 320, 240, EncodedImageFormat.JPEG)
        Files.setAttribute(root, "dos:hidden", true)
        scanRig(root).use { rig ->
            assertEquals(1, rig.firstScan(rig.track(root)).result.newPhotos)
        }
    }

    @Test
    fun `a folder without read permission is recorded as a skipped folder`() {
        val root = temp.resolve("library")
        picture(root.resolve("a.jpg"), 320, 240, EncodedImageFormat.JPEG)
        picture(root.resolve("locked").resolve("hidden-away.jpg"), 320, 240, EncodedImageFormat.JPEG)
        withDenied(root.resolve("locked"), "RD") {
            scanRig(root).use { rig ->
                val finished = rig.firstScan(rig.track(root)).result
                assertEquals(1, finished.newPhotos)
                assertEquals(1, finished.skippedItems)
                assertEquals(
                    listOf(SkippedRow(root.resolve("locked").toString(), "FOLDER", "NOT_ALLOWED")),
                    rig.skippedItems(),
                )
            }
        }
    }

    @Test
    fun `a non-link reparse-point file is sent to be read and becomes a skipped item`() {
        val root = makeTree()
        val tagged = root.resolve("tagged.jpg")
        picture(tagged, 100, 100, EncodedImageFormat.JPEG)
        val refused = ReparseTags.setReparseTag(tagged)
        assumeTrue(refused == null, "Windows refused the test reparse tag (error $refused)")
        scanRig(root).use { rig ->
            val finished = rig.firstScan(rig.track(root)).result
            assertEquals(3, finished.newPhotos)
            assertEquals(1, finished.skippedItems)
            assertEquals(listOf(SkippedRow(tagged.toString(), "FILE", "NOT_ALLOWED")), rig.skippedItems())
            assertEquals(true, rig.files.read.any { it == tagged }, "the tagged file was never sent to be read")
        }
    }

    @Test
    fun `a damaged photo is recorded as a skipped item and gets no row`() {
        val root = makeTree()
        Files.write(root.resolve("broken.jpg"), ByteArray(64) { it.toByte() })
        scanRig(root).use { rig ->
            val finished = rig.firstScan(rig.track(root)).result
            assertEquals(3, finished.newPhotos)
            assertEquals(listOf(SkippedRow(root.resolve("broken.jpg").toString(), "FILE", "DAMAGED")), rig.skippedItems())
            assertEquals(3, rig.photoCount())
        }
    }

    @Test
    fun `scanning again replaces the skipped items of the folder instead of adding to them`() {
        val root = makeTree()
        Files.write(root.resolve("broken.jpg"), ByteArray(64) { it.toByte() })
        scanRig(root).use { rig ->
            val id = rig.track(root)
            rig.firstScan(id)
            Files.delete(root.resolve("broken.jpg"))
            val second = rig.firstScan(id).result
            assertEquals(0, second.skippedItems)
            assertEquals(emptyList(), rig.skippedItems())
        }
    }

    @Test
    fun `the lock's progress ends with every photo found and decided`() {
        val root = makeTree()
        scanRig(root).use { rig ->
            val seen = java.util.concurrent.CopyOnWriteArrayList<Pair<Int, Int>>()
            rig.firstScan(rig.track(root), progress = photopher.core.ports.LockProgress { done, total -> seen += done to total })
            assertEquals(3 to 3, seen.last())
            assertEquals(true, seen.all { (done, total) -> done <= total })
            assertEquals(seen.map { it.second }.sorted(), seen.map { it.second }, "the total went down")
            assertEquals(seen.map { it.first }.sorted(), seen.map { it.first }, "the done count went down")
        }
    }

    @Test
    fun `a tracked folder that is gone is named in the result and nothing is written for it`() {
        val root = makeTree()
        scanRig(root).use { rig ->
            val id = rig.track(root)
            root.toFile().deleteRecursively()
            val finished = rig.firstScan(id).result
            assertEquals(listOf(id), finished.unreachable)
            assertEquals(0, finished.newPhotos)
            assertEquals(0, rig.photoCount())
        }
    }
}
