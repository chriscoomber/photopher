package photopher.platform

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import photopher.core.place.DriveIdentity
import photopher.core.ports.DriveDetails
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The stand-ins used where there is no Windows: they answer from the path alone and touch nothing. */
class PortableStubsTest {
    private val home = Paths.get("").toAbsolutePath().resolve("fake-home").toString()

    @Test
    fun `the portable known folders are under the home folder`() = runBlocking<Unit> {
        val folders = PlatformPorts.knownFolders(OsFamily.LINUX, Dispatchers.IO, { null }, home)

        val homePath = Paths.get(home)
        assertEquals(
            listOf(
                KnownFolder(KnownFolderKind.PICTURES, homePath.resolve("Pictures")),
                KnownFolder(KnownFolderKind.DESKTOP, homePath.resolve("Desktop")),
                KnownFolder(KnownFolderKind.DOWNLOADS, homePath.resolve("Downloads")),
            ),
            folders.suggested(),
        )
        assertEquals(homePath.resolve("Pictures"), folders.pictures())
    }

    @Test
    fun `the portable known folders have no sync roots`() = runBlocking<Unit> {
        val folders = PlatformPorts.knownFolders(OsFamily.MAC, Dispatchers.IO, { "/somewhere" }, home)
        assertEquals(emptyList<Path>(), folders.syncRoots())
    }

    @Test
    fun `the portable drive is named by the path's root`() = runBlocking<Unit> {
        val path = Paths.get("").toAbsolutePath()

        val drive = PlatformPorts.drives(OsFamily.LINUX, Dispatchers.IO).driveAt(path)

        assertEquals(DriveDetails(DriveIdentity("root:" + path.root), null), drive)
    }

    @Test
    fun `a path with no root has no drive`() = runBlocking<Unit> {
        assertNull(PlatformPorts.drives(OsFamily.LINUX, Dispatchers.IO).driveAt(Paths.get("relative", "folder")))
    }

    @Test
    fun `the portable drives call a path with no name parts a drive top`() = runBlocking<Unit> {
        val drives = PlatformPorts.drives(OsFamily.LINUX, Dispatchers.IO)
        val top = Paths.get("").toAbsolutePath().root
        assertEquals(true, drives.isDriveTop(top))
        assertEquals(false, drives.isDriveTop(top.resolve("photos")))
    }
}
