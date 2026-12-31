package photopher.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.plus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.grouping.GroupKey
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.photo.Verdict
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.SaveResult
import photopher.core.ports.TargetSize
import photopher.core.work.LockState
import photopher.services.library.Library
import photopher.services.photo.ImageResult
import photopher.services.photo.PictureReader
import photopher.services.review.Mark
import photopher.services.review.Marks
import photopher.services.review.PhotoPreviews
import photopher.services.review.Review
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/** The user's marks over real files, stores and the wired scan: the library's snapshot, the previews, and later checks. */
@EnabledOnOs(OS.WINDOWS)
class MarkedImagesWiredTest {
    @TempDir
    lateinit var temp: Path

    private val pictures get() = temp.resolve("Pictures")
    private val taken = "2024:01:02 10:15:30"

    /** The rig with the library, the preview store and the marks running as the app wires them. */
    private inner class Running(val rig: ScanRig) {
        val scope = CoroutineScope(Job())
        private val previewJobs = SupervisorJob(scope.coroutineContext[Job])
        val live = Library(rig.catalog, rig.catalog.changes, rig.catalog, MutableStateFlow(LockState.Idle), rig.dispatchers.library)
        val marks = Marks(
            rig.catalog,
            PhotoPreviews(rig.catalog, rig.files, rig.assembly.metadata, rig.assembly.previewMaker, rig.previews, UpperCaseUtf16PathKeys, scope + previewJobs),
        )

        /** Every preview started so far has been made, or given up. */
        fun awaitPreviewsDone() = runBlocking { withTimeout(20.seconds) { previewJobs.children.forEach { it.join() } } }

        fun id(name: String): PhotoId = idIn(rig, name)

        fun mark(mark: suspend Marks.() -> SaveResult<Mark>): Mark = runBlocking { assertIs<SaveResult.Ok<Mark>>(marks.mark()).value }

        fun undo(mark: Mark) = runBlocking { assertEquals(SaveResult.Ok(true), marks.undo(mark)) }

        fun awaitPreview(name: String, stored: Boolean) = runBlocking {
            withTimeout(20.seconds) { while ((rig.previews.get(id(name)) != null) != stored) delay(20) }
        }

        /** Every change set has been taken in, and the snapshot then equals what the catalog gives. */
        fun assertSameAsCatalog(): LibrarySnapshot = runBlocking {
            val held = rig.catalog.loadLibrary()
            val expected = Triple(held.photos.associateBy { it.id }, held.folders.associateBy { it.id }, held.leftOut.size)
            fun now() = live.snapshot.value.let { Triple(it.photos, it.folders, it.leftOutCount) }
            val end = System.nanoTime() + 20_000_000_000
            while (now() != expected && System.nanoTime() < end) delay(20)
            assertEquals(expected, now())
            live.snapshot.value
        }
    }

    private fun idIn(rig: ScanRig, name: String): PhotoId = runBlocking {
        val folders = rig.catalog.loadLibrary().folders.map { it.path }
        val drive = checkNotNull(rig.drives.driveAt(pictures)).identity
        folders.flatMap { rig.catalog.storedFilesIn(drive, it) }.first { it.nameKey.value == name.uppercase() && it.presence == Presence.PRESENT }.id
    }

    private fun running(rig: ScanRig, body: Running.() -> Unit) = Running(rig).run {
        try {
            runBlocking {
                live.start(scope)
                rig.previews.followCatalog(rig.catalog.changes, scope)
            }
            body()
        } finally {
            scope.cancel()
        }
    }

    private fun fixture(name: String, into: Path) {
        Files.createDirectories(into)
        val bytes = checkNotNull(javaClass.getResourceAsStream("/fixtures/$name")) { "fixture $name is missing" }.use { it.readAllBytes() }
        Files.write(into.resolve(name.substringAfterLast('/')), bytes)
    }

