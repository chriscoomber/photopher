package photopher.services.scan

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import photopher.core.concurrency.AppDispatchers
import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.place.locationKeyOf
import photopher.core.ports.AnalysisResult
import photopher.core.ports.DecodeRoute
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class ScanPipelineTest {
    private val root: Path = Paths.get("").toAbsolutePath().resolve("scan-test-root")
    private val drive = DriveIdentity("test-drive")
    private val scope = ScanScope(listOf(ScanRoot(root, drive, TrackedFolderId(1))))

    /** Everything a pipeline needs, with fakes. */
    private inner class Rig(
        val dispatchers: AppDispatchers,
        val settings: PipelineSettings = PipelineSettings(previewEdgePx = 240, readers = 2, processors = 2, batchSize = 256),
        val analyzers: List<FakeAnalyzer> = emptyList(),
    ) {
        val tree = FakeTree().also { it.dir(root) }
        val metadata = FakeMetadata()
        val decoder = FakeDecoder()
        val thumbnails = FakeThumbnails()
        val catalog = FakeCatalog()
        val previews = FakePreviews()
        val pipeline get() = ScanPipeline(
            tree, metadata, FakeSeeThroughCheck(), decoder, thumbnails, catalog, catalog, previews, analyzers, UpperCaseUtf16PathKeys, dispatchers, settings,
        )

        fun photos(vararg names: String) = names.forEach { tree.file(root.resolve(it), "photo-$it") }
    }

    private fun TestScope.rig(
        settings: PipelineSettings = PipelineSettings(previewEdgePx = 240, readers = 2, processors = 2),
        analyzers: List<FakeAnalyzer> = emptyList(),
    ): Rig {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return Rig(dispatchersOf(dispatcher), settings, analyzers)
    }

    private fun finished(result: PipelineResult) = assertIs<PipelineResult.Finished>(result).summary

    @Test
    fun `new files go through every stage and each is read once`() = runTest {
        val rig = rig()
        rig.photos("a.jpg", "b.jpg", "c.png")
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(3, summary.process.processed)
        assertEquals(3, summary.rowsWritten)
        assertEquals(3, summary.previewsWritten)
        assertEquals(rig.tree.reads.size, rig.tree.reads.toSet().size)
        assertEquals(3, rig.tree.reads.size)
        assertEquals(3, rig.catalog.allRows().size)
        assertEquals(3, rig.previews.byId.size)
    }

    @Test
    fun `files whose fingerprint is unchanged and whose preview is there are never read`() = runTest {
        val rig = rig()
        rig.photos("a.jpg", "b.jpg")
        rig.pipeline.run(scope)
        rig.tree.reads.clear()
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(emptyList(), rig.tree.reads.toList())
        assertEquals(2, summary.walk.unchanged)
        assertEquals(0, summary.process.processed)
    }

    @Test
    fun `a file with an unchanged fingerprint but no preview is read once and gets a preview for its fingerprint`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        rig.pipeline.run(scope)
        rig.previews.byId.clear()
        rig.tree.reads.clear()
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(1, rig.tree.reads.size)
        assertEquals(1, summary.walk.pending[PendingReason.NO_PREVIEW])
        val preview = rig.previews.byId.values.single()
        assertEquals("photo-a.jpg".length.toLong(), preview.fingerprint.sizeBytes)
        assertEquals(1000, preview.fingerprint.modifiedAtMillis)
    }

    @Test
    fun `a file whose preview was made for another fingerprint is read once and gets a preview for its current fingerprint`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        rig.pipeline.run(scope)
        val id = rig.catalog.allRows().single().id
        rig.previews.byId[id] = rig.previews.byId.getValue(id).copy(fingerprint = Fingerprint(1, 1))
        rig.tree.reads.clear()
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(1, rig.tree.reads.size)
        assertEquals(1, summary.walk.pending[PendingReason.STALE_PREVIEW])
        assertEquals(Fingerprint("photo-a.jpg".length.toLong(), 1000), rig.previews.byId.getValue(id).fingerprint)
    }

    @Test
    fun `a changed file is read once and its row is updated in place under the same ID`() = runTest {
        val rig = rig()
        rig.photos("a.jpg", "b.jpg")
        rig.pipeline.run(scope)
        val before = rig.catalog.allRows().associate { it.name to it.id }
        rig.tree.change(root.resolve("a.jpg"), "photo-a-changed-longer", 2000)
        rig.tree.reads.clear()
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(listOf(root.resolve("a.jpg")), rig.tree.reads.toList())
        assertEquals(1, summary.walk.pending[PendingReason.CHANGED])
        assertEquals(before, rig.catalog.allRows().associate { it.name to it.id })
        assertEquals(2000, rig.catalog.rowOf(root.toString(), "a.jpg")!!.record.fingerprint.modifiedAtMillis)
    }

    @Test
    fun `a link entry is never entered or read`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        rig.tree.link(root.resolve("shortcut"))
        rig.tree.link(root.resolve("link.jpg"))
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(2, summary.walk.linksPassed)
        assertEquals(listOf(root.resolve("a.jpg")), rig.tree.reads.toList())
        assertTrue(root.resolve("shortcut") !in rig.tree.lists)
    }

    @Test
    fun `every file below the root is found, folder by folder, depth first`() = runTest {
        val rig = rig()
        rig.photos("top.jpg")
        rig.tree.dir(root.resolve("a")); rig.tree.dir(root.resolve("a").resolve("deep")); rig.tree.dir(root.resolve("b"))
        rig.tree.file(root.resolve("a").resolve("one.jpg")); rig.tree.file(root.resolve("a").resolve("deep").resolve("two.jpg"))
        rig.tree.file(root.resolve("b").resolve("three.jpg"))
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(4, summary.walk.found)
        assertEquals(4, summary.walk.foldersListed)
        assertEquals(listOf(root, root.resolve("a"), root.resolve("a").resolve("deep"), root.resolve("b")), rig.tree.lists.toList())
    }

    @Test
    fun `files with other extensions are passed by and counted`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        rig.tree.file(root.resolve("notes.txt")); rig.tree.file(root.resolve("clip.mp4"))
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(2, summary.walk.otherFilesPassed)
        assertEquals(1, summary.walk.found)
    }

    @Test
    fun `a folder that cannot be listed is counted and the walk goes on`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        val locked = rig.tree.dir(root.resolve("locked")); rig.tree.file(locked.resolve("hidden.jpg"))
        rig.tree.dir(root.resolve("open")); rig.tree.file(root.resolve("open").resolve("b.jpg"))
        rig.tree.cannotList(locked)
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(1, summary.walk.foldersNotListed)
        assertEquals(2, summary.walk.found)
    }

    @Test
    fun `a root that cannot be listed is counted and the next root is walked`() = runTest {
        val rig = rig()
        val second = rig.tree.dir(root.resolve("second")); rig.tree.file(second.resolve("x.jpg"))
        val missing = root.resolve("missing")
        val summary = finished(rig.pipeline.run(ScanScope(listOf(ScanRoot(missing, drive, TrackedFolderId(1)), ScanRoot(second, drive, TrackedFolderId(2))))))
        assertEquals(1, summary.walk.foldersNotListed)
        assertEquals(1, summary.walk.found)
    }

    @Test
    fun `a root that is gone counts as not listed even when the root check finds it reachable`() = runTest {
        val rig = rig()
        val summary = finished(rig.pipeline.run(ScanScope(listOf(ScanRoot(root.resolve("gone"), drive, TrackedFolderId(1)))), rootCheck = { true }))
        assertEquals(1, summary.walk.foldersNotListed)
    }

    @Test
    fun `a root that is gone counts as not listed when the root check finds it unreachable`() = runTest {
        val rig = rig()
        val summary = finished(rig.pipeline.run(ScanScope(listOf(ScanRoot(root.resolve("gone"), drive, TrackedFolderId(1)))), rootCheck = { false }))
        assertEquals(1, summary.walk.foldersNotListed)
    }

    @Test
    fun `a root stored only online counts as not listed`() = runTest {
        val rig = rig()
        rig.tree.onlineOnly(root)
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(1, summary.walk.foldersNotListed)
    }

    @Test
    fun `every folder that is not listed is counted whatever the reason`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        val denied = rig.tree.dir(root.resolve("denied"))
        val broken = rig.tree.dir(root.resolve("broken"))
        val refused = rig.tree.dir(root.resolve("refused"))
        rig.tree.cannotList(denied); rig.tree.failList(broken); rig.tree.refuseList(refused)
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(3, summary.walk.foldersNotListed)
    }

    @Test
    fun `hidden, system and online only folders below the root are not counted as not listed`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        rig.tree.hidden(rig.tree.dir(root.resolve("hidden")))
        rig.tree.system(rig.tree.dir(root.resolve("system")))
        rig.tree.onlineOnly(rig.tree.dir(root.resolve("cloud")))
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(0, summary.walk.foldersNotListed)
    }

    @Test
    fun `a file found damaged is dropped and still decided`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        rig.tree.file(root.resolve("bad.jpg"), Content.DAMAGED)
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(1, summary.dropped)
        assertEquals(1, summary.rowsWritten)
        assertEquals(2, summary.decided)
        assertEquals(summary.walk.found, summary.decided)
    }

    @Test
    fun `unchanged files, written rows and dropped files add up to the files decided`() = runTest {
        val rig = rig()
        rig.photos("a.jpg", "b.jpg")
        finished(rig.pipeline.run(scope))
        rig.photos("c.jpg")
        rig.tree.file(root.resolve("bad.jpg"), Content.DAMAGED)
        val seen = mutableListOf<PipelineProgress>()
        val summary = finished(rig.pipeline.run(scope, progress = { synchronized(seen) { seen += it } }))
        assertEquals(2, summary.walk.unchanged)
        assertEquals(1, summary.rowsWritten)
        assertEquals(1, summary.dropped)
        assertEquals(4, summary.decided)
        assertEquals(summary.decided, seen.last().decided)
    }

    @Test
    fun `a file that went before it was read is dropped and still decided`() = runTest {
        val rig = rig()
        val vanishing = rig.tree.file(root.resolve("vanishing.jpg"))
        rig.photos("a.jpg")
        rig.tree.onRead = { if (it == vanishing) rig.tree.remove(vanishing) }
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(1, summary.dropped)
        assertEquals(summary.walk.found, summary.decided)
    }

    @Test
    fun `the walker asks the catalog and the preview store once per folder`() = runTest {
        val rig = rig()
        rig.photos("a.jpg", "b.jpg")
        rig.tree.dir(root.resolve("sub")); rig.tree.file(root.resolve("sub").resolve("c.jpg"))
        rig.pipeline.run(scope)
        rig.catalog.queriedFolders.clear(); rig.previews.queries.clear()
        rig.pipeline.run(scope)
        assertEquals(listOf(root.toString(), root.resolve("sub").toString()).sorted(), rig.catalog.queriedFolders.sorted())
        assertEquals(2, rig.previews.queries.size)
    }

    @Test
    fun `when processors are slow, readers wait and the files whose bytes are held never exceed the bound`() = runTest {
        val settings = PipelineSettings(previewEdgePx = 240, readers = 3, processors = 2, bytesQueuedPerProcessor = 1)
        val rig = rig(settings)
        (1..40).forEach { rig.tree.file(root.resolve("p$it.jpg"), "photo-$it") }
        val held = AtomicInteger()
        var highest = 0
        rig.tree.onRead = { synchronized(this) { highest = maxOf(highest, held.incrementAndGet()) } }
        rig.decoder.onDecoded = { delay(50); held.decrementAndGet() }
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(40, summary.process.processed)
        assertEquals(7, settings.maxFilesHeld)
        assertTrue(highest <= settings.maxFilesHeld, "held $highest")
        assertTrue(highest > settings.processors, "the readers did run ahead ($highest)")
    }

    @Test
    fun `one batch writes its catalog rows first, then the previews under the IDs those rows got`() = runTest {
        val rig = rig()
        rig.photos("a.jpg", "b.jpg", "c.jpg")
        val order = mutableListOf<String>()
        rig.catalog.afterCommit = { order += "catalog" }
        rig.previews.afterCommit = { order += "previews" }
        rig.pipeline.run(scope)
        assertEquals(listOf("catalog", "previews"), order)
        val ids = rig.catalog.allRows().associate { it.name to it.id }
        rig.previews.byId.values.forEach { preview ->
            val name = ids.entries.first { it.value == preview.photoId }.key
            // The fake renderer's "JPEG" starts with the size of the file it came from.
            assertEquals("photo-$name".length, preview.jpeg[0].toInt(), "preview of $name")
        }
        assertEquals(ids.values.toSet(), rig.previews.byId.keys)
    }

    @Test
    fun `a batch is written as soon as it is full`() = runTest {
        val rig = rig(PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1, batchSize = 2))
        rig.photos("a.jpg", "b.jpg", "c.jpg", "d.jpg", "e.jpg")
        finished(rig.pipeline.run(scope))
        assertEquals(listOf(2, 2, 1), rig.catalog.batches.map { it.size })
    }

    @Test
    fun `a part batch is written after the time limit`() = runTest {
        val rig = rig(PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1, batchSize = 100, partBatchAfter = 1.seconds))
        rig.photos("a.jpg", "b.jpg", "c.jpg")
        rig.tree.file(root.resolve("slow.jpg"), "photo-slow")
        val writtenAt = mutableListOf<Long>()
        rig.catalog.beforeCommit = { writtenAt += testScheduler.currentTime }
        // The last file takes five seconds to read, so the first three wait for the timer.
        rig.tree.onRead = { if (it.fileName.toString() == "slow.jpg") delay(5.seconds) }
        finished(rig.pipeline.run(scope))
        assertEquals(2, rig.catalog.batches.size)
        assertEquals(3, rig.catalog.batches[0].size)
        assertTrue(writtenAt[0] in 1000..1100, "first batch at ${writtenAt[0]}")
        assertTrue(writtenAt[1] >= 5000, "second batch at ${writtenAt[1]}")
    }

    @Test
    fun `the last part batch is written when the walk ends`() = runTest {
        val rig = rig()
        rig.photos("a.jpg", "b.jpg")
        finished(rig.pipeline.run(scope))
        assertEquals(listOf(2), rig.catalog.batches.map { it.size })
        assertTrue(testScheduler.currentTime < 1000, "written without waiting for the timer")
    }

    @Test
    fun `damaged bytes give a per-file result and the scan goes on`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        rig.tree.file(root.resolve("bad.jpg"), Content.DAMAGED)
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(1, summary.process.damaged)
        assertEquals(1, summary.process.processed)
        assertNotNull(rig.catalog.rowOf(root.toString(), "a.jpg"))
    }

    @Test
    fun `a file whose details read but whose picture does not decode gets no row`() = runTest {
        val rig = rig()
        rig.tree.file(root.resolve("odd.jpg"), Content.UNDECODABLE)
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(1, summary.process.damaged)
        assertEquals(null, rig.catalog.rowOf(root.toString(), "odd.jpg"))
        assertEquals(0, rig.previews.byId.size)
    }

    @Test
    fun `a read problem gives a per-file result and the scan goes on`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        rig.tree.cannotRead(rig.tree.file(root.resolve("locked.jpg")))
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(1, summary.process.readProblems)
        assertEquals(1, summary.process.processed)
    }

    @Test
    fun `every row is written as a photo with the reader's details version`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        rig.pipeline.run(scope)
        val record = rig.catalog.allRows().single().record
        assertEquals(Verdict.PHOTO, record.autoVerdict)
        assertEquals(7, record.detailsVersion)
        assertEquals(ImageFormat.JPEG, record.format)
    }

    @Test
    fun `the location key of each preview comes from the path key policy`() = runTest {
        val rig = rig()
        rig.photos("Mixed.JPG")
        rig.pipeline.run(scope)
        val location = rig.catalog.batches.single().single().location
        assertEquals(UpperCaseUtf16PathKeys.locationKeyOf(location), rig.previews.byId.values.single().locationKey)
    }

    @Test
    fun `the analyzers get the same decoded picture as the preview`() = runTest {
        val first = FakeAnalyzer(); val second = FakeAnalyzer()
        val rig = rig(analyzers = listOf(first, second))
        rig.photos("a.jpg")
        rig.pipeline.run(scope)
        val decoded = rig.decoder.pictures.single()
        assertEquals(listOf(decoded), first.seen.toList())
        assertEquals(listOf(decoded), second.seen.toList())
        assertEquals(decoded.rgba.toList(), rig.previews.byId.values.single().jpeg.toList())
    }

    @Test
    fun `with no analyzers there is no analyzer stage`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(0, summary.process.analyzerFailures)
        assertEquals(1, summary.rowsWritten)
    }

    @Test
    fun `an analyzer failure is counted and the file is still written`() = runTest {
        val failing = FakeAnalyzer { AnalysisResult.Failed("no") }
        val throwing = FakeAnalyzer().also { it.throwing = true }
        val rig = rig(analyzers = listOf(failing, throwing))
        rig.photos("a.jpg", "b.jpg")
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(4, summary.process.analyzerFailures)
        assertEquals(2, summary.rowsWritten)
    }

    @Test
    fun `readers run on the IO context, processors on the CPU context and analyzers on the AI context`() {
        fun thread(name: String) = Executors.newSingleThreadExecutor { Thread(it, name) }
        val executors = listOf("io", "cpu", "writer", "ai").map { thread(it) }
        try {
            val (io, cpu, writer, ai) = executors.map { it.asCoroutineDispatcher() }
            val dispatchers = AppDispatchers(io = io, cpu = cpu, writer = writer, library = writer, ai = ai)
            val analyzer = FakeAnalyzer()
            val rig = Rig(dispatchers, PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1), listOf(analyzer))
            rig.photos("a.jpg")
            runBlocking { rig.pipeline.run(scope) }
            assertEquals(setOf("io"), rig.tree.readThreads.map { it.substringBefore(" ") }.toSet())
            assertEquals(setOf("cpu"), rig.metadata.threads.map { it.substringBefore(" ") }.toSet())
            assertEquals(setOf("cpu"), rig.decoder.threads.map { it.substringBefore(" ") }.toSet())
            assertEquals(setOf("cpu"), rig.thumbnails.threads.map { it.substringBefore(" ") }.toSet())
            assertEquals(setOf("ai"), analyzer.threads.map { it.substringBefore(" ") }.toSet())
        } finally {
            executors.forEach { it.shutdown() }
        }
    }

    @Test
    fun `progress counts files as they are found, before they are processed`() = runTest {
        val rig = rig(PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1))
        rig.photos("a.jpg", "b.jpg", "c.jpg")
        val seen = mutableListOf<PipelineProgress>()
        rig.pipeline.run(scope, progress = { synchronized(seen) { seen += it } })
        val firstProcessed = seen.indexOfFirst { it.processed > 0 }
        assertTrue(seen.take(firstProcessed).any { it.found == 3 }, "all three were found before the first was processed")
        assertEquals(PipelineProgress(found = 3, unchanged = 0, processed = 3, written = 3), seen.last())
    }

    @Test
    fun `a full disk on the catalog write stops the scan and keeps the batches already written`() = runTest {
        val rig = rig(PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1, batchSize = 2))
        rig.photos("a.jpg", "b.jpg", "c.jpg", "d.jpg", "e.jpg", "f.jpg")
        rig.catalog.afterCommit = { rig.catalog.diskFull = true }
        val result = rig.pipeline.run(scope)
        val summary = assertIs<PipelineResult.StoppedDiskFull>(result).summary
        assertEquals(1, rig.catalog.batches.size)
        assertEquals(2, rig.catalog.allRows().size)
        assertEquals(2, summary.rowsWritten)
    }

    @Test
    fun `a full disk on the preview write stops the scan and the next run makes the missing previews`() = runTest {
        val rig = rig(PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1, batchSize = 3))
        rig.photos("a.jpg", "b.jpg", "c.jpg")
        rig.previews.diskFull = true
        assertIs<PipelineResult.StoppedDiskFull>(rig.pipeline.run(scope))
        assertEquals(3, rig.catalog.allRows().size)
        assertEquals(0, rig.previews.byId.size)
        rig.previews.diskFull = false
        rig.tree.reads.clear()
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(3, summary.walk.pending[PendingReason.NO_PREVIEW])
        assertEquals(3, rig.previews.byId.size)
    }

    /** Runs the pipeline as a job the hook can cancel at an exact moment, then waits for it. */
    private fun TestScope.runCancellable(rig: Rig, hook: (Job) -> Unit): Job {
        val job = launch(start = CoroutineStart.LAZY) { rig.pipeline.run(scope) }
        hook(job)
        job.start()
        return job
    }

    private suspend fun joinQuietly(job: Job) = job.join()

    private fun fiveFilesInBatchesOfTwo(rig: Rig) = rig.photos("a.jpg", "b.jpg", "c.jpg", "d.jpg", "e.jpg")

    @Test
    fun `cancelling before a batch's catalog transaction keeps earlier batches and a second run finishes the rest`() = runTest {
        val rig = rig(PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1, batchSize = 2))
        fiveFilesInBatchesOfTwo(rig)
        val job = runCancellable(rig) { j -> rig.catalog.beforeCommit = { if (it == 2) j.cancel() } }
        joinQuietly(job)
        assertEquals(2, rig.catalog.allRows().size)
        finished(rig.pipeline.run(scope))
        assertEquals(5, rig.catalog.allRows().size)
        assertEquals(5, rig.previews.byId.size)
    }

    @Test
    fun `cancelling between the catalog and preview transactions leaves rows the second run gives previews`() = runTest {
        val rig = rig(PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1, batchSize = 2))
        fiveFilesInBatchesOfTwo(rig)
        val job = runCancellable(rig) { j -> rig.catalog.afterCommit = { if (it == 2) j.cancel() } }
        joinQuietly(job)
        assertEquals(4, rig.catalog.allRows().size)
        assertEquals(2, rig.previews.byId.size)
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(2, summary.walk.pending[PendingReason.NO_PREVIEW])
        assertEquals(5, rig.previews.byId.size)
    }

    @Test
    fun `cancelling after both transactions means the second run reads none of that batch's files`() = runTest {
        val rig = rig(PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1, batchSize = 2))
        fiveFilesInBatchesOfTwo(rig)
        val job = runCancellable(rig) { j -> rig.previews.afterCommit = { if (it == 2) j.cancel() } }
        joinQuietly(job)
        val done = rig.previews.byId.size
        assertEquals(4, done)
        rig.tree.reads.clear()
        finished(rig.pipeline.run(scope))
        assertEquals(1, rig.tree.reads.size)
    }

    @Test
    fun `after a cancelled and a second run every file has exactly one row and one preview`() = runTest {
        val rig = rig(PipelineSettings(previewEdgePx = 240, readers = 2, processors = 2, batchSize = 3))
        (1..20).forEach { rig.tree.file(root.resolve("p$it.jpg"), "photo-$it") }
        val job = runCancellable(rig) { j -> rig.previews.afterCommit = { if (it == 3) j.cancel() } }
        joinQuietly(job)
        finished(rig.pipeline.run(scope))
        assertEquals(20, rig.catalog.allRows().size)
        assertEquals(20, rig.previews.byId.size)
        rig.catalog.allRows().forEach { row ->
            assertEquals(row.record.fingerprint, rig.previews.byId.getValue(row.id).fingerprint)
        }
    }

    @Test
    fun `a changed file cut between its catalog and preview transactions gets the new preview on the second run`() = runTest {
        val rig = rig(PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1, batchSize = 2))
        rig.photos("a.jpg")
        rig.pipeline.run(scope)
        rig.tree.change(root.resolve("a.jpg"), "photo-a-changed-longer", 3000)
        val job = runCancellable(rig) { j -> rig.catalog.afterCommit = { if (it == 2) j.cancel() } }
        joinQuietly(job)
        val id = rig.catalog.allRows().single().id
        assertEquals(3000, rig.catalog.allRows().single().record.fingerprint.modifiedAtMillis)
        assertEquals(1000, rig.previews.byId.getValue(id).fingerprint.modifiedAtMillis)
        rig.catalog.afterCommit = {}
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(1, summary.walk.pending[PendingReason.STALE_PREVIEW])
        assertEquals(3000, rig.previews.byId.getValue(id).fingerprint.modifiedAtMillis)
    }

    @Test
    fun `walking alone compares with the stores and reads no file`() = runTest {
        val rig = rig()
        rig.photos("a.jpg", "b.jpg")
        rig.pipeline.run(scope)
        rig.tree.file(root.resolve("c.jpg"), "photo-c")
        rig.tree.reads.clear()
        val walk = rig.pipeline.walkOnly(scope)
        assertEquals(emptyList(), rig.tree.reads.toList())
        assertEquals(3, walk.found)
        assertEquals(2, walk.unchanged)
        assertEquals(mapOf(PendingReason.NEW to 1), walk.pending)
        assertEquals(2, rig.catalog.allRows().size)
    }

    @Test
    fun `processing alone reads and processes the given files and writes nothing`() = runTest {
        val rig = rig()
        rig.photos("a.jpg", "b.jpg")
        val pending = listOf("a.jpg", "b.jpg").map {
            PendingFile(root.resolve(it), photopher.core.place.ImageLocation(drive, root.toString(), it), Fingerprint(1, 1), PendingReason.NEW)
        }
        val summary = rig.pipeline.processOnly(pending)
        assertEquals(2, summary.processed)
        assertEquals(2, rig.tree.reads.size)
        assertEquals(0, rig.catalog.allRows().size)
        assertEquals(0, rig.previews.byId.size)
    }

    @Test
    fun `the summary counts files by format and by decode route`() = runTest {
        val rig = rig()
        rig.photos("a.jpg")
        rig.tree.file(root.resolve("h.heic"), "${Content.HEIC}-photo")
        val summary = finished(rig.pipeline.run(scope))
        assertEquals(mapOf(ImageFormat.JPEG to 1, ImageFormat.HEIC to 1), summary.process.processedByFormat)
        assertEquals(mapOf(DecodeRoute.JPEG_FULL to 1, DecodeRoute.HEIC_THUMBNAIL to 1), summary.process.routes)
        assertTrue(rig.decoder.targets.all { it == photopher.core.ports.TargetSize.Cover(240) })
    }
}
