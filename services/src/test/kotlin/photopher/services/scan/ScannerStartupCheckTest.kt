package photopher.services.scan

import photopher.services.tracking.ReachedByOuter
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import photopher.core.library.TrackedFolder
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.LockProgress
import photopher.core.scan.ScanResult
import photopher.core.scan.SkipReason
import photopher.core.scan.SkippedItem
import photopher.core.scan.SkippedKind
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The scanner's identity and presence rules, run as the startup check over every tracked folder. */
class ScannerStartupCheckTest {
    private val base: Path = Paths.get("").toAbsolutePath().resolve("startup-check-test")
    private val root: Path = base.resolve("root")
    private val drive = DriveIdentity("test-drive")
    private val one = TrackedFolderId(1)

    private inner class Rig(dispatcher: kotlinx.coroutines.CoroutineDispatcher, batchSize: Int = 256) {
        val tree = FakeTree().also { it.dir(root) }
        val catalog = FakeCatalog()
        val previews = FakePreviews()
        val drives = FakeDrives()
        val pipeline = ScanPipeline(
            tree, FakeMetadata(), FakeSeeThroughCheck(), FakeDecoder(), FakeThumbnails(), catalog, catalog, previews, emptyList(),
            UpperCaseUtf16PathKeys, dispatchersOf(dispatcher),
            PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1, batchSize = batchSize),
        )
        val scanner = Scanner(pipeline, Reachability(tree, drives), catalog, catalog, clockAt(1_700_000_000_000L), ReachedByOuter(tree)) { }

        init {
            track(one, root)
        }

        fun track(id: TrackedFolderId, path: Path, reachedByOuter: Boolean = false) {
            catalog.seedTracked(
                TrackedFolder(id, drive, path.toString(), UpperCaseUtf16PathKeys.keyOf(path.toString()), "Folder ${id.value}", reachedByOuter),
            )
        }

        fun photo(folder: Path, name: String, content: String = Content.withDetails("photo-$name")): Path =
            tree.file(folder.resolve(name), content)

        /** Runs the startup check and returns how it finished. */
        suspend fun check(): ScanResult.Finished =
            assertIs<JobResult.Done>(scanner.run(LockJob.StartupCheck, LockProgress { _, _ -> })).result

        fun row(folder: Path, name: String): FakeCatalog.Row = assertNotNull(catalog.rowOf(folder.toString(), name), "no row for $name")

        fun rowOrNull(folder: Path, name: String): FakeCatalog.Row? = catalog.rowOf(folder.toString(), name)

        fun skipped(): List<SkippedItem> = catalog.skippedWrites.lastOrNull()?.items.orEmpty()

