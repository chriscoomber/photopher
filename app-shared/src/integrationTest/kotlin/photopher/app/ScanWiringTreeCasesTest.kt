package photopher.app

import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.place.DriveIdentity
import photopher.core.place.PlaceList
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.photo.ImageFormat
import photopher.core.ports.DecodeRoute
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.previews.ThumbStore
import photopher.media.heif.HeifLoadResult
import photopher.media.heif.LibheifLoader
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import photopher.platform.files.PlatformFiles
import photopher.services.scan.PendingReason
import photopher.services.scan.PipelineResult
import photopher.services.scan.ScanRoot
import photopher.services.scan.ScanScope
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The wired scan over trees with the awkward cases a real photo folder holds: damaged and mislabelled
 * files, mixed extension case, hidden and system folders, folders and files the user may not open,
 * very long paths, files replaced, deleted and put back. Real stores, real natives, the real Windows
 * lister and decoders; the committed fixture images are copied into temp trees, nothing touches a user folder.
 */
@EnabledOnOs(OS.WINDOWS)
class ScanWiringTreeCasesTest {
    @TempDir
    lateinit var temp: Path

    private val dispatchers = ProductionDispatchers.create()
    private val workers = ProductionDispatchers.workerCounts()
    private val drive = DriveIdentity("wiring-tree-cases")
    private val user: String = System.getProperty("user.name")

    private fun fixture(name: String): ByteArray =
        checkNotNull(ScanWiringTreeCasesTest::class.java.getResourceAsStream("/fixtures/$name")) { "fixture $name is missing" }.use { it.readAllBytes() }

    private fun copyFixture(name: String, into: Path, asName: String = name.substringAfterLast('/')): Path {
        Files.createDirectories(into)
        return into.resolve(asName).also { Files.write(it, fixture(name)) }
    }

    private fun jpeg(path: Path, width: Int, height: Int, colour: Int = 0xFF3070C0.toInt()) {
        Files.createDirectories(path.parent)
        Surface.makeRasterN32Premul(width, height).use { surface ->
            surface.canvas.clear(colour)
            surface.makeImageSnapshot().use { Files.write(path, checkNotNull(it.encodeToData(EncodedImageFormat.JPEG, 90)).bytes) }
        }
    }

    private fun <T> withParts(body: (RootParts, ScanAssembly) -> T): T {
        val nativeDir = Path.of(requireNotNull(System.getProperty("photopher.nativeDir")))
        val appData = Files.createDirectories(temp.resolve("appdata"))
        val catalog = (CatalogDb.open(appData.resolve("catalog.db"), UpperCaseUtf16PathKeys, dispatchers) as StoreOpenResult.Opened).store
        val previews = (ThumbStore.open(appData.resolve("previews.db"), catalog.identity, dispatchers) as StoreOpenResult.Opened).store
        val heic = assertIs<HeifLoadResult.Loaded>(LibheifLoader().load(nativeDir)).decoder
        RootParts(catalog, previews, heic).use { parts ->
            val files = PlatformFiles.forOs(OsFamily.WINDOWS, dispatchers.io, PlaceList(listOf(temp), UpperCaseUtf16PathKeys))
            val drives = PlatformPorts.drives(OsFamily.WINDOWS, dispatchers.io)
            val assembly = ScanWiring.build(parts, files, drives, EditionFeatures(emptyList()), UpperCaseUtf16PathKeys, dispatchers, workers)
            return body(parts, assembly)
        }
    }

    private fun scan(assembly: ScanAssembly, root: Path) =
        assertIs<PipelineResult.Finished>(runBlocking { assembly.pipeline.run(ScanScope(listOf(ScanRoot(root, drive, TrackedFolderId(1))))) }).summary

    private fun icacls(path: Path, vararg args: String): Int =
        ProcessBuilder("icacls", path.toString(), *args).redirectErrorStream(true).start().let { it.inputStream.readAllBytes(); it.waitFor() }

    private fun fingerprintOf(path: Path) = photopher.core.photo.Fingerprint(Files.size(path), Files.getLastModifiedTime(path).toMillis())

    @Test
    fun `damaged files get no row and the rest of the folder is still scanned`() {
        val root = temp.resolve("library")
        copyFixture("formats/pattern-lower.jpg", root)
        for (name in listOf("problems/truncated.jpg", "problems/empty.jpg", "problems/random-bytes.jpg", "problems/broken.heic")) copyFixture(name, root)
        withParts { _, assembly ->
            val summary = scan(assembly, root)
            assertEquals(1, summary.rowsWritten)
            assertEquals(4, summary.process.damaged)
            assertEquals(0, summary.process.readProblems)
        }
    }

