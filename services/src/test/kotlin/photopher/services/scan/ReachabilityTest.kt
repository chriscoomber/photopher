package photopher.services.scan

import kotlinx.coroutines.test.runTest
import photopher.core.place.DriveIdentity
import photopher.core.place.TrackedFolderId
import photopher.core.ports.DriveDetails
import photopher.core.scan.RootState
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

class ReachabilityTest {
    private val folder: Path = Paths.get("").toAbsolutePath().resolve("reachability-test").resolve("Pictures")
    private val drive = DriveIdentity("drive-1")
    private val root = ScanRoot(folder, drive, TrackedFolderId(1))
    private val tree = FakeTree()
    private val drives = FakeDrives { DriveDetails(drive, "Label") }
    private val reachability = Reachability(tree, drives)

    @Test
    fun `a folder that exists on its recorded drive is reachable`() = runTest {
        tree.dir(folder)
        assertEquals(RootState.REACHABLE, reachability.probe(root))
    }

    @Test
    fun `a folder that is gone is unreachable`() = runTest {
        assertEquals(RootState.UNREACHABLE, reachability.probe(root))
    }

    @Test
    fun `a folder on a drive with another identity is unreachable`() = runTest {
        tree.dir(folder)
        drives.answer = { DriveDetails(DriveIdentity("another-drive"), "Label") }
        assertEquals(RootState.UNREACHABLE, reachability.probe(root))
    }

    @Test
    fun `a folder whose drive can't be read is unreachable`() = runTest {
        tree.dir(folder)
        drives.answer = { null }
        assertEquals(RootState.UNREACHABLE, reachability.probe(root))
    }

    @Test
    fun `a path that is a file is unreachable`() = runTest {
        tree.file(folder)
        assertEquals(RootState.UNREACHABLE, reachability.probe(root))
    }

    @Test
    fun `a path that is a link is unreachable`() = runTest {
        tree.link(folder)
        assertEquals(RootState.UNREACHABLE, reachability.probe(root))
    }

    @Test
    fun `a folder stored only online is still reachable`() = runTest {
        tree.dir(folder)
        tree.onlineOnly(folder)
        assertEquals(RootState.REACHABLE, reachability.probe(root))
    }
}
