package photopher.services.scan

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import photopher.core.library.TrackedFolder
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.DriveDetails
import photopher.core.ports.LockProgress
import photopher.core.scan.ScanResult
import photopher.services.tracking.ReachedByOuter
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** What a look for new photos counts, and which chosen folders it says it couldn't look in. */
class ScannerLookTest {
    private val base: Path = Paths.get("").toAbsolutePath().resolve("look-test")
    private val root: Path = base.resolve("root")
    private val other: Path = base.resolve("other")
    private val drive = DriveIdentity("test-drive")

    private inner class Rig(dispatcher: CoroutineDispatcher) {
        val tree = FakeTree()
        val catalog = FakeCatalog()
        val drives = FakeDrives()
        private val pipeline = ScanPipeline(
            tree, FakeMetadata(), FakeSeeThroughCheck(), FakeDecoder(), FakeThumbnails(), catalog, catalog, FakePreviews(), emptyList(),
            UpperCaseUtf16PathKeys, dispatchersOf(dispatcher), PipelineSettings(previewEdgePx = 240, readers = 1, processors = 1),
        )
        private val scanner = Scanner(pipeline, Reachability(tree, drives), catalog, catalog, clockAt(1_700_000_000_000L), ReachedByOuter(tree)) { }

        fun track(id: Long, path: Path, reachedByOuter: Boolean = false, there: Boolean = true) {
            if (there) tree.dir(path)
            catalog.seedTracked(
                TrackedFolder(TrackedFolderId(id), drive, path.toString(), UpperCaseUtf16PathKeys.keyOf(path.toString()), "Folder $id", reachedByOuter),
            )
        }

        fun photo(folder: Path, name: String, extra: String = "") = tree.file(folder.resolve(name), Content.withDetails(name + extra))
        fun screenshot(folder: Path, name: String) =
            tree.file(folder.resolve(name), Content.withDetails(name, make = "", model = "") + ";" + Content.SCREENSHOT)

        suspend fun run(job: LockJob): ScanResult.Finished = assertIs<JobResult.Done>(scanner.run(job, LockProgress { _, _ -> })).result
        suspend fun look(): ScanResult.Finished = run(LockJob.LookForNewPhotos)
    }

    private fun TestScope.rig() = Rig(StandardTestDispatcher(testScheduler))
    private fun ids(vararg ids: Long) = ids.map(::TrackedFolderId).toSet()

    @Test
    fun `looks in every chosen folder, and in one inside another only once`() = runTest {
        val rig = rig()
        val inner = root.resolve("inner")
        rig.track(1, root); rig.track(2, other); rig.track(3, inner, reachedByOuter = true)
        rig.photo(root, "a.jpg"); rig.photo(inner, "b.jpg"); rig.photo(other, "c.jpg")
        val result = rig.look()
        assertEquals(3, result.newPhotos)
        assertEquals(emptySet(), result.notReached)
        assertEquals(1, rig.tree.lists.count { it == inner })
    }

    @Test
    fun `counts new photos and new left-out images apart, over all folders`() = runTest {
        val rig = rig()
        rig.track(1, root); rig.track(2, other)
        rig.photo(root, "a.jpg"); rig.screenshot(root, "s.png"); rig.screenshot(other, "t.png")
        val first = rig.look()
        assertEquals(1 to 2, first.newPhotos to first.newLeftOut)
        val second = rig.look()
        assertEquals(0 to 0, second.newPhotos to second.newLeftOut)
    }

    @Test
    fun `an image that came back is not new, left out or not`() = runTest {
        val rig = rig()
        rig.track(1, root)
        val photo = rig.photo(root, "a.jpg")
        val screenshot = rig.screenshot(root, "s.png")
        rig.look()
        rig.tree.remove(photo); rig.tree.remove(screenshot)
        assertEquals(2, rig.look().madeMissing)
        rig.photo(root, "a.jpg"); rig.screenshot(root, "s.png")
        val back = rig.look()
        assertEquals(0 to 0, back.newPhotos to back.newLeftOut)
    }

    @Test
    fun `a different left-out image at a known place is new, and one that only changed is not`() = runTest {
        val rig = rig()
        rig.track(1, root)
        val replaced = rig.screenshot(root, "s.png")
        val edited = rig.screenshot(root, "t.png")
        rig.look()
        rig.tree.change(replaced, Content.withDetails("s2", date = "2021-05-05T10:00", make = "", model = "") + ";" + Content.SCREENSHOT, 5000)
        rig.tree.change(edited, Content.withDetails("t2", make = "", model = "") + ";" + Content.SCREENSHOT, 5000)
        assertEquals(1, rig.look().newLeftOut)
    }

    @Test
    fun `names a folder that can't be reached, and still looks in the others`() = runTest {
        val rig = rig()
        rig.track(1, root); rig.track(2, other, there = false)
        rig.photo(root, "a.jpg")
        val result = rig.look()
        assertEquals(1, result.newPhotos)
        assertEquals(ids(2), result.notReached)
    }

    @Test
    fun `a folder that goes away during the look was not reached`() = runTest {
        val rig = rig()
        rig.track(1, root)
        rig.photo(root, "a.jpg")
        // The drive answers until the folder has been listed.
        rig.drives.answer = { DriveDetails(if (root in rig.tree.lists) DriveIdentity("another-drive") else drive, "Label") }
        assertEquals(ids(1), rig.look().notReached)
    }

    @Test
    fun `a chosen folder inside one that can't be reached wasn't reached either`() = runTest {
        val rig = rig()
        rig.track(1, root, there = false); rig.track(2, root.resolve("inner"), reachedByOuter = true, there = false)
        assertEquals(ids(1, 2), rig.look().notReached)
    }

    @Test
    fun `a chosen folder that has gone from inside a reached one was not reached`() = runTest {
        val rig = rig()
        val inner = root.resolve("inner")
        rig.track(1, root); rig.track(2, inner, reachedByOuter = true)
        rig.photo(root, "a.jpg")
        rig.look()
        rig.tree.remove(inner)
        assertEquals(ids(2), rig.look().notReached)
    }

    @Test
    fun `only a look says which folders were not reached`() = runTest {
        val rig = rig()
        rig.track(1, root, there = false)
        assertEquals(emptySet(), rig.run(LockJob.StartupCheck).notReached)
    }
}
