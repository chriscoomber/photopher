package photopher.services.scan

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import photopher.core.library.TrackedFolder
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.LocationKey
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.LockProgress
import photopher.core.ports.StoredPreview
import photopher.core.scan.AddedFolderSummary
import photopher.core.scan.ScanResult
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import photopher.services.tracking.ReachedByOuter
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What the scanner does with images that are not photos, from the first scan to later checks. */
class ScannerLeftOutTest {
    private val base: Path = Paths.get("").toAbsolutePath().resolve("left-out-test")
    private val root: Path = base.resolve("root")
    private val drive = DriveIdentity("test-drive")

    private inner class Rig(dispatcher: CoroutineDispatcher) {
        val tree = FakeTree().also { it.dir(root) }
        val catalog = FakeCatalog()
        val previews = FakePreviews()
        val look = FakeSeeThroughCheck()
        val decoder = FakeDecoder()
        val analyzer = FakeAnalyzer()
        private val pipeline = ScanPipeline(
            tree, FakeMetadata(), look, decoder, FakeThumbnails(), catalog, catalog, previews, listOf(analyzer),
            UpperCaseUtf16PathKeys, dispatchersOf(dispatcher),
            PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1),
        )
        val scanner = Scanner(pipeline, Reachability(tree, FakeDrives()), catalog, catalog, clockAt(1_700_000_000_000L), ReachedByOuter(tree)) { }

        init {
            track(1, root)
        }

        fun track(id: Long, path: Path, reachedByOuter: Boolean = false) = catalog.seedTracked(
            TrackedFolder(TrackedFolderId(id), drive, path.toString(), UpperCaseUtf16PathKeys.keyOf(path.toString()), "Folder $id", reachedByOuter),
        )

        fun photo(name: String, folder: Path = root): Path = tree.file(folder.resolve(name), photoOf(name))
        fun screenshot(name: String, folder: Path = root): Path = tree.file(folder.resolve(name), screenshotOf(name))

        suspend fun run(job: LockJob): ScanResult.Finished = assertIs<JobResult.Done>(scanner.run(job, LockProgress { _, _ -> })).result
        suspend fun check(): ScanResult.Finished = run(LockJob.StartupCheck)

