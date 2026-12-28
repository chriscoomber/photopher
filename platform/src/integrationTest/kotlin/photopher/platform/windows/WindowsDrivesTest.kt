package photopher.platform.windows

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.ports.DriveDetails
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Windows drive port against the real system. Only a temp folder and the system drive's top are asked about. */
@EnabledOnOs(OS.WINDOWS)
class WindowsDrivesTest {
    @TempDir
    lateinit var dir: Path

    private val drives = PlatformPorts.drives(OsFamily.WINDOWS, Dispatchers.IO)

    private fun driveAt(path: Path): DriveDetails? = runBlocking { drives.driveAt(path) }

    @Test
    fun `a temp folder's drive has an identity of eight hex digits`() {
        val details = assertNotNull(driveAt(dir))
        assertTrue(Regex("[0-9A-F]{8}").matches(details.identity.value), "identity was '${details.identity.value}'")
    }

    @Test
    fun `the identity is the volume serial number the file system reports`() {
        val serial = Files.getFileStore(dir).getAttribute("volume:vsn") as Int
        assertEquals("%08X".format(serial), assertNotNull(driveAt(dir)).identity.value)
    }

    @Test
    fun `two folders on the same drive have the same identity`() {
        val first = Files.createDirectory(dir.resolve("first"))
        val second = Files.createDirectories(dir.resolve("second").resolve("deeper"))
        assertEquals(assertNotNull(driveAt(first)).identity, assertNotNull(driveAt(second)).identity)
    }

    @Test
    fun `the system drive's label is read`() {
        val top = Path.of(System.getenv("SystemDrive") + "\\")
        val details = assertNotNull(driveAt(top))
        // The file system's own view of the same volume; an empty label means none.
        val expected = Files.getFileStore(top).name().ifEmpty { null }
        assertEquals(expected, details.label)
    }

    @Test
    fun `a drive letter that is not there has no drive`() {
        val present = FileSystems.getDefault().rootDirectories.map { it.toString().uppercase().first() }.toSet()
        val missing = ('Z' downTo 'D').firstOrNull { it !in present }
        assumeTrue(missing != null, "every drive letter from D to Z is in use on this machine")
        assertNull(driveAt(Path.of("$missing:\\no-such-folder")))
    }

    @Test
    fun `the system drive's top is a drive top`() {
        assertTrue(runBlocking { drives.isDriveTop(Path.of(System.getenv("SystemDrive") + "\\")) })
    }

    @Test
    fun `a temp folder is not a drive top`() {
        assertEquals(false, runBlocking { drives.isDriveTop(dir) })
    }
}