        /** Starts afresh for the next check's reads and listings. */
        fun forgetCalls() {
            tree.reads.clear()
            tree.lists.clear()
        }
    }

    private fun TestScope.rig(batchSize: Int = 256) = Rig(StandardTestDispatcher(testScheduler), batchSize)

    private fun skippedFile(path: Path, reason: SkipReason) = SkippedItem(drive, path.toString(), SkippedKind.FILE, reason)

    // --- scope ----------------------------------------------------------------------------------

    @Test
    fun `checks every tracked folder, less one that another tracked folder's walk reaches`() = runTest {
        val rig = rig()
        val other = rig.tree.dir(base.resolve("other"))
        val inner = rig.tree.dir(root.resolve("inner"))
        rig.track(TrackedFolderId(2), other)
        rig.track(TrackedFolderId(3), inner, reachedByOuter = true)
        rig.photo(root, "a.jpg")
        rig.photo(inner, "b.jpg")
        rig.photo(other, "c.jpg")
        val result = rig.check()
        assertEquals(3, result.newPhotos)
        assertEquals(1, rig.tree.lists.count { it == inner }, "the inner folder was walked twice")
        assertTrue(other in rig.tree.lists)
    }

    // --- the walker's decision and what is opened ------------------------------------------------

    @Test
    fun `opens no unchanged file and each changed file once`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg"); rig.photo(root, "b.jpg")
        rig.check()
        rig.forgetCalls()
        rig.tree.change(root.resolve("b.jpg"), Content.withDetails("photo-b-edited"), 5000)
        rig.check()
        assertEquals(listOf(root.resolve("b.jpg")), rig.tree.reads.toList())
    }

    @Test
    fun `a new file appears as a new photo`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        rig.photo(root, "b.jpg")
        val result = rig.check()
        assertEquals(1, result.newPhotos)
        assertEquals(Presence.PRESENT, rig.row(root, "b.jpg").presence)
    }

    // --- identity ---------------------------------------------------------------------------------

    @Test
    fun `an edited file whose date and camera match keeps its ID and gets its new details`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg", Content.withDetails("before", make = "Canon", model = "EOS"))
        rig.check()
        val id = rig.row(root, "a.jpg").id
        rig.tree.change(root.resolve("a.jpg"), Content.withDetails("after, turned", make = "Canon", model = "EOS"), 5000)
        val result = rig.check()
        assertEquals(id, rig.row(root, "a.jpg").id)
        assertEquals(5000, rig.row(root, "a.jpg").record.fingerprint.modifiedAtMillis)
        assertEquals(0, result.newPhotos)
        assertEquals(0, result.replaced)
    }

    @Test
    fun `a changed file whose date taken differs is a new photo and the old row is gone`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg", Content.withDetails("before", date = "2020-01-01T10:00"))
        rig.check()
        val oldId = rig.row(root, "a.jpg").id
        rig.tree.change(root.resolve("a.jpg"), Content.withDetails("another", date = "2021-03-04T10:00"), 5000)
        val result = rig.check()
        val newRow = rig.row(root, "a.jpg")
        assertNotEquals(oldId, newRow.id)
        assertNull(rig.catalog.rowById(oldId))
        assertEquals(1, result.replaced)
        assertEquals(1, result.newPhotos)
        assertTrue(rig.catalog.changeSets.any { oldId in it.photosReplaced && it.photosAdded.any { added -> added.id == newRow.id } })
    }

    @Test
    fun `a changed file from another camera is a new photo`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg", Content.withDetails("before", make = "Canon"))
        rig.check()
        val oldId = rig.row(root, "a.jpg").id
        rig.tree.change(root.resolve("a.jpg"), Content.withDetails("after", make = "Nikon"), 5000)
        rig.check()
        assertNotEquals(oldId, rig.row(root, "a.jpg").id)
    }

    @Test
    fun `an undated changed file becomes a new photo`() = runTest {
        val rig = rig()
        rig.photo(root, "shot.png", Content.withDetails("before", date = null))
        rig.check()
        val oldId = rig.row(root, "shot.png").id
        rig.tree.change(root.resolve("shot.png"), Content.withDetails("after", date = null), 5000)
        rig.check()
        assertNotEquals(oldId, rig.row(root, "shot.png").id)
    }

    @Test
    fun `an unchanged undated file stays the same photo`() = runTest {
        val rig = rig()
        rig.photo(root, "shot.png", Content.withDetails("only", date = null))
        rig.check()
        val id = rig.row(root, "shot.png").id
        rig.forgetCalls()
        rig.check()
        assertEquals(id, rig.row(root, "shot.png").id)
        assertEquals(emptyList(), rig.tree.reads.toList())
    }

    // --- presence ---------------------------------------------------------------------------------

    @Test
    fun `a deleted file's row becomes missing and keeps its ID`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg"); rig.photo(root, "b.jpg")
        rig.check()
        val id = rig.row(root, "b.jpg").id
        rig.tree.remove(root.resolve("b.jpg"))
        val result = rig.check()
        assertEquals(Presence.MISSING, rig.row(root, "b.jpg").presence)
        assertEquals(id, rig.row(root, "b.jpg").id)
        assertEquals(Presence.PRESENT, rig.row(root, "a.jpg").presence)
        assertEquals(1, result.madeMissing)
        assertTrue(rig.catalog.changeSets.any { it.photosMadeMissing == listOf(id) })
    }

    @Test
    fun `a file put back unchanged returns with its ID and is read once to remake its preview`() = runTest {
        val rig = rig()
        val content = Content.withDetails("kept")
        rig.photo(root, "a.jpg", content)
        rig.check()
        val id = rig.row(root, "a.jpg").id
        rig.tree.remove(root.resolve("a.jpg"))
        rig.check()
        rig.photo(root, "a.jpg", content)
        rig.forgetCalls()
        val result = rig.check()
        assertEquals(id, rig.row(root, "a.jpg").id)
        assertEquals(Presence.PRESENT, rig.row(root, "a.jpg").presence)
        assertEquals(listOf(root.resolve("a.jpg")), rig.tree.reads.toList())
        assertEquals(0, result.newPhotos)
        assertTrue(rig.catalog.changeSets.any { change -> change.photosReturned.any { it.id == id } })
    }

    @Test
    fun `a file put back changed with the same date and camera returns as the same photo`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg", Content.withDetails("first"))
        rig.check()
        val id = rig.row(root, "a.jpg").id
        rig.tree.remove(root.resolve("a.jpg"))
        rig.check()
        rig.tree.file(root.resolve("a.jpg"), Content.withDetails("first, edited elsewhere"), 7000)
        rig.check()
        assertEquals(id, rig.row(root, "a.jpg").id)
        assertEquals(Presence.PRESENT, rig.row(root, "a.jpg").presence)
    }

    @Test
    fun `a moved file is a new photo at its new place and the old one is missing`() = runTest {
        val rig = rig()
        val sub = rig.tree.dir(root.resolve("sub"))
        val content = Content.withDetails("moving")
        rig.photo(root, "a.jpg", content)
        rig.check()
        val oldId = rig.row(root, "a.jpg").id
        rig.tree.remove(root.resolve("a.jpg"))
        rig.photo(sub, "a.jpg", content)
        val result = rig.check()
        assertEquals(Presence.MISSING, rig.row(root, "a.jpg").presence)
        assertNotEquals(oldId, rig.row(sub, "a.jpg").id)
        assertEquals(1, result.newPhotos)
    }

    @Test
    fun `a folder that was deleted has its photos marked missing`() = runTest {
        val rig = rig()
        val sub = rig.tree.dir(root.resolve("sub"))
        rig.photo(sub, "a.jpg"); rig.photo(root, "b.jpg")
        rig.check()
        rig.tree.remove(sub)
        rig.check()
        assertEquals(Presence.MISSING, rig.row(sub, "a.jpg").presence)
        assertEquals(Presence.PRESENT, rig.row(root, "b.jpg").presence)
    }

    @Test
    fun `a folder below the root that became hidden has its photos marked missing`() = runTest {
        val rig = rig()
        val sub = rig.tree.dir(root.resolve("sub"))
        rig.photo(sub, "a.jpg")
        rig.check()
        rig.tree.hidden(sub)
        rig.check()
        assertEquals(Presence.MISSING, rig.row(sub, "a.jpg").presence)
    }

    @Test
    fun `a file that became stored only online is missing without being opened and comes back as the same photo`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        val id = rig.row(root, "a.jpg").id
        rig.tree.onlineOnly(root.resolve("a.jpg"))
        rig.forgetCalls()
        rig.check()
        assertEquals(Presence.MISSING, rig.row(root, "a.jpg").presence)
        assertEquals(emptyList(), rig.tree.reads.toList())
        assertEquals(emptyList(), rig.skipped())
        // Back on this computer, unchanged.
        rig.photo(root, "a.jpg")
        rig.check()
        assertEquals(id, rig.row(root, "a.jpg").id)
        assertEquals(Presence.PRESENT, rig.row(root, "a.jpg").presence)
    }

    @Test
    fun `a folder that became stored only online is not listed, its photos are missing, and they come back as the same photos`() = runTest {
        val rig = rig()
        val sub = rig.tree.dir(root.resolve("sub"))
        rig.photo(sub, "a.jpg")
        rig.check()
        val id = rig.row(sub, "a.jpg").id
        rig.tree.onlineOnly(sub)
        rig.forgetCalls()
        rig.check()
        assertEquals(Presence.MISSING, rig.row(sub, "a.jpg").presence)
        assertEquals(emptyList(), rig.tree.reads.toList())
        assertEquals(emptyList(), rig.skipped())
        rig.tree.dir(sub)
        rig.check()
        assertEquals(id, rig.row(sub, "a.jpg").id)
        assertEquals(Presence.PRESENT, rig.row(sub, "a.jpg").presence)
    }

    @Test
    fun `a tracked folder that became stored only online has its photos marked missing`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        rig.tree.onlineOnly(root)
        rig.check()
        assertEquals(Presence.MISSING, rig.row(root, "a.jpg").presence)
    }

    @Test
    fun `a read that finds the file gone makes the row missing, not a skipped item`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        rig.tree.change(root.resolve("a.jpg"), Content.withDetails("changed"), 5000)
        // Gone between the listing and the read.
        rig.tree.onRead = { if (it == root.resolve("a.jpg")) rig.tree.remove(it) }
        rig.check()
        assertEquals(Presence.MISSING, rig.row(root, "a.jpg").presence)
        assertEquals(emptyList(), rig.skipped())
    }

    @Test
    fun `an unreachable tracked folder is left exactly as it was`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        rig.drives.answer = { null }
        val result = rig.check()
        assertEquals(listOf(one), result.unreachable)
        assertEquals(Presence.PRESENT, rig.row(root, "a.jpg").presence)
        assertEquals(1, rig.catalog.missingWrites.size, "only the first check marked anything")
    }

    @Test
    fun `a tracked folder that goes during the check has nothing marked missing`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg"); rig.photo(root, "b.jpg")
        rig.check()
        rig.tree.remove(root.resolve("b.jpg"))
        // The drive is pulled once the walk has listed the root.
        rig.tree.onList = { if (it == root) rig.drives.answer = { null } }
        val result = rig.check()
        assertEquals(listOf(one), result.goneDuringScan)
        assertEquals(Presence.PRESENT, rig.row(root, "b.jpg").presence)
        assertEquals(1, rig.catalog.missingWrites.size)
    }

    @Test
    fun `the covered rule stops at folder boundaries`() = runTest {
        val rig = rig()
        val pics = rig.tree.dir(base.resolve("PICS"))
        val picsOld = rig.tree.dir(base.resolve("PICSOLD"))
        rig.track(TrackedFolderId(2), pics)
        rig.track(TrackedFolderId(3), picsOld)
        rig.photo(pics, "a.jpg"); rig.photo(picsOld, "b.jpg")
        rig.check()
        rig.tree.remove(picsOld.resolve("b.jpg"))
        // Only PICS is checked: the row in PICSOLD is not under it.
        rig.scanner.reconcile(ScanScope(listOf(ScanRoot(pics, drive, TrackedFolderId(2)))), LockProgress { _, _ -> })
        assertEquals(Presence.PRESENT, rig.row(picsOld, "b.jpg").presence)
    }

    @Test
    fun `a tracked folder inside a hidden folder of another keeps its photos through checks of the outer one, and its own check marks them missing`() = runTest {
        val rig = rig()
        val private = rig.tree.hidden(rig.tree.dir(root.resolve("Private")))
        val wedding = rig.tree.dir(private.resolve("Wedding"))
        rig.track(TrackedFolderId(2), wedding, reachedByOuter = false)
        rig.photo(wedding, "w.jpg")
        rig.photo(root, "a.jpg")
        rig.check()
        val outerOnly = ScanScope(listOf(ScanRoot(root, drive, one)))
        repeat(2) {
            rig.scanner.reconcile(outerOnly, LockProgress { _, _ -> })
            assertEquals(Presence.PRESENT, rig.row(wedding, "w.jpg").presence)
        }
        rig.tree.remove(wedding.resolve("w.jpg"))
        rig.check()
        assertEquals(Presence.MISSING, rig.row(wedding, "w.jpg").presence)
    }

    // --- known files that can't be read now --------------------------------------------------------

    @Test
    fun `a known file that is damaged now keeps its row unchanged and present and is a skipped item`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        val before = rig.row(root, "a.jpg").record
        rig.tree.change(root.resolve("a.jpg"), Content.DAMAGED, 5000)
        rig.check()
        assertEquals(Presence.PRESENT, rig.row(root, "a.jpg").presence)
        assertEquals(before, rig.row(root, "a.jpg").record)
        assertEquals(listOf(skippedFile(root.resolve("a.jpg"), SkipReason.DAMAGED)), rig.skipped())
    }

    @Test
    fun `a known file that can't be opened now keeps its row and is a skipped item`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        rig.tree.change(root.resolve("a.jpg"), Content.withDetails("locked"), 5000)
        rig.tree.cannotRead(root.resolve("a.jpg"))
        rig.check()
        assertEquals(Presence.PRESENT, rig.row(root, "a.jpg").presence)
        assertEquals(1000, rig.row(root, "a.jpg").record.fingerprint.modifiedAtMillis)
        assertEquals(listOf(skippedFile(root.resolve("a.jpg"), SkipReason.NOT_ALLOWED)), rig.skipped())
    }

    @Test
    fun `every known file in a folder that can no longer be listed keeps its row and the folder is one skipped item`() = runTest {
        val rig = rig()
        val sub = rig.tree.dir(root.resolve("sub"))
        val deeper = rig.tree.dir(sub.resolve("deeper"))
        rig.photo(sub, "a.jpg"); rig.photo(deeper, "b.jpg")
        rig.check()
        rig.tree.cannotList(sub)
        rig.check()
        assertEquals(Presence.PRESENT, rig.row(sub, "a.jpg").presence)
        assertEquals(Presence.PRESENT, rig.row(deeper, "b.jpg").presence)
        assertEquals(listOf(SkippedItem(drive, sub.toString(), SkippedKind.FOLDER, SkipReason.NOT_ALLOWED)), rig.skipped())
    }

    @Test
    fun `a tracked folder that can't be listed at all has nothing marked missing`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        rig.tree.cannotList(root)
        rig.check()
        assertEquals(Presence.PRESENT, rig.row(root, "a.jpg").presence)
    }

    @Test
    fun `a known file readable again is judged as a changed file`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        val id = rig.row(root, "a.jpg").id
        rig.tree.change(root.resolve("a.jpg"), Content.DAMAGED, 5000)
        rig.check()
        rig.tree.change(root.resolve("a.jpg"), Content.withDetails("repaired"), 6000)
        rig.check()
        assertEquals(id, rig.row(root, "a.jpg").id)
        assertEquals(6000, rig.row(root, "a.jpg").record.fingerprint.modifiedAtMillis)
        assertEquals(emptyList(), rig.skipped())
    }

    @Test
    fun `a missing photo whose file is back but damaged stays missing and is a skipped item`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        rig.tree.remove(root.resolve("a.jpg"))
        rig.check()
        rig.tree.file(root.resolve("a.jpg"), Content.DAMAGED, 9000)
        rig.check()
        assertEquals(Presence.MISSING, rig.row(root, "a.jpg").presence)
        assertEquals(listOf(skippedFile(root.resolve("a.jpg"), SkipReason.DAMAGED)), rig.skipped())
    }

    // --- finishing work a stopped first scan left ----------------------------------------------------

    /** Starts the first scan as a job a hook can cancel at an exact moment, then waits for it. */
    private suspend fun TestScope.firstScanCut(rig: Rig, hook: (Job) -> Unit) {
        val job = launch(start = CoroutineStart.LAZY) { rig.scanner.run(LockJob.FirstScan(listOf(one)), LockProgress { _, _ -> }) }
        hook(job)
        job.start()
        job.join()
    }

    private fun fivePhotos(rig: Rig) = listOf("a", "b", "c", "d", "e").forEach { rig.photo(root, "$it.jpg") }

    private fun assertOneRowAndOnePreviewEach(rig: Rig) {
        assertEquals(5, rig.catalog.allRows().size)
        rig.catalog.allRows().forEach { row ->
            assertEquals(row.record.fingerprint, rig.previews.byId[row.id]?.fingerprint, "no current preview for ${row.name}")
        }
        assertEquals(5, rig.previews.byId.size)
    }

    @Test
    fun `a first scan closed before a batch's catalog write is finished by the startup check`() = runTest {
        val rig = rig(batchSize = 2)
        fivePhotos(rig)
        firstScanCut(rig) { job -> rig.catalog.beforeCommit = { if (it == 2) job.cancel() } }
        rig.catalog.beforeCommit = {}
        val done = rig.catalog.allRows().map { it.name }.toSet()
        rig.forgetCalls()
        rig.check()
        assertOneRowAndOnePreviewEach(rig)
        assertTrue(rig.tree.reads.none { it.fileName.toString() in done }, "a file already done was read again")
    }

    @Test
    fun `a first scan closed between the catalog and preview writes is finished by the startup check`() = runTest {
        val rig = rig(batchSize = 2)
        fivePhotos(rig)
        firstScanCut(rig) { job -> rig.catalog.afterCommit = { if (it == 2) job.cancel() } }
        rig.catalog.afterCommit = {}
        val done = rig.catalog.allRows().filter { it.id in rig.previews.byId }.map { it.name }.toSet()
        rig.forgetCalls()
        rig.check()
        assertOneRowAndOnePreviewEach(rig)
        assertTrue(rig.tree.reads.none { it.fileName.toString() in done }, "a file already done was read again")
    }

    @Test
    fun `a first scan closed after both writes is finished by the startup check`() = runTest {
        val rig = rig(batchSize = 2)
        fivePhotos(rig)
        firstScanCut(rig) { job -> rig.previews.afterCommit = { if (it == 2) job.cancel() } }
        rig.previews.afterCommit = {}
        val done = rig.catalog.allRows().filter { it.id in rig.previews.byId }.map { it.name }.toSet()
        rig.forgetCalls()
        rig.check()
        assertOneRowAndOnePreviewEach(rig)
        assertEquals(4, done.size)
        assertEquals(1, rig.tree.reads.size)
    }

    @Test
    fun `a full disk while marking photos missing stops the check`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg")
        rig.check()
        rig.tree.remove(root.resolve("a.jpg"))
        rig.catalog.diskFullOnMissing = true
        assertEquals(JobResult.DiskFull, rig.scanner.run(LockJob.StartupCheck, LockProgress { _, _ -> }))
        assertEquals(Presence.PRESENT, rig.row(root, "a.jpg").presence)
    }

    @Test
    fun `missing photos keep their rows, so their IDs are the same when they come back`() = runTest {
        val rig = rig()
        rig.photo(root, "a.jpg"); rig.photo(root, "b.jpg")
        rig.check()
        val ids: Map<String, PhotoId> = rig.catalog.allRows().associate { it.name to it.id }
        rig.tree.remove(root.resolve("a.jpg")); rig.tree.remove(root.resolve("b.jpg"))
        rig.check()
        assertEquals(2, rig.catalog.allRows().size)
        rig.photo(root, "a.jpg"); rig.photo(root, "b.jpg")
        rig.check()
        assertEquals(ids, rig.catalog.allRows().associate { it.name to it.id })
        assertTrue(rig.rowOrNull(root, "a.jpg")?.presence == Presence.PRESENT)
    }
}
