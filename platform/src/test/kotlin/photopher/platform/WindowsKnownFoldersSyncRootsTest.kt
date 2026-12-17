package photopher.platform

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Which sync roots the Windows known-folders part takes from the environment. The environment is
 * passed in, so nothing real is read. Windows only: the paths use drive letters.
 */
@EnabledOnOs(OS.WINDOWS)
class WindowsKnownFoldersSyncRootsTest {
    private fun syncRootsOf(vararg variables: Pair<String, String?>): List<Path> {
        val env = variables.toMap()
        return runBlocking {
            PlatformPorts.knownFolders(OsFamily.WINDOWS, Dispatchers.IO, { env[it] }, "C:\\Users\\Mum").syncRoots()
        }
    }

    @Test
    fun `takes the three OneDrive variables`() {
        val roots = syncRootsOf(
            "OneDrive" to "C:\\Users\\Mum\\OneDrive",
            "OneDriveConsumer" to "C:\\Users\\Mum\\OneDrive - Personal",
            "OneDriveCommercial" to "C:\\Users\\Mum\\OneDrive - Work",
        )
        assertEquals(
            setOf(
                Paths.get("C:\\Users\\Mum\\OneDrive"),
                Paths.get("C:\\Users\\Mum\\OneDrive - Personal"),
                Paths.get("C:\\Users\\Mum\\OneDrive - Work"),
            ),
            roots.toSet(),
        )
        assertEquals(3, roots.size)
    }

    @Test
    fun `drops blank values`() {
        val roots = syncRootsOf(
            "OneDrive" to "",
            "OneDriveConsumer" to "   ",
            "OneDriveCommercial" to "C:\\Users\\Mum\\OneDrive - Work",
        )
        assertEquals(listOf(Paths.get("C:\\Users\\Mum\\OneDrive - Work")), roots)
    }

    @Test
    fun `leaves out a variable that is not set`() {
        assertEquals(emptyList(), syncRootsOf())
    }

    @Test
    fun `drops relative values`() {
        val roots = syncRootsOf(
            "OneDrive" to "OneDrive",
            "OneDriveConsumer" to "\\Users\\Mum\\OneDrive",
            "OneDriveCommercial" to "C:\\Users\\Mum\\OneDrive - Work",
        )
        assertEquals(listOf(Paths.get("C:\\Users\\Mum\\OneDrive - Work")), roots)
    }

    @Test
    fun `gives one entry for two variables naming the same folder`() {
        val roots = syncRootsOf(
            "OneDrive" to "C:\\Users\\Mum\\OneDrive",
            "OneDriveConsumer" to "C:\\Users\\Mum\\Other\\..\\OneDrive",
        )
        assertEquals(listOf(Paths.get("C:\\Users\\Mum\\OneDrive")), roots)
    }

    @Test
    fun `gives the roots normalised`() {
        val roots = syncRootsOf("OneDrive" to "C:\\Users\\Mum\\Other\\..\\OneDrive")
        assertEquals(listOf(Paths.get("C:\\Users\\Mum\\OneDrive")), roots)
    }
}