    @Test
    fun `a PNG named as a JPEG is stored as a PNG`() {
        val root = temp.resolve("library")
        val file = copyFixture("formats/png-named-as.jpg", root)
        withParts { parts, assembly ->
            val summary = scan(assembly, root)
            assertEquals(1, summary.rowsWritten)
            assertEquals(mapOf(ImageFormat.PNG to 1), summary.process.processedByFormat)
            val stored = runBlocking { parts.catalog.storedFilesIn(drive, root.toString()) }.single()
            assertEquals(ImageFormat.PNG, runBlocking { parts.catalog.image(stored.id) }!!.record.format)
            assertEquals(fingerprintOf(file), stored.fingerprint)
        }
    }

    @Test
    fun `files are found whatever the case of their extension`() {
        val root = temp.resolve("library")
        for (stem in listOf("lower", "upper")) {
            for (ext in listOf("jpg", "png", "heic", "webp")) {
                val name = if (stem == "lower") "pattern-lower.$ext" else "pattern-upper.${ext.uppercase()}"
                copyFixture("formats/$name", root)
            }
        }
        withParts { _, assembly ->
            val summary = scan(assembly, root)
            assertEquals(8, summary.walk.found)
            assertEquals(8, summary.rowsWritten)
            assertEquals(mapOf(ImageFormat.JPEG to 2, ImageFormat.PNG to 2, ImageFormat.HEIC to 2, ImageFormat.WEBP to 2), summary.process.processedByFormat)
        }
    }

    @Test
    fun `a HEIC with a thumbnail is previewed from the thumbnail and one without from the primary image`() {
        val root = temp.resolve("library")
        copyFixture("heic/with-thumbnail.heic", root)
        copyFixture("formats/pattern-lower.heic", root)
        withParts { _, assembly ->
            val summary = scan(assembly, root)
            assertEquals(2, summary.rowsWritten)
            assertEquals(mapOf(DecodeRoute.HEIC_THUMBNAIL to 1, DecodeRoute.HEIC_PRIMARY to 1), summary.process.routes)
        }
    }

    @Test
    fun `hidden and system folders in a temp tree are skipped and not recorded`() {
        val root = temp.resolve("library")
        jpeg(root.resolve("a.jpg"), 320, 240)
        jpeg(root.resolve("hidden-folder").resolve("b.jpg"), 320, 240)
        jpeg(root.resolve("system-folder").resolve("c.jpg"), 320, 240)
        Files.setAttribute(root.resolve("hidden-folder"), "dos:hidden", true)
        Files.setAttribute(root.resolve("system-folder"), "dos:system", true)
        withParts { parts, assembly ->
            val summary = scan(assembly, root)
            // Only the visible photo is found; the two folders are never entered, so nothing is counted for them.
            assertEquals(1, summary.walk.found)
            assertEquals(1, summary.rowsWritten)
            assertEquals(0, summary.walk.foldersNotListed)
            val stored = runBlocking { parts.catalog.loadLibrary() }
            assertEquals(setOf("A.JPG"), stored.photos.map { it.nameKey.value }.toSet())
            assertEquals(emptyList(), stored.folders.map { it.path }.filter { it.contains("-folder") }, "a hidden or system folder got a row")
        }
    }

    @Test
    fun `a folder the user may not list is counted and the scan goes on`() {
        val root = temp.resolve("library")
        jpeg(root.resolve("a.jpg"), 320, 240)
        jpeg(root.resolve("locked").resolve("hidden-away.jpg"), 320, 240)
        assumeTrue(icacls(root.resolve("locked"), "/deny", "$user:(RD)") == 0, "this machine does not allow changing a folder's permissions")
        try {
            withParts { _, assembly ->
                val summary = scan(assembly, root)
                assertEquals(1, summary.walk.foldersNotListed)
                assertEquals(1, summary.rowsWritten)
            }
        } finally {
            icacls(root.resolve("locked"), "/remove:d", user)
        }
    }

    @Test
    fun `a photo the user may not read is counted as a read problem and the others are scanned`() {
        val root = temp.resolve("library")
        jpeg(root.resolve("a.jpg"), 320, 240)
        jpeg(root.resolve("secret.jpg"), 320, 240)
        assumeTrue(icacls(root.resolve("secret.jpg"), "/deny", "$user:(R)") == 0, "this machine does not allow changing a file's permissions")
        try {
            withParts { _, assembly ->
                val summary = scan(assembly, root)
                assertEquals(1, summary.process.readProblems)
                assertEquals(1, summary.rowsWritten)
            }
        } finally {
            icacls(root.resolve("secret.jpg"), "/remove:d", user)
        }
    }

