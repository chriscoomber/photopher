package photopher.platform

import photopher.core.ports.AppDataRoot
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AppDataLocationsTest {
    @Test
    fun `finds the app data folder under LOCALAPPDATA`() {
        val root = WindowsAppDataLocation { if (it == "LOCALAPPDATA") "C:\\Users\\Mum\\AppData\\Local" else null }.root()
        assertEquals(AppDataRoot.Found(Paths.get("C:\\Users\\Mum\\AppData\\Local", "Photopher")), root)
    }

    @Test
    fun `reports the app data folder as not found when LOCALAPPDATA is unset or blank`() {
        assertIs<AppDataRoot.NotFound>(WindowsAppDataLocation { null }.root())
        assertIs<AppDataRoot.NotFound>(WindowsAppDataLocation { "  " }.root())
    }

    @Test
    fun `uses Application Support on macOS`() {
        val root = PortableAppDataLocation(OsFamily.MAC, { null }, "/Users/mum").root()
        assertEquals(AppDataRoot.Found(Paths.get("/Users/mum", "Library", "Application Support", "Photopher")), root)
    }

    @Test
    fun `uses XDG_DATA_HOME on Linux, else the local share folder`() {
        val withXdg = PortableAppDataLocation(OsFamily.LINUX, { if (it == "XDG_DATA_HOME") "/data" else null }, "/home/mum")
        assertEquals(AppDataRoot.Found(Paths.get("/data", "photopher")), withXdg.root())
        val without = PortableAppDataLocation(OsFamily.LINUX, { null }, "/home/mum")
        assertEquals(AppDataRoot.Found(Paths.get("/home/mum", ".local", "share", "photopher")), without.root())
    }

    @Test
    fun `recognises Windows, macOS and Linux from the OS name`() {
        assertEquals(OsFamily.WINDOWS, OsFamily.of("Windows 11"))
        assertEquals(OsFamily.MAC, OsFamily.of("Mac OS X"))
        assertEquals(OsFamily.LINUX, OsFamily.of("Linux"))
    }
}
