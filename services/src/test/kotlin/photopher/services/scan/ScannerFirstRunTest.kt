package photopher.services.scan

import photopher.services.tracking.ReachedByOuter
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import photopher.core.library.TrackedFolder
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.DriveDetails
import photopher.core.ports.LockProgress
import photopher.core.scan.ScanResult
import photopher.core.scan.SkipReason
import photopher.core.scan.SkippedItem
import photopher.core.scan.SkippedKind
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScannerFirstRunTest {
    private val base: Path = Paths.get("").toAbsolutePath().resolve("scanner-test")
    private val root: Path = base.resolve("root")
    private val second: Path = base.resolve("second")
    private val drive = DriveIdentity("test-drive")
    private val one = TrackedFolderId(1)
    private val two = TrackedFolderId(2)
    private val nowMillis = 1_700_000_000_000L

    /** The numbers the lock would have seen, in order. */
    private class Seen {
        val values: MutableList<Pair<Int, Int>> = Collections.synchronizedList(mutableListOf())
        val progress = LockProgress { done, total -> values += done to total }
    }

    private inner class Rig(
        dispatcher: CoroutineDispatcher,
        allowed: AllowedPlaces? = null,
        settings: PipelineSettings = PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1),
    ) {
        val tree = FakeTree(allowed).also { it.dir(root) }
        val catalog = FakeCatalog()
        val previews = FakePreviews()
        val drives = FakeDrives()
        val problems: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val pipeline = ScanPipeline(
            tree, FakeMetadata(), FakeSeeThroughCheck(), FakeDecoder(), FakeThumbnails(), catalog, catalog, previews, emptyList(),
            UpperCaseUtf16PathKeys, dispatchersOf(dispatcher), settings,
        )
        val scanner = Scanner(pipeline, Reachability(tree, drives), catalog, catalog, clockAt(nowMillis), ReachedByOuter(tree)) { problems += it }

        fun scopeOf(vararg roots: Pair<Path, TrackedFolderId>) =
            ScanScope(roots.map { (path, id) -> ScanRoot(path, drive, id) })

        val scope get() = scopeOf(root to one)

        fun photos(folder: Path, vararg names: String) = names.forEach { tree.file(folder.resolve(it), "photo-$it") }

        fun skippedItems(): List<SkippedItem> = catalog.skippedWrites.flatMap { it.items }

        fun track(id: TrackedFolderId, path: Path, reachedByOuter: Boolean = false, on: DriveIdentity = drive) {
            catalog.seedTracked(
                TrackedFolder(id, on, path.toString(), UpperCaseUtf16PathKeys.keyOf(path.toString()), "Folder ${id.value}", reachedByOuter),
            )
        }
    }

    private fun TestScope.rig(allowed: AllowedPlaces? = null) = Rig(StandardTestDispatcher(testScheduler), allowed)

    private fun finished(result: ScanResult) = assertIs<ScanResult.Finished>(result)

    private fun skipped(path: Path, kind: SkippedKind, reason: SkipReason) = SkippedItem(drive, path.toString(), kind, reason)

    // --- what the walk takes and leaves ---------------------------------------------------------

    @Test
    fun `finds photos at any depth in all four formats whatever the extension's case`() = runTest {
        val rig = rig()
        rig.tree.file(root.resolve("a.JPG"))
        rig.tree.dir(root.resolve("sub")); rig.tree.file(root.resolve("sub").resolve("b.Png"))
        rig.tree.dir(root.resolve("sub").resolve("deep")); rig.tree.file(root.resolve("sub").resolve("deep").resolve("c.HEIC"))
        rig.tree.file(root.resolve("d.webp"))
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(4, result.newPhotos)
        assertEquals(4, rig.catalog.allRows().size)
    }

    @Test
    fun `passes by files of other types`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.tree.file(root.resolve("notes.txt")); rig.tree.file(root.resolve("clip.mp4"))
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(1, result.newPhotos)
        assertEquals(emptyList(), rig.skippedItems())
    }

    @Test
    fun `does not enter hidden folders below the root, counts nothing in them and records no skipped item`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        val hidden = rig.tree.hidden(rig.tree.dir(root.resolve(".hidden")))
        rig.photos(hidden, "x.jpg", "y.jpg")
        val seen = Seen()
        val result = finished(rig.scanner.reconcile(rig.scope, seen.progress))
        assertEquals(1, result.newPhotos)
        assertTrue(hidden !in rig.tree.lists)
        assertEquals(emptyList(), rig.skippedItems())
        assertEquals(1, seen.values.last().second)
    }

    @Test
    fun `does not enter system folders below the root, counts nothing in them and records no skipped item`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        val system = rig.tree.system(rig.tree.dir(root.resolve("System Volume")))
        rig.photos(system, "x.jpg")
        val seen = Seen()
        val result = finished(rig.scanner.reconcile(rig.scope, seen.progress))
        assertEquals(1, result.newPhotos)
        assertTrue(system !in rig.tree.lists)
        assertEquals(emptyList(), rig.skippedItems())
        assertEquals(1, seen.values.last().second)
    }

    @Test
    fun `walks a hidden root`() = runTest {
        val rig = rig()
        rig.tree.hidden(root)
        rig.tree.system(root)
        rig.photos(root, "a.jpg")
        assertEquals(1, finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> })).newPhotos)
    }

    @Test
    fun `never opens a file stored only online and does not count it`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg", "cloud.jpg")
        rig.tree.onlineOnly(root.resolve("cloud.jpg"))
        val seen = Seen()
        val result = finished(rig.scanner.reconcile(rig.scope, seen.progress))
        assertEquals(1, result.newPhotos)
        assertTrue(root.resolve("cloud.jpg") !in rig.tree.reads)
        assertEquals(1, seen.values.last().second)
        assertEquals(emptyList(), rig.skippedItems())
    }

    @Test
    fun `never lists a folder stored only online and records no skipped item`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        val cloud = rig.tree.onlineOnly(rig.tree.dir(root.resolve("OneDrive-only")))
        rig.photos(cloud, "x.jpg")
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(1, result.newPhotos)
        assertTrue(cloud !in rig.tree.lists)
        assertEquals(emptyList(), rig.skippedItems())
    }

    @Test
    fun `a root stored only online is not listed and the scan finishes`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.tree.onlineOnly(root)
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(0, result.newPhotos)
        assertEquals(emptyList(), result.unreachable)
        assertEquals(emptyList(), result.goneDuringScan)
        assertEquals(emptyList(), rig.skippedItems())
        assertTrue(root.resolve("a.jpg") !in rig.tree.reads)
    }

    // --- what is skipped and why ----------------------------------------------------------------

    @Test
    fun `records a damaged file as a skipped item and gives it no row`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        val bad = rig.tree.file(root.resolve("bad.jpg"), Content.DAMAGED)
        finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(skipped(bad, SkippedKind.FILE, SkipReason.DAMAGED)), rig.skippedItems())
        assertNull(rig.catalog.rowOf(root.toString(), "bad.jpg"))
        assertNotNull(rig.catalog.rowOf(root.toString(), "a.jpg"))
    }

    @Test
    fun `records a file that does not decode as damaged`() = runTest {
        val rig = rig()
        val odd = rig.tree.file(root.resolve("odd.jpg"), Content.UNDECODABLE)
        finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(skipped(odd, SkippedKind.FILE, SkipReason.DAMAGED)), rig.skippedItems())
        assertNull(rig.catalog.rowOf(root.toString(), "odd.jpg"))
    }

    @Test
    fun `records a folder it may not list as a skipped folder and finds every other photo`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        val locked = rig.tree.dir(root.resolve("locked")); rig.photos(locked, "hidden.jpg")
        val open = rig.tree.dir(root.resolve("open")); rig.photos(open, "b.jpg")
        rig.tree.cannotList(locked)
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(2, result.newPhotos)
        assertEquals(listOf(skipped(locked, SkippedKind.FOLDER, SkipReason.NOT_ALLOWED)), rig.skippedItems())
    }

    @Test
    fun `records a folder whose listing failed as a skipped folder`() = runTest {
        val rig = rig()
        val broken = rig.tree.dir(root.resolve("broken"))
        rig.tree.failList(broken)
        finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(skipped(broken, SkippedKind.FOLDER, SkipReason.NOT_ALLOWED)), rig.skippedItems())
    }

    @Test
    fun `records a file it may not read as a skipped item`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        val locked = rig.tree.file(root.resolve("locked.jpg"))
        rig.tree.cannotRead(locked)
        finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(skipped(locked, SkippedKind.FILE, SkipReason.NOT_ALLOWED)), rig.skippedItems())
        assertNull(rig.catalog.rowOf(root.toString(), "locked.jpg"))
    }

    @Test
    fun `records a file whose read failed as a skipped item when its tracked folder is still there`() = runTest {
        val rig = rig()
        val flaky = rig.tree.file(root.resolve("flaky.jpg"))
        rig.tree.failRead(flaky)
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(skipped(flaky, SkippedKind.FILE, SkipReason.NOT_ALLOWED)), rig.skippedItems())
        assertEquals(emptyList(), result.goneDuringScan)
    }

    @Test
    fun `stops on a tracked folder that is gone when a read fails and records nothing for it`() = runTest {
        val rig = rig()
        rig.photos(root, "b.jpg", "c.jpg")
        val flaky = rig.tree.file(root.resolve("a.jpg"))
        rig.tree.failRead(flaky)
        rig.tree.onRead = { if (it == flaky) rig.tree.remove(root) }
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(one), result.goneDuringScan)
        assertEquals(emptyList(), rig.catalog.skippedWrites.toList())
    }

    @Test
    fun `walks the next tracked folder after one that went away`() = runTest {
        val rig = rig()
        val flaky = rig.tree.file(root.resolve("a.jpg"))
        rig.tree.failRead(flaky)
        rig.tree.onRead = { if (it == flaky) rig.tree.remove(root) }
        rig.tree.dir(second); rig.photos(second, "x.jpg")
        val result = finished(rig.scanner.reconcile(rig.scopeOf(root to one, second to two), LockProgress { _, _ -> }))
        assertEquals(listOf(one), result.goneDuringScan)
        assertEquals(1, result.newPhotos)
        assertNotNull(rig.catalog.rowOf(second.toString(), "x.jpg"))
    }

    @Test
    fun `a tracked folder that goes away just before it is listed is named as gone`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.tree.onList = { if (it == root) rig.tree.remove(root) }
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(one), result.goneDuringScan)
        assertEquals(emptyList(), rig.catalog.skippedWrites.toList())
    }

    @Test
    fun `a file gone at read time gets no row and is not a skipped item`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        val vanishing = rig.tree.file(root.resolve("vanishing.jpg"))
        rig.tree.onRead = { if (it == vanishing) rig.tree.remove(vanishing) }
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(1, result.newPhotos)
        assertNull(rig.catalog.rowOf(root.toString(), "vanishing.jpg"))
        assertEquals(emptyList(), rig.skippedItems())
    }

    @Test
    fun `replaces a tracked folder's skipped items in one write when its walk finishes`() = runTest {
        val rig = rig()
        val bad = rig.tree.file(root.resolve("bad.jpg"), Content.DAMAGED)
        val locked = rig.tree.dir(root.resolve("locked"))
        rig.tree.cannotList(locked)
        finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        val write = rig.catalog.skippedWrites.single()
        assertEquals(drive, write.drive)
        assertEquals(root.toString(), write.under)
        assertEquals(nowMillis, write.foundAtMillis)
        assertEquals(
            setOf(skipped(bad, SkippedKind.FILE, SkipReason.DAMAGED), skipped(locked, SkippedKind.FOLDER, SkipReason.NOT_ALLOWED)),
            write.items.toSet(),
        )
    }

    @Test
    fun `the skipped items written leave out the places of tracked folders inside it that its walk does not reach`() = runTest {
        val rig = rig()
        rig.track(one, root)
        rig.track(two, rig.tree.hidden(rig.tree.dir(root.resolve("alone"))), reachedByOuter = false)
        rig.track(TrackedFolderId(3), rig.tree.dir(root.resolve("reached")), reachedByOuter = true)
        rig.track(TrackedFolderId(4), root.resolve("otherdrive"), reachedByOuter = false, on = DriveIdentity("other-drive"))
        rig.track(TrackedFolderId(5), base.resolve("elsewhere"), reachedByOuter = false)
        finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(root.resolve("alone").toString()), rig.catalog.skippedWrites.single().except)
    }

    @Test
    fun `a scan cancelled part-way writes no skipped items`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg", "b.jpg", "c.jpg")
        rig.tree.file(root.resolve("bad.jpg"), Content.DAMAGED)
        val job = launch(start = CoroutineStart.LAZY) { rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }) }
        rig.tree.onRead = { job.cancel() }
        job.start()
        job.join()
        assertEquals(emptyList(), rig.catalog.skippedWrites.toList())
    }

    // --- tracked folders that can't be reached -------------------------------------------------

    @Test
    fun `a tracked folder unreachable at the start is not walked, writes nothing and is named in the result`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.drives.answer = { null }
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(one), result.unreachable)
        assertEquals(emptyList(), rig.tree.lists.toList())
        assertEquals(emptyList(), rig.catalog.skippedWrites.toList())
        assertEquals(0, rig.catalog.allRows().size)
    }

    @Test
    fun `a tracked folder that becomes unreachable before its skipped items are written gets none written`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        val asked = AtomicInteger()
        rig.drives.answer = { if (asked.getAndIncrement() == 0) DriveDetails(drive, null) else null }
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(one), result.goneDuringScan)
        assertEquals(emptyList(), result.unreachable)
        assertEquals(emptyList(), rig.catalog.skippedWrites.toList())
    }

    @Test
    fun `the job still finishes when a tracked folder is unreachable`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.track(one, root)
        rig.track(two, base.resolve("gone"))
        val result = rig.scanner.run(LockJob.FirstScan(listOf(one, two)), LockProgress { _, _ -> })
        val done = assertIs<JobResult.Done>(result)
        assertEquals(listOf(two), done.result.unreachable)
        assertEquals(1, done.result.newPhotos)
    }

    // --- refusals ------------------------------------------------------------------------------

    @Test
    fun `a refused listing becomes a skipped folder and the walk goes on`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        val refused = rig.tree.dir(root.resolve("refused")); rig.photos(refused, "x.jpg")
        val open = rig.tree.dir(root.resolve("open")); rig.photos(open, "b.jpg")
        rig.tree.refuseList(refused)
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(2, result.newPhotos)
        assertEquals(listOf(skipped(refused, SkippedKind.FOLDER, SkipReason.NOT_ALLOWED)), rig.skippedItems())
    }

    @Test
    fun `a refused listing is reported once for its tracked folder`() = runTest {
        val rig = rig()
        rig.tree.refuseList(rig.tree.dir(root.resolve("refused")))
        finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        val report = rig.problems.single()
        assertTrue(root.toString() in report, report)
    }

    @Test
    fun `a refused read becomes a skipped item and the problem is reported`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        val refused = rig.tree.file(root.resolve("refused.jpg"))
        rig.tree.refuseRead(refused)
        finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(skipped(refused, SkippedKind.FILE, SkipReason.NOT_ALLOWED)), rig.skippedItems())
        val report = rig.problems.single()
        assertTrue(root.toString() in report, report)
        assertTrue("1" in report, report)
    }

    @Test
    fun `a scan of tracked folders through the guard meets no refusal`() = runTest {
        val rig = rig(allowed = AllowedPlaces { it.startsWith(root) })
        rig.photos(root, "a.jpg", "b.jpg")
        val sub = rig.tree.dir(root.resolve("sub")); rig.photos(sub, "c.jpg")
        rig.tree.dir(sub.resolve("deep")); rig.photos(sub.resolve("deep"), "d.jpg")
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(4, result.newPhotos)
        assertEquals(emptyList(), rig.problems.toList())
        assertEquals(emptyList(), rig.skippedItems())
    }

    // --- what is written -----------------------------------------------------------------------

    @Test
    fun `writes the rows of images with a camera recorded as photos`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg", "b.jpg")
        finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(listOf(Verdict.PHOTO, Verdict.PHOTO), rig.catalog.allRows().map { it.record.autoVerdict })
    }

    @Test
    fun `writes each batch with the tracked folder as the start of its folder chain`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.tree.dir(root.resolve("sub")); rig.photos(root.resolve("sub"), "b.jpg")
        rig.tree.dir(second); rig.photos(second, "x.jpg")
        finished(rig.scanner.reconcile(rig.scopeOf(root to one, second to two), LockProgress { _, _ -> }))
        assertEquals(setOf(root.toString(), second.toString()), rig.catalog.chains.toSet())
        rig.catalog.batches.zip(rig.catalog.chains).forEach { (items, chainFrom) ->
            assertTrue(items.all { it.location.folderPath.startsWith(chainFrom) }, "$chainFrom does not hold ${items.map { it.location }}")
        }
    }

    // --- progress ------------------------------------------------------------------------------

    @Test
    fun `the total only grows and the done count never passes it, across every tracked folder`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg", "b.jpg", "c.jpg")
        rig.tree.dir(second); rig.photos(second, "x.jpg", "y.jpg")
        val seen = Seen()
        finished(rig.scanner.reconcile(rig.scopeOf(root to one, second to two), seen.progress))
        val values = seen.values.toList()
        assertTrue(values.isNotEmpty())
        assertTrue(values.all { (done, total) -> done <= total }, "done passed total in $values")
        assertTrue(values.zipWithNext().all { (before, after) -> after.first >= before.first && after.second >= before.second }, "went down in $values")
    }

    @Test
    fun `done equals the total when every tracked folder finished`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg", "b.jpg", "c.jpg")
        rig.tree.file(root.resolve("bad.jpg"), Content.DAMAGED)
        rig.tree.dir(second); rig.photos(second, "x.jpg", "y.jpg")
        val seen = Seen()
        finished(rig.scanner.reconcile(rig.scopeOf(root to one, second to two), seen.progress))
        assertEquals(6 to 6, seen.values.last())
    }

    @Test
    fun `progress reaches the lock through the monotonic merge`() = runTest {
        val rig = rig()
        val pipeline = mockk<ScanPipeline>()
        coEvery { pipeline.run(any(), any(), any()) } coAnswers {
            val sink = thirdArg<ProgressSink>()
            // Two snapshots that reach the sink the wrong way round: "5 of 10" and then "3 of 8".
            sink.update(PipelineProgress(found = 10, unchanged = 5, processed = 0, written = 0))
            sink.update(PipelineProgress(found = 8, unchanged = 3, processed = 0, written = 0))
            PipelineResult.Finished(emptySummary())
        }
        val scanner = Scanner(pipeline, Reachability(rig.tree, rig.drives), rig.catalog, rig.catalog, clockAt(nowMillis), ReachedByOuter(rig.tree))
        val seen = Seen()
        finished(scanner.reconcile(rig.scope, seen.progress))
        assertEquals(5 to 10, seen.values.last())
    }

    @Test
    fun `a tracked folder that went away part-way leaves done short of the total and the job still finishes`() = runTest {
        val rig = rig()
        val flaky = rig.tree.file(root.resolve("a.jpg"))
        rig.photos(root, "b.jpg", "c.jpg")
        rig.tree.failRead(flaky)
        rig.tree.onRead = { if (it == flaky) rig.tree.remove(root) }
        rig.track(one, root)
        val seen = Seen()
        val result = rig.scanner.run(LockJob.FirstScan(listOf(one)), seen.progress)
        val done = assertIs<JobResult.Done>(result)
        assertEquals(listOf(one), done.result.goneDuringScan)
        val (doneCount, total) = seen.values.last()
        assertTrue(doneCount < total, "done $doneCount should be short of $total")
    }

    // --- stopping for a full disk --------------------------------------------------------------

    @Test
    fun `a full disk stops the scan and walks no further tracked folder`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.tree.dir(second); rig.photos(second, "x.jpg")
        rig.catalog.diskFull = true
        val result = rig.scanner.reconcile(rig.scopeOf(root to one, second to two), LockProgress { _, _ -> })
        assertEquals(ScanResult.StoppedDiskFull, result)
        assertTrue(second !in rig.tree.lists)
        assertEquals(emptyList(), rig.catalog.skippedWrites.toList())
    }

    @Test
    fun `a full disk on the skipped items write stops the scan`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.tree.dir(second); rig.photos(second, "x.jpg")
        rig.catalog.diskFullOnSkippedItems = true
        val result = rig.scanner.reconcile(rig.scopeOf(root to one, second to two), LockProgress { _, _ -> })
        assertEquals(ScanResult.StoppedDiskFull, result)
        assertTrue(second !in rig.tree.lists)
    }

    @Test
    fun `a full disk ends a job as a full disk`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.track(one, root)
        rig.catalog.diskFull = true
        assertEquals(JobResult.DiskFull, rig.scanner.run(LockJob.FirstScan(listOf(one)), LockProgress { _, _ -> }))
    }

    // --- jobs ----------------------------------------------------------------------------------

    @Test
    fun `the first scan job is resolved to its tracked folders in the job's order`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.tree.dir(second); rig.photos(second, "x.jpg")
        rig.track(one, root)
        rig.track(two, second)
        rig.scanner.run(LockJob.FirstScan(listOf(two, one)), LockProgress { _, _ -> })
        val lists = rig.tree.lists.toList()
        assertTrue(lists.indexOf(second) in 0 until lists.indexOf(root), "listed in $lists")
    }

    @Test
    fun `an unknown tracked folder in the job is left out`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        rig.track(one, root)
        val result = rig.scanner.run(LockJob.FirstScan(listOf(one, TrackedFolderId(99))), LockProgress { _, _ -> })
        assertEquals(1, assertIs<JobResult.Done>(result).result.newPhotos)
    }

    @Test
    fun `a scanner takes first scan, startup check and folder added jobs`() = runTest {
        assertEquals(
            setOf(photopher.core.work.LockKind.FIRST_SCAN, photopher.core.work.LockKind.STARTUP_CHECK, photopher.core.work.LockKind.FOLDER_ADDED),
            rig().scanner.kinds,
        )
    }

    // --- the result ----------------------------------------------------------------------------

    @Test
    fun `counts new photos and skipped items in the result`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg", "b.jpg")
        rig.tree.file(root.resolve("bad.jpg"), Content.DAMAGED)
        val result = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(2, result.newPhotos)
        assertEquals(1, result.skippedItems)
    }

    @Test
    fun `a new file found damaged is not counted as a new photo`() = runTest {
        val rig = rig()
        rig.tree.file(root.resolve("bad.jpg"), Content.DAMAGED)
        assertEquals(0, finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> })).newPhotos)
    }

    @Test
    fun `a file already in the catalog is not counted as a new photo`() = runTest {
        val rig = rig()
        rig.photos(root, "a.jpg")
        assertEquals(1, finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> })).newPhotos)
        rig.tree.change(root.resolve("a.jpg"), "photo-a-changed-longer", 2000)
        val again = finished(rig.scanner.reconcile(rig.scope, LockProgress { _, _ -> }))
        assertEquals(0, again.newPhotos)
        assertEquals(1, rig.catalog.allRows().size)
    }

    private fun emptySummary() = PipelineSummary(
        WalkSummary(0, 0, 0, 0, 0, 0, emptyMap()),
        ProcessSummary(0, emptyMap(), emptyMap(), 0, 0, 0),
        rowsWritten = 0, previewsWritten = 0, batches = 0,
    )
}
