package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.LibrarySnapshot
import photopher.core.work.LockKind
import photopher.core.work.LockState
import photopher.services.library.Library
import java.nio.file.Path
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** The library snapshot kept up by the scan's change sets, against the snapshot a fresh load of the catalog gives. */
@EnabledOnOs(OS.WINDOWS)
class LibraryCatalogTest {
    @TempDir
    lateinit var temp: Path

    private fun loadedFromCatalog(rig: ScanRig): LibrarySnapshot = runBlocking {
        val contents = rig.catalog.loadLibrary()
        LibrarySnapshot(0, contents.photos.associateBy { it.id }, contents.folders.associateBy { it.id }, contents.trackedFolders, contents.leftOut.size)
    }

    /** Waits until the live snapshot holds what a fresh load holds, or the time is up; then compares them. */
    private fun assertSameAsCatalog(rig: ScanRig, live: Library) = runBlocking {
        var expected = loadedFromCatalog(rig)
        try {
            withTimeout(30.seconds) {
                while (true) {
                    val now = live.snapshot.value
                    expected = loadedFromCatalog(rig)
                    if (
                        now.photos == expected.photos && now.folders == expected.folders && now.trackedFolders == expected.trackedFolders &&
                        now.leftOutCount == expected.leftOutCount
                    ) break
                    delay(25)
                }
            }
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            // Fall through to the assertions, which say what differed.
        }
        val now = live.snapshot.value
        assertEquals(expected.photos, now.photos, "photos")
        assertEquals(expected.folders, now.folders, "folders")
        assertEquals(expected.trackedFolders, now.trackedFolders, "tracked folders")
        assertEquals(expected.leftOutCount, now.leftOutCount, "left-out images")
    }