    @Test
    fun `after any mix of marks and undos the snapshot is what a fresh load gives, with previews of the photos alone`() {
        fixture("orientation/orientation-1.jpg", pictures)
        writePicture(pictures.resolve("Screenshot 1.jpg"))
        for (n in 2..4) writePicture(pictures.resolve("Shots").resolve("Screenshot $n.jpg"))
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            running(rig) {
                val start = assertSameAsCatalog()
                val one = id("Screenshot 1.jpg")
                val shots = (2..4).map { id("Screenshot $it.jpg") }
                val photo = id("orientation-1.jpg")

                val asPhoto = mark { markPhoto(shots[0]) }
                val folder = mark { markNotPhotos(shots.drop(1)) }
                val out = mark { takeOut(photo) }
                val marked = assertSameAsCatalog()
                assertEquals(setOf(shots[0]) to 2, marked.photos.keys to marked.leftOutCount)
                awaitPreview("Screenshot 2.jpg", stored = true)
                awaitPreview("orientation-1.jpg", stored = false)
                for (showBy in ShowBy.entries) {
                    val top = assertNotNull(Grouping(Locale.US).level(marked, GroupKey.Top(showBy)))
                    assertEquals(1, top.tiles.sumOf { it.photoCount } + top.photos.size, "$showBy")
                }

                // Marked again on the list after being taken out, both ways, and undone: it waits again.
                undo(mark { markPhoto(photo) })
                undo(mark { markNotPhotos(listOf(photo)) })
                assertSameAsCatalog()
                undo(asPhoto); undo(folder); undo(out)
                assertEquals(start.copy(version = 0), assertSameAsCatalog().copy(version = 0))
                awaitPreview("Screenshot 2.jpg", stored = false)
                awaitPreview("orientation-1.jpg", stored = true)

                mark { markNotPhotos(shots) }
                mark { markNotPhotos(listOf(one)) }
                val done = assertSameAsCatalog()
                assertEquals(0, done.leftOutCount)
                val inside = assertNotNull(Grouping(Locale.US).level(done, GroupKey.Top(ShowBy.FOLDER))).tiles
                assertEquals(listOf("Pictures"), inside.map { it.name }, "the folder with no photo left has no tile")
            }
        }
    }

    @Test
    fun `a check opens no marked image that is unchanged, and keeps the choice on a changed one`() {
        // Dated, so a changed file is still the same image.
        val names = listOf("Screenshot 1.jpg", "Screenshot 2.jpg", "holiday.jpg")
        for ((i, name) in names.withIndex()) writeDatedPicture(pictures.resolve(name), taken, 320 + i, 240)
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            val ids = names.map { idIn(rig, it) }
            running(rig) {
                mark { markPhoto(ids[0]) }
                mark { markNotPhotos(listOf(ids[1])) }
                mark { takeOut(ids[2]) }
                assertSameAsCatalog()
                awaitPreview(names[0], stored = true)
                awaitPreview(names[2], stored = false)

                rig.files.read.clear()
                rig.startupCheck()
                assertEquals(emptyList(), rig.files.read.toList())

                for ((i, name) in names.withIndex()) writeDatedPicture(pictures.resolve(name), taken, 500 + i, 300)
                rig.startupCheck()
                assertEquals(ids, names.map(::id), "still the same images")
                val snapshot = assertSameAsCatalog()
                assertEquals(setOf(ids[0]) to 1, snapshot.photos.keys to snapshot.leftOutCount)
                val file = Files.size(pictures.resolve(names[0]))
                runBlocking {
                    assertEquals(file, rig.previews.get(ids[0])?.fingerprint?.sizeBytes, "a preview of the new file")
                    assertNull(rig.previews.get(ids[1]))
                    assertNull(rig.previews.get(ids[2]))
                }
                rig.files.read.clear()
                rig.startupCheck()
                assertEquals(emptyList(), rig.files.read.toList())
            }
        }
    }

    @Test
    fun `a preview never stored before Photopher closed is made by the next check`() {
        writePicture(pictures.resolve("Screenshot 1.jpg"))
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            val id = idIn(rig, "Screenshot 1.jpg")
            // The choice alone, as a close straight after it leaves things.
            runBlocking { rig.catalog.chooseImages(listOf(id), Verdict.LEFT_OUT, Verdict.PHOTO) }
            assertNull(runBlocking { rig.previews.get(id) })
            rig.startupCheck()
            assertNotNull(runBlocking { rig.previews.get(id) })
        }
    }

    @Test
    fun `a damaged image marked as a photo stays one and can't be shown, and one stored only online is never opened`() {
        val damaged = pictures.resolve("Screenshot 1.jpg")
        val online = pictures.resolve("Screenshot 2.jpg")
        writePicture(damaged)
        writePicture(online)
        ScanRig(temp.resolve("appdata"), listOf(pictures)).use { rig ->
            rig.firstScan(rig.track(pictures))
            val ids = listOf("Screenshot 1.jpg", "Screenshot 2.jpg").map { idIn(rig, it) }
            // Cut off in the picture itself.
            Files.write(damaged, Files.readAllBytes(damaged).copyOf(200))
            rig.onlineOnly.add(online)
            running(rig) {
                rig.files.read.clear()
                ids.forEach { mark { markPhoto(it) } }
                val review = Review(
                    rig.catalog, live.snapshot, Grouping(Locale.US), Locale.US,
                    PictureReader(rig.catalog, rig.files, rig.assembly.metadata, rig.assembly.decoder), rig.dispatchers.cpu,
                )
                fun assertDamagedPhoto() {
                    assertEquals(true, ids[0] in assertSameAsCatalog().photos)
                    runBlocking {
                        assertNull(rig.previews.get(ids[0]))
                        assertEquals(ImageResult.Damaged, review.show(ids[0], TargetSize.FitWithin(1920, 1080)))
                    }
                }
                awaitPreviewsDone()
                assertEquals(listOf(damaged), rig.files.read.toList(), "the one stored only online is never opened")
                assertEquals(true, ids[1] in assertSameAsCatalog().photos)
                assertNull(runBlocking { rig.previews.get(ids[1]) })
                assertDamagedPhoto()
                rig.startupCheck()
                assertDamagedPhoto()
                assertNull(runBlocking { rig.previews.get(ids[1]) })
                assertEquals(false, online in rig.files.read)
            }
        }
    }
}
