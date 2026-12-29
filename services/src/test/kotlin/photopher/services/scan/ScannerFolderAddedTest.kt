package photopher.services.scan

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import photopher.core.library.TrackedFolder
import photopher.core.photo.Presence
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.LockProgress
import photopher.core.scan.AddedFolderSummary
import photopher.core.scan.ScanResult
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import photopher.core.work.LockKind
import photopher.services.tracking.ReachedByOuter
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The scanner as the runner of an added folder's first look, and keeping reached-by-outer flags up to date. */
class ScannerFolderAddedTest {
    private val base: Path = Paths.get("").toAbsolutePath().resolve("folder-added-test")
    private val drive = DriveIdentity("test-drive")

    private inner class Rig(dispatcher: kotlinx.coroutines.CoroutineDispatcher) {
        val tree = FakeTree()
        val catalog = FakeCatalog()
        val pipeline = ScanPipeline(
            tree, FakeMetadata(), FakeSeeThroughCheck(), FakeDecoder(), FakeThumbnails(), catalog, catalog, FakePreviews(), emptyList(),
            UpperCaseUtf16PathKeys, dispatchersOf(dispatcher),
            PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1),
        )
        val scanner = Scanner(pipeline, Reachability(tree, FakeDrives()), catalog, catalog, clockAt(1_700_000_000_000L), ReachedByOuter(tree)) { }

        fun track(id: Long, path: Path, name: String, reachedByOuter: Boolean = false): TrackedFolderId {
            catalog.seedTracked(
                TrackedFolder(TrackedFolderId(id), drive, path.toString(), UpperCaseUtf16PathKeys.keyOf(path.toString()), name, reachedByOuter),
            )
            return TrackedFolderId(id)
        }

        fun photo(folder: Path, name: String): Path = tree.file(folder.resolve(name), Content.withDetails("photo-$name"))

        suspend fun run(job: LockJob): ScanResult.Finished = assertIs<JobResult.Done>(scanner.run(job, LockProgress { _, _ -> })).result