    @Test
    fun `photos in a folder whose path is longer than 260 characters are scanned`() {
        var deep = temp.resolve("library")
        while (deep.toString().length < 300) deep = deep.resolve("a-folder-with-a-fairly-long-name")
        jpeg(deep.resolve("deep.jpg"), 320, 240)
        assertTrue(deep.resolve("deep.jpg").toString().length > 260)
        withParts { _, assembly ->
            val summary = scan(assembly, temp.resolve("library"))
            assertEquals(1, summary.rowsWritten)
            assertEquals(0, summary.process.readProblems)
        }
    }

    @Test
    fun `a file replaced between two scans keeps its row and gets a preview for its new fingerprint`() {
        val root = temp.resolve("library")
        val photo = root.resolve("a.jpg")
        jpeg(photo, 320, 240)
        jpeg(root.resolve("b.jpg"), 320, 240)
        withParts { parts, assembly ->
            scan(assembly, root)
            val before = runBlocking { parts.catalog.storedFilesIn(drive, root.toString()) }.single { it.nameKey == UpperCaseUtf16PathKeys.keyOf("a.jpg") }
            jpeg(photo, 640, 480, colour = 0xFFC03070.toInt())
            Files.setLastModifiedTime(photo, java.nio.file.attribute.FileTime.fromMillis(Files.getLastModifiedTime(photo).toMillis() + 60_000))

            val second = scan(assembly, root)

            assertEquals(mapOf(PendingReason.CHANGED to 1), second.walk.pending)
            assertEquals(1, second.rowsWritten)
            val stored = runBlocking { parts.catalog.storedFilesIn(drive, root.toString()) }
            assertEquals(2, stored.size)
            val after = stored.single { it.nameKey == before.nameKey }
            assertEquals(before.id, after.id)
            assertEquals(fingerprintOf(photo), after.fingerprint)
            assertEquals(after.fingerprint, assertNotNull(runBlocking { parts.previews.get(after.id) }).fingerprint)
        }
    }

    @Test
    fun `a file deleted and put back unchanged keeps its row and is not read again`() {
        val root = temp.resolve("library")
        val photo = root.resolve("a.jpg")
        jpeg(photo, 320, 240)
        jpeg(root.resolve("b.jpg"), 320, 240)
        withParts { parts, assembly ->
            scan(assembly, root)
            val before = runBlocking { parts.catalog.storedFilesIn(drive, root.toString()) }.toSet()
            val bytes = Files.readAllBytes(photo)
            val modified = Files.getLastModifiedTime(photo)
            Files.delete(photo)
            scan(assembly, root)
            Files.write(photo, bytes)
            Files.setLastModifiedTime(photo, modified)

            val third = scan(assembly, root)

            assertEquals(0, third.process.processed)
            assertEquals(2, third.walk.unchanged)
            assertEquals(before, runBlocking { parts.catalog.storedFilesIn(drive, root.toString()) }.toSet())
        }
    }

    @Test
    fun `scanning leaves every original unchanged and adds no file beside it`() {
        val root = temp.resolve("library")
        jpeg(root.resolve("a.jpg"), 320, 240)
        jpeg(root.resolve("sub").resolve("b.jpg"), 640, 480)
        copyFixture("formats/pattern-lower.png", root.resolve("sub"))
        copyFixture("problems/truncated.jpg", root)
        Files.writeString(root.resolve("notes.txt"), "not a picture")
        fun snapshot(): Map<String, Triple<String, Long, Long>> = Files.walk(root).use { stream ->
            stream.filter { Files.isRegularFile(it) }.toList().associate { file ->
                root.relativize(file).toString() to Triple(
                    MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)).joinToString("") { "%02x".format(it) },
                    Files.size(file), Files.getLastModifiedTime(file).toMillis(),
                )
            }
        }
        val folders = { Files.walk(root).use { s -> s.filter { Files.isDirectory(it) }.map { root.relativize(it).toString() }.toList().toSet() } }
        val filesBefore = snapshot()
        val foldersBefore = folders()
        withParts { _, assembly ->
            scan(assembly, root)
            scan(assembly, root)
        }
        assertEquals(filesBefore, snapshot())
        assertEquals(foldersBefore, folders())
        assertNotEquals(0, filesBefore.size)
    }
}
