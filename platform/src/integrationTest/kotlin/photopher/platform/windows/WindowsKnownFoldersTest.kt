package photopher.platform.windows

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import photopher.core.ports.KnownFolderKind
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Windows known-folder port against the real system. It asks the system where the folders are and checks
 * with an attribute read that they exist; nothing in them is listed or opened.
 */
@EnabledOnOs(OS.WINDOWS)
class WindowsKnownFoldersTest {
    private val folders = PlatformPorts.knownFolders(OsFamily.WINDOWS, Dispatchers.IO, System::getenv, System.getProperty("user.home"))

    @Test
    fun `the known folders of this computer come back as real, existing places`() = runBlocking<Unit> {
        val found = folders.suggested()
        assertTrue(found.isNotEmpty(), "the system gave no known folder at all")
        for (folder in found) {
            assertTrue(folder.path.isAbsolute, "${folder.kind} is not absolute: ${folder.path}")
            assertEquals(folder.path.normalize(), folder.path, "${folder.kind} is not normalised")
            assertTrue(Files.isDirectory(folder.path), "${folder.kind} is not an existing folder: ${folder.path}")
        }
    }

    @Test
    fun `the known folders come in Pictures, Desktop, Downloads order`() = runBlocking<Unit> {
        val order = listOf(KnownFolderKind.PICTURES, KnownFolderKind.DESKTOP, KnownFolderKind.DOWNLOADS)
        val kinds = folders.suggested().map { it.kind }
        assertEquals(order.filter { it in kinds }, kinds)
    }

    @Test
    fun `asking again gives the same places`() = runBlocking<Unit> {
        assertEquals(folders.suggested(), folders.suggested())
    }
}