        fun flagOf(id: TrackedFolderId): Boolean = kotlinx.coroutines.runBlocking { catalog.trackedFolders().single { it.id == id }.reachedByOuter }
    }

    @Test
    fun `it runs an added folder's first look`() = runTest {
        assertTrue(LockKind.FOLDER_ADDED in Rig(StandardTestDispatcher(testScheduler)).scanner.kinds)
    }

    @Test
    fun `an added folder's look walks only that folder`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val pictures = rig.tree.dir(base.resolve("Pictures"))
        rig.photo(pictures, "a.jpg")
        rig.track(1, pictures, "Pictures")
        val holidays = rig.tree.dir(base.resolve("Holidays"))
        rig.photo(holidays, "b.jpg")
        val added = rig.track(2, holidays, "Holidays")
        rig.run(LockJob.FolderAdded(added, "Holidays"))
        assertEquals(listOf(holidays), rig.tree.lists)
    }

    @Test
    fun `the summary counts every photo the folder holds`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val holidays = rig.tree.dir(base.resolve("Holidays"))
        rig.photo(holidays, "a.jpg")
        rig.photo(rig.tree.dir(holidays.resolve("2020")), "b.jpg")
        val added = rig.track(1, holidays, "Holidays")
        assertEquals(AddedFolderSummary(photos = 2, alreadyInsideOf = null), rig.run(LockJob.FolderAdded(added, "Holidays")).addedFolder)
    }

    @Test
    fun `the summary counts photos already known in tracked folders it now surrounds`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val photos = rig.tree.dir(base.resolve("Photos"))
        val inner = rig.tree.dir(photos.resolve("Holidays"))
        rig.photo(inner, "a.jpg")
        val innerId = rig.track(1, inner, "Holidays")
        rig.run(LockJob.FirstScan(listOf(innerId)))
        rig.photo(photos, "b.jpg")
        val added = rig.track(2, photos, "Photos")
        rig.catalog.setReachedByOuter(mapOf(innerId to true))
        val summary = rig.run(LockJob.FolderAdded(added, "Photos")).addedFolder
        assertEquals(AddedFolderSummary(photos = 2, alreadyInsideOf = null), summary)
        assertEquals(2, rig.catalog.allRows().size)
    }

    @Test
    fun `the summary leaves out a tracked folder inside it that its walk does not reach`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val photos = rig.tree.dir(base.resolve("Photos"))
        val private = rig.tree.hidden(rig.tree.dir(photos.resolve("Private")))
        val wedding = rig.tree.dir(private.resolve("Wedding"))
        rig.photo(wedding, "w.jpg")
        val weddingId = rig.track(1, wedding, "Wedding")
        rig.run(LockJob.FirstScan(listOf(weddingId)))
        rig.photo(photos, "p.jpg")
        val added = rig.track(2, photos, "Photos")
        assertEquals(1, rig.run(LockJob.FolderAdded(added, "Photos")).addedFolder?.photos)
        assertEquals(Presence.PRESENT, rig.catalog.rowOf(wedding.toString(), "w.jpg")?.presence)
    }

    @Test
    fun `a folder inside one whose walk reaches it says which folder already holds its photos`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val pictures = rig.tree.dir(base.resolve("Pictures"))
        val holidays = rig.tree.dir(pictures.resolve("Holidays"))
        rig.photo(holidays, "a.jpg")
        val picturesId = rig.track(1, pictures, "Pictures")
        rig.run(LockJob.FirstScan(listOf(picturesId)))
        val added = rig.track(2, holidays, "Summer", reachedByOuter = true)
        val result = rig.run(LockJob.FolderAdded(added, "Summer"))
        assertEquals("Pictures", result.addedFolder?.alreadyInsideOf?.name)
        assertEquals(1, rig.catalog.allRows().size)
        assertEquals(0, result.newPhotos)
    }

    @Test
    fun `a folder that holds nothing gives a count of nothing`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val empty = rig.tree.dir(base.resolve("Empty"))
        val added = rig.track(1, empty, "Empty")
        assertEquals(AddedFolderSummary(0, null), rig.run(LockJob.FolderAdded(added, "Empty")).addedFolder)
    }

    @Test
    fun `other jobs carry no summary`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val pictures = rig.tree.dir(base.resolve("Pictures"))
        rig.track(1, pictures, "Pictures")
        assertNull(rig.run(LockJob.StartupCheck).addedFolder)
    }

    @Test
    fun `a walk of an outer folder marks an inner one unreached when a folder between them became hidden, and keeps its rows`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val pictures = rig.tree.dir(base.resolve("Pictures"))
        val between = rig.tree.dir(pictures.resolve("Family"))
        val wedding = rig.tree.dir(between.resolve("Wedding"))
        rig.photo(wedding, "w.jpg")
        rig.track(1, pictures, "Pictures")
        val weddingId = rig.track(2, wedding, "Wedding", reachedByOuter = true)
        rig.run(LockJob.StartupCheck)
        rig.tree.hidden(between)
        rig.run(LockJob.StartupCheck)
        assertEquals(false, rig.flagOf(weddingId))
        assertEquals(Presence.PRESENT, rig.catalog.rowOf(wedding.toString(), "w.jpg")?.presence)
    }

    @Test
    fun `a walk of an outer folder marks an inner one reached again when the folder between them is visible again`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val pictures = rig.tree.dir(base.resolve("Pictures"))
        val between = rig.tree.hidden(rig.tree.dir(pictures.resolve("Family")))
        val wedding = rig.tree.dir(between.resolve("Wedding"))
        rig.photo(wedding, "w.jpg")
        rig.track(1, pictures, "Pictures")
        val weddingId = rig.track(2, wedding, "Wedding", reachedByOuter = false)
        rig.tree.visible(between)
        rig.run(LockJob.StartupCheck)
        assertEquals(true, rig.flagOf(weddingId))
    }

    @Test
    fun `a walk leaves the flag of an inner folder that has gone, so its rows are marked missing`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val pictures = rig.tree.dir(base.resolve("Pictures"))
        val holidays = rig.tree.dir(pictures.resolve("Holidays"))
        rig.photo(holidays, "h.jpg")
        rig.track(1, pictures, "Pictures")
        val holidaysId = rig.track(2, holidays, "Holidays", reachedByOuter = true)
        rig.run(LockJob.StartupCheck)
        rig.tree.remove(holidays.resolve("h.jpg"))
        rig.tree.remove(holidays)
        rig.run(LockJob.StartupCheck)
        assertEquals(true, rig.flagOf(holidaysId))
        assertEquals(Presence.MISSING, rig.catalog.rowOf(holidays.toString(), "h.jpg")?.presence)
    }

    @Test
    fun `a walk changes no flag that is already right`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val pictures = rig.tree.dir(base.resolve("Pictures"))
        val holidays = rig.tree.dir(pictures.resolve("Holidays"))
        rig.track(1, pictures, "Pictures")
        rig.track(2, holidays, "Holidays", reachedByOuter = true)
        rig.run(LockJob.StartupCheck)
        assertTrue(rig.catalog.reachedWrites.all { it.isEmpty() })
    }

    @Test
    fun `a walk only answers for the folders it is the innermost outer folder of`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val photos = rig.tree.dir(base.resolve("Photos"))
        val pictures = rig.tree.dir(photos.resolve("Pictures"))
        val private = rig.tree.hidden(rig.tree.dir(pictures.resolve("Private")))
        val wedding = rig.tree.dir(private.resolve("Wedding"))
        val photosId = rig.track(1, photos, "Photos")
        rig.track(2, pictures, "Pictures", reachedByOuter = true)
        val weddingId = rig.track(3, wedding, "Wedding", reachedByOuter = false)
        rig.run(LockJob.FirstScan(listOf(photosId)))
        // Wedding's innermost outer folder is Pictures, so the walk of Photos leaves its flag to Pictures' walk.
        assertEquals(false, rig.flagOf(weddingId))
        assertTrue(rig.catalog.reachedWrites.none { weddingId in it })
    }

    @Test
    fun `a walk links the tracked folders it reaches into its own folder tree, and not those it doesn't reach`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val photos = rig.tree.dir(base.resolve("Photos"))
        val pictures = rig.tree.dir(photos.resolve("Pictures"))
        val private = rig.tree.hidden(rig.tree.dir(photos.resolve("Private")))
        val wedding = rig.tree.dir(private.resolve("Wedding"))
        rig.track(1, pictures, "Pictures")
        rig.track(2, wedding, "Wedding")
        val added = rig.track(3, photos, "Photos")
        rig.run(LockJob.FolderAdded(added, "Photos"))
        assertEquals(listOf(photos.toString() to listOf(pictures.toString())), rig.catalog.links.toList())
    }

    @Test
    fun `a walk with no tracked folder inside it links nothing`() = runTest {
        val rig = Rig(StandardTestDispatcher(testScheduler))
        val added = rig.track(1, rig.tree.dir(base.resolve("Holidays")), "Holidays")
        rig.run(LockJob.FolderAdded(added, "Holidays"))
        assertEquals(emptyList(), rig.catalog.links.toList())
    }
}