    @Test
    fun `a scan's change sets give the same snapshot as loading the catalog afterwards`() {
        val library = temp.resolve("library")
        writePicture(library.resolve("a.jpg"))
        writePicture(library.resolve("2020").resolve("b.jpg"))
        writePicture(library.resolve("2020").resolve("trip").resolve("c.png"), format = org.jetbrains.skia.EncodedImageFormat.PNG)
        writePicture(library.resolve("2021").resolve("d.jpg"))
        writePicture(library.resolve("2021").resolve("icon.png"), 32, 32)
        writePicture(library.resolve("Screenshot 1.jpg"))
        ScanRig(temp.resolve("appdata"), listOf(library)).use { rig ->
            val lock = MutableStateFlow<LockState>(LockState.Idle)
            val live = Library(rig.catalog, rig.catalog.changes, rig.catalog, lock, rig.dispatchers.library)
            val scope = CoroutineScope(Job())
            try {
                runBlocking { live.start(scope) }
                // Everything below reaches the snapshot only through change sets: the tracked folder, the folders, the photos.
                lock.value = LockState.Locked(LockKind.FIRST_SCAN, 0, 0, Instant.now())
                val id = rig.track(library)
                rig.firstScan(id)
                lock.value = LockState.Idle

                assertSameAsCatalog(rig, live)
                assertEquals(4, live.snapshot.value.photos.size)
                assertEquals(1, live.snapshot.value.trackedFolders.size)
                assertEquals(2, live.snapshot.value.leftOutCount)
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun `a startup check's change sets give the same snapshot as loading the catalog, and gone photos lose their previews`() {
        val library = temp.resolve("library")
        writePicture(library.resolve("a.jpg"))
        writePicture(library.resolve("b.jpg"))
        writePicture(library.resolve("sub").resolve("c.jpg"))
        writePicture(library.resolve("sub").resolve("d.jpg"))
        writePicture(library.resolve("icon.png"), 32, 32)
        ScanRig(temp.resolve("appdata"), listOf(library)).use { rig ->
            rig.firstScan(rig.track(library))
            val before = runBlocking { rig.catalog.loadLibrary().photos.associate { it.nameKey.value to it.id } }
            val lock = MutableStateFlow<LockState>(LockState.Idle)
            val live = Library(rig.catalog, rig.catalog.changes, rig.catalog, lock, rig.dispatchers.library)
            val scope = CoroutineScope(Job())
            try {
                runBlocking {
                    live.start(scope)
                    rig.previews.followCatalog(rig.catalog.changes, scope)
                }
                // Deleted, replaced by another picture (no date or camera, so a different photo), and added.
                java.nio.file.Files.delete(library.resolve("b.jpg"))
                writePicture(library.resolve("sub").resolve("c.jpg"), width = 200, height = 100)
                writePicture(library.resolve("e.jpg"))
                java.nio.file.Files.delete(library.resolve("sub").resolve("d.jpg"))
                // One left-out image gone, two new ones.
                java.nio.file.Files.delete(library.resolve("icon.png"))
                writePicture(library.resolve("Screenshot 1.jpg"))
                writePicture(library.resolve("sub").resolve("Screenshot 2.jpg"))
                lock.value = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.now())
                val done = rig.startupCheck()
                lock.value = LockState.Idle

                assertSameAsCatalog(rig, live)
                val finished = done.result
                // Two photos and the left-out image.
                assertEquals(3, finished.madeMissing)
                assertEquals(1, finished.replaced)
                val gone = listOf(before.getValue("B.JPG"), before.getValue("C.JPG"), before.getValue("D.JPG"))
                runBlocking {
                    withTimeout(10.seconds) { while (gone.any { rig.previews.get(it) != null }) delay(25) }
                    assertTrue(rig.previews.get(before.getValue("A.JPG")) != null, "a kept photo lost its preview")
                }
                assertEquals(3, live.snapshot.value.photos.size)
                assertEquals(2, live.snapshot.value.leftOutCount)
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun `a photo that becomes an icon and then a photo again keeps its row, with change sets equal to a fresh load each time`() {
        val library = temp.resolve("library")
        val file = library.resolve("changing.jpg")
        val taken = "2024:01:02 10:15:30"
        writePicture(library.resolve("a.jpg"))
        writeDatedPicture(file, taken, 320, 240)
        ScanRig(temp.resolve("appdata"), listOf(library)).use { rig ->
            rig.firstScan(rig.track(library))
            val id = runBlocking { rig.catalog.loadLibrary().photos.single { it.nameKey.value == "CHANGING.JPG" }.id }
            val lock = MutableStateFlow<LockState>(LockState.Idle)
            val live = Library(rig.catalog, rig.catalog.changes, rig.catalog, lock, rig.dispatchers.library)
            val scope = CoroutineScope(Job())
            fun check() {
                lock.value = LockState.Locked(LockKind.STARTUP_CHECK, 0, 0, Instant.now())
                assertEquals(0, rig.startupCheck().result.replaced, "the same date and no camera, so the same picture")
                lock.value = LockState.Idle
                assertSameAsCatalog(rig, live)
            }
            fun awaitPreview(there: Boolean) = runBlocking {
                withTimeout(10.seconds) { while ((rig.previews.get(id) != null) != there) delay(25) }
            }
            try {
                runBlocking {
                    live.start(scope)
                    rig.previews.followCatalog(rig.catalog.changes, scope)
                }
                assertTrue(id in live.snapshot.value.photos)

                writeDatedPicture(file, taken, 48, 48)
                check()
                assertTrue(id !in live.snapshot.value.photos)
                assertEquals(1, live.snapshot.value.leftOutCount)
                assertEquals(listOf(id), runBlocking { rig.catalog.leftOutImages() }.map { it.id })
                awaitPreview(there = false)

                writeDatedPicture(file, taken, 400, 300)
                check()
                assertTrue(id in live.snapshot.value.photos)
                assertEquals(0, live.snapshot.value.leftOutCount)
                awaitPreview(there = true)
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun `a library started on a catalog that already holds photos starts with them`() {
        val library = temp.resolve("library")
        writePicture(library.resolve("a.jpg"))
        writePicture(library.resolve("sub").resolve("b.jpg"))
        ScanRig(temp.resolve("appdata"), listOf(library)).use { rig ->
            rig.firstScan(rig.track(library))
            val live = Library(rig.catalog, rig.catalog.changes, rig.catalog, MutableStateFlow<LockState>(LockState.Idle), rig.dispatchers.library)
            val scope = CoroutineScope(Job())
            try {
                runBlocking { live.start(scope) }
                val expected = loadedFromCatalog(rig)
                assertEquals(2, live.snapshot.value.photos.size)
                assertEquals(expected.photos, live.snapshot.value.photos)
                assertEquals(expected.folders, live.snapshot.value.folders)
                assertTrue(live.snapshot.value.version >= 1)
            } finally {
                scope.cancel()
            }
        }
    }
}