        fun row(name: String): FakeCatalog.Row = assertNotNull(catalog.rowOf(root.toString(), name), "no row for $name")
        fun verdictOf(name: String): Verdict = row(name).record.autoVerdict
    }

    private fun TestScope.rig() = Rig(StandardTestDispatcher(testScheduler))

    /** No camera recorded, so only the date says whether it is the same image; [tag] makes its content distinct. */
    private fun photoOf(tag: String, date: String? = "2020-01-01T00:00") = Content.withDetails(tag, date, make = "", model = "")
    private fun mayBeSeeThrough(tag: String) = photoOf(tag) + ";" + Content.MAY_BE_SEE_THROUGH
    private fun screenshotOf(tag: String, date: String? = "2020-01-01T00:00") = photoOf(tag, date) + ";" + Content.SCREENSHOT

    // --- the first look ---------------------------------------------------------------------------

    @Test
    fun `an image that is not a photo gets a row marked left out, and is not decoded, previewed or analysed`() = runTest {
        val rig = rig()
        rig.screenshot("s.png")
        rig.check()
        assertEquals(Verdict.LEFT_OUT, rig.verdictOf("s.png"))
        assertTrue(rig.decoder.targets.isEmpty())
        assertTrue(rig.previews.byId.isEmpty())
        assertTrue(rig.analyzer.seen.isEmpty())
    }

    @Test
    fun `photos beside left-out images get their own previews`() = runTest {
        val rig = rig()
        rig.screenshot("a.png"); rig.photo("b.jpg"); rig.screenshot("c.png"); rig.photo("dd.jpg")
        rig.check()
        assertEquals(setOf(rig.row("b.jpg").id, rig.row("dd.jpg").id), rig.previews.byId.keys)
        for (name in listOf("b.jpg", "dd.jpg")) {
            // The fake picture starts with its file's size, so a preview stored under the wrong photo shows.
            assertEquals(photoOf(name).length.toByte(), rig.previews.byId.getValue(rig.row(name).id).jpeg[0])
            assertTrue(rig.previews.byId.getValue(rig.row(name).id).locationKey.value.contains(name.uppercase()))
        }
    }

    @Test
    fun `a file name that marks a screenshot leaves the image out`() = runTest {
        val rig = rig()
        rig.photo("Screenshot (3).png")
        rig.check()
        assertEquals(Verdict.LEFT_OUT, rig.verdictOf("Screenshot (3).png"))
    }

    // --- small images that may be see-through -------------------------------------------------------

    @Test
    fun `a small image that may be see-through is left out only when a look finds see-through parts`() = runTest {
        val rig = rig()
        rig.tree.file(root.resolve("icon.png"), mayBeSeeThrough("icon"))
        rig.tree.file(root.resolve("photo.png"), mayBeSeeThrough("photo") + ";" + Content.SOLID)
        assertEquals(1, rig.check().newPhotos)
        assertEquals(Verdict.LEFT_OUT, rig.verdictOf("icon.png"))
        assertEquals(Verdict.PHOTO, rig.verdictOf("photo.png"))
        assertEquals(setOf(rig.row("photo.png").id), rig.previews.byId.keys)
        assertEquals(1, rig.decoder.targets.size, "only the photo is decoded for a preview")
        assertEquals(2, rig.tree.reads.size, "each file is opened once")
    }

    @Test
    fun `a small image that may be see-through but can't be decoded is a damaged photo, not left out`() = runTest {
        val rig = rig()
        val path = rig.tree.file(root.resolve("broken.png"), Content.UNDECODABLE + ";make=;model=;" + Content.MAY_BE_SEE_THROUGH)
        val result = rig.check()
        assertTrue(rig.catalog.allRows().isEmpty())
        assertEquals(0, result.newPhotos)
        assertEquals(1, rig.look.looked.size)
        assertEquals(listOf(path.toString()), rig.catalog.skippedWrites.flatMap { it.items }.map { it.path })
    }

    @Test
    fun `no image that is settled without it is looked at`() = runTest {
        val rig = rig()
        rig.photo("a.jpg"); rig.screenshot("b.png")
        rig.tree.file(root.resolve("Screenshot (1).png"), mayBeSeeThrough("named"))
        rig.tree.file(root.resolve("camera.png"), Content.withDetails("camera") + ";" + Content.MAY_BE_SEE_THROUGH)
        rig.check()
        assertEquals(emptyList(), rig.look.looked.toList())
    }

    @Test
    fun `an unchanged small image is neither opened nor looked at again, left out or not`() = runTest {
        val rig = rig()
        rig.tree.file(root.resolve("icon.png"), mayBeSeeThrough("icon"))
        rig.tree.file(root.resolve("photo.png"), mayBeSeeThrough("photo") + ";" + Content.SOLID)
        rig.check()
        rig.tree.reads.clear(); rig.look.looked.clear()
        rig.check()
        assertEquals(emptyList(), rig.tree.reads.toList())
        assertEquals(emptyList(), rig.look.looked.toList())
    }

    // --- counts and hidden files --------------------------------------------------------------------

    @Test
    fun `the new photo count leaves out new left-out images`() = runTest {
        val rig = rig()
        rig.photo("a.jpg"); rig.screenshot("b.png"); rig.screenshot("c.png")
        assertEquals(1, rig.check().newPhotos)
        rig.screenshot("d.png")
        assertEquals(0, rig.check().newPhotos)
    }

    @Test
    fun `images in hidden folders and files stored only online get no row`() = runTest {
        val rig = rig()
        rig.screenshot("h.png", rig.tree.hidden(rig.tree.dir(root.resolve("hidden"))))
        rig.screenshot("s.png", rig.tree.system(rig.tree.dir(root.resolve("system"))))
        rig.tree.onlineOnly(rig.screenshot("online.png"))
        rig.check()
        assertTrue(rig.catalog.allRows().isEmpty())
    }

    // --- later checks -----------------------------------------------------------------------------

    @Test
    fun `a second check with no changes opens no file, left-out images included`() = runTest {
        val rig = rig()
        rig.photo("a.jpg"); rig.screenshot("b.png")
        rig.check()
        rig.tree.reads.clear()
        rig.check()
        assertEquals(emptyList(), rig.tree.reads.toList())
    }

    @Test
    fun `a photo changed into a screenshot of the same date is left out and keeps its ID`() = runTest {
        val rig = rig()
        rig.photo("a.png")
        rig.check()
        val id = rig.row("a.png").id
        rig.tree.change(root.resolve("a.png"), screenshotOf("changed"), 5000)
        val result = rig.check()
        assertEquals(id, rig.row("a.png").id)
        assertEquals(Verdict.LEFT_OUT, rig.verdictOf("a.png"))
        assertEquals(listOf(id), rig.catalog.changeSets.last { it.imagesLeftOut.isNotEmpty() }.previewsGone)
        assertEquals(0, result.newPhotos)
    }

    @Test
    fun `a left-out image changed into a photo of the same date gets a preview and keeps its ID`() = runTest {
        val rig = rig()
        rig.screenshot("a.png")
        rig.check()
        val id = rig.row("a.png").id
        rig.tree.change(root.resolve("a.png"), photoOf("changed"), 5000)
        val result = rig.check()
        assertEquals(id, rig.row("a.png").id)
        assertEquals(Verdict.PHOTO, rig.verdictOf("a.png"))
        assertEquals(setOf(id), rig.previews.byId.keys)
        assertEquals(0, result.newPhotos)
    }

    @Test
    fun `an undated changed image is a new one, judged as new`() = runTest {
        val rig = rig()
        rig.tree.file(root.resolve("a.png"), screenshotOf("before", date = null))
        rig.check()
        val id = rig.row("a.png").id
        rig.tree.change(root.resolve("a.png"), photoOf("after", date = null), 5000)
        val result = rig.check()
        assertNotEquals(id, rig.row("a.png").id)
        assertEquals(Verdict.PHOTO, rig.verdictOf("a.png"))
        assertEquals(1, result.newPhotos)
        assertEquals(1, result.replaced)
    }

    @Test
    fun `a photo replaced by a different image that is left out is not a new photo`() = runTest {
        val rig = rig()
        rig.photo("a.png")
        rig.check()
        rig.tree.change(root.resolve("a.png"), screenshotOf("other", date = "2022-02-02T00:00"), 5000)
        val result = rig.check()
        assertEquals(0, result.newPhotos)
        assertEquals(1, result.replaced)
    }

    @Test
    fun `a deleted left-out image is missing, and one put back unchanged is read once, judged again and present`() = runTest {
        val rig = rig()
        val path = rig.screenshot("a.png")
        rig.check()
        val id = rig.row("a.png").id
        rig.tree.remove(path)
        assertEquals(1, rig.check().madeMissing)
        assertEquals(Presence.MISSING, rig.row("a.png").presence)
        rig.screenshot("a.png")
        rig.tree.reads.clear()
        rig.check()
        assertEquals(listOf(path), rig.tree.reads.toList())
        assertEquals(Presence.PRESENT, rig.row("a.png").presence)
        assertEquals(id, rig.row("a.png").id)
        assertEquals(listOf(id), rig.catalog.changeSets.last().imagesLeftOut)
    }

    // --- the user's own choice at later checks -------------------------------------------------------

    /** What the filter says about the image, always the opposite of what [choice] makes of it. */
    private fun contentAgainst(choice: Verdict, tag: String, date: String? = "2020-01-01T00:00") =
        if (choice == Verdict.PHOTO) screenshotOf(tag, date) else Content.withDetails(tag, date)

    /** A checked image that she then gave [choice]; one she said is a photo has a preview when [withPreview]. */
    private suspend fun Rig.chosen(choice: Verdict, date: String? = "2020-01-01T00:00", withPreview: Boolean = true): FakeCatalog.Row {
        tree.file(root.resolve("a.png"), contentAgainst(choice, "first", date))
        check()
        val row = row("a.png")
        row.choice = choice
        previews.byId.clear()
        if (choice == Verdict.PHOTO && withPreview) previews.byId[row.id] = StoredPreview(row.id, LocationKey("k"), row.record.fingerprint, byteArrayOf(1))
        tree.reads.clear()
        decoder.targets.clear()
        return row
    }

    @Test
    fun `an unchanged image keeps its choice and is not opened, unless it is a photo without a preview`() = runTest {
        for (choice in Verdict.entries) {
            val rig = rig()
            val row = rig.chosen(choice)
            assertEquals(0, rig.check().newPhotos)
            assertEquals(emptyList(), rig.tree.reads.toList(), "$choice")
            assertEquals(choice, row.verdict)
        }
        val rig = rig()
        val row = rig.chosen(Verdict.PHOTO, withPreview = false)
        rig.check()
        assertEquals(setOf(row.id), rig.previews.byId.keys, "the check makes the preview that was never stored")
        rig.tree.reads.clear()
        rig.check()
        assertEquals(emptyList(), rig.tree.reads.toList())
    }

    @Test
    fun `a changed file that is still the same image keeps its choice, which decides on its preview`() = runTest {
        for (choice in Verdict.entries) {
            val rig = rig()
            val row = rig.chosen(choice)
            rig.tree.change(root.resolve("a.png"), contentAgainst(choice, "changed"), 5000)
            assertEquals(0, rig.check().newPhotos, "$choice")
            assertEquals(row, rig.row("a.png"))
            assertEquals(choice, row.verdict)
            assertEquals(5000, row.record.fingerprint.modifiedAtMillis, "$choice: the details are refreshed")
            assertEquals(if (choice == Verdict.PHOTO) 5000L else null, rig.previews.byId[row.id]?.fingerprint?.modifiedAtMillis, "$choice")
            assertEquals(if (choice == Verdict.PHOTO) 1 else 0, rig.decoder.targets.size, "$choice: decoded")
            rig.tree.reads.clear()
            rig.check()
            assertEquals(emptyList(), rig.tree.reads.toList(), "$choice: the next check")
        }
    }

    @Test
    fun `a different file, or a changed one with no date, is a new image judged by the filter alone`() = runTest {
        for (choice in Verdict.entries) for (date in listOf("2020-01-01T00:00", null)) {
            val rig = rig()
            val old = rig.chosen(choice, date).id
            val changedTo = if (date == null) null else "2022-02-02T00:00"
            rig.tree.change(root.resolve("a.png"), contentAgainst(choice, "other", changedTo), 5000)
            val result = rig.check()
            val row = rig.row("a.png")
            assertNotEquals(old, row.id, "$choice")
            assertEquals(null, row.choice)
            val byFilter = if (choice == Verdict.PHOTO) Verdict.LEFT_OUT else Verdict.PHOTO
            assertEquals(byFilter, row.verdict, "$choice")
            assertEquals(byFilter == Verdict.PHOTO, row.id in rig.previews.byId, "$choice")
            assertEquals(if (byFilter == Verdict.PHOTO) 1 else 0, result.newPhotos)
        }
    }

    @Test
    fun `an image missing for a while has its choice again when the same file is back`() = runTest {
        for (choice in Verdict.entries) {
            val rig = rig()
            val row = rig.chosen(choice)
            val path = root.resolve("a.png")
            rig.tree.remove(path)
            assertEquals(1, rig.check().madeMissing)
            rig.previews.byId.clear()
            rig.tree.file(path, contentAgainst(choice, "first"))
            rig.check()
            assertEquals(Presence.PRESENT, row.presence)
            assertEquals(choice, row.verdict)
            assertEquals(if (choice == Verdict.PHOTO) setOf(row.id) else emptySet(), rig.previews.byId.keys, "$choice")
        }
    }

    @Test
    fun `a file moved to another place is a new image there, without the choice`() = runTest {
        for (choice in Verdict.entries) {
            val rig = rig()
            rig.chosen(choice)
            rig.tree.remove(root.resolve("a.png"))
            rig.tree.file(root.resolve("moved.png"), contentAgainst(choice, "first"))
            rig.check()
            assertEquals(null, rig.row("moved.png").choice, "$choice")
            assertEquals(Presence.MISSING, rig.row("a.png").presence)
        }
    }

    @Test
    fun `a folder added around or inside the image's folder leaves it one image with its choice, unopened`() = runTest {
        for (choice in Verdict.entries) {
            val rig = rig()
            val row = rig.chosen(choice)
            val outer = rig.tree.dir(base)
            rig.track(2, outer)
            rig.catalog.setReachedByOuter(mapOf(TrackedFolderId(1) to true))
            val summary = rig.run(LockJob.FolderAdded(TrackedFolderId(2), "Outer")).addedFolder
            assertEquals(listOf(row), rig.catalog.allRows(), "$choice")
            assertEquals(choice, row.verdict)
            assertEquals(emptyList(), rig.tree.reads.toList())
            assertEquals(
                AddedFolderSummary(if (choice == Verdict.PHOTO) 1 else 0, null, leftOut = if (choice == Verdict.LEFT_OUT) 1 else 0), summary,
            )
            // And a look in the folder inside.
            rig.run(LockJob.FolderAdded(TrackedFolderId(1), "Inner"))
            assertEquals(choice to 1, row.verdict to rig.catalog.allRows().size)
        }
    }

    @Test
    fun `a damaged image she said is a photo stays one without a preview, and one stored only online is never opened`() = runTest {
        val rig = rig()
        val damaged = rig.tree.file(root.resolve("a.png"), Content.UNDECODABLE + ";make=;model=;" + Content.SCREENSHOT)
        val online = rig.screenshot("b.png")
        rig.check()
        for (name in listOf("a.png", "b.png")) rig.row(name).choice = Verdict.PHOTO
        rig.tree.onlineOnly(online)
        rig.tree.reads.clear()
        rig.check()
        assertEquals(listOf(damaged), rig.tree.reads.toList())
        assertEquals(Presence.PRESENT to Verdict.PHOTO, rig.row("a.png").let { it.presence to it.verdict })
        assertEquals(Presence.MISSING, rig.row("b.png").presence)
        assertTrue(rig.previews.byId.isEmpty())
    }

    // --- an added folder ---------------------------------------------------------------------------

    @Test
    fun `an added folder's summary counts its left-out images, those already known included`() = runTest {
        val rig = rig()
        val outer = rig.tree.dir(base)
        rig.screenshot("a.png"); rig.photo("b.jpg")
        rig.check()
        rig.screenshot("c.png", outer)
        rig.track(2, outer)
        rig.catalog.setReachedByOuter(mapOf(TrackedFolderId(1) to true))
        val summary = rig.run(LockJob.FolderAdded(TrackedFolderId(2), "Outer")).addedFolder
        assertEquals(AddedFolderSummary(photos = 1, alreadyInsideOf = null, leftOut = 2), summary)
    }
}
