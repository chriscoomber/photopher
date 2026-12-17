package photopher.app

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.place.DriveIdentity
import photopher.core.place.PlaceList
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.scan.RootState
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import photopher.platform.files.PlatformFiles
import photopher.services.scan.Reachability
import photopher.services.scan.ScanRoot
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

/** The on-demand probe over a real temp folder, the real guarded files and the real drive port. */
@EnabledOnOs(OS.WINDOWS)
class ReachabilityRealTest {
    @TempDir
    lateinit var temp: Path

    private val io = kotlinx.coroutines.Dispatchers.IO
    private val drives = PlatformPorts.drives(OsFamily.WINDOWS, io)
    private val files by lazy { PlatformFiles.forOs(OsFamily.WINDOWS, io, PlaceList(listOf(temp), UpperCaseUtf16PathKeys)) }
    private val probe by lazy { Reachability(files, drives) }

    private fun rootAt(path: Path, drive: DriveIdentity? = null) = ScanRoot(
        path, drive ?: runBlocking { checkNotNull(drives.driveAt(temp)).identity }, TrackedFolderId(1),
    )

    private fun probeOf(root: ScanRoot) = runBlocking { probe.probe(root) }

    @Test
    fun `a folder that exists on its own drive is reachable`() {
        val folder = Files.createDirectory(temp.resolve("photos"))
        assertEquals(RootState.REACHABLE, probeOf(rootAt(folder)))
    }

    @Test
    fun `a folder that is deleted becomes unreachable and is reachable again when it comes back`() {
        val folder = Files.createDirectory(temp.resolve("photos"))
        val root = rootAt(folder)
        Files.delete(folder)
        assertEquals(RootState.UNREACHABLE, probeOf(root))
        Files.createDirectory(folder)
        assertEquals(RootState.REACHABLE, probeOf(root))
    }

    @Test
    fun `a folder recorded on another drive identity is unreachable`() {
        val folder = Files.createDirectory(temp.resolve("photos"))
        assertEquals(RootState.UNREACHABLE, probeOf(rootAt(folder, DriveIdentity("00000000"))))
    }

    @Test
    fun `a file at the place is unreachable`() {
        val file = temp.resolve("photos").also { Files.writeString(it, "x") }
        assertEquals(RootState.UNREACHABLE, probeOf(rootAt(file)))
    }

    @Test
    fun `a junction at the place is unreachable`() {
        val target = Files.createDirectory(temp.resolve("target"))
        val junction = temp.resolve("junction")
        makeJunction(junction, target)
        assertEquals(RootState.UNREACHABLE, probeOf(rootAt(junction)))
    }
}
