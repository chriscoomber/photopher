package photopher.platform.windows

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import photopher.core.ports.KnownFolderKind
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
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

    @Test
    fun `the folder string is freed after every successful lookup`() = runBlocking<Unit> {
        val libraries = SystemLibraries()
        val returnedBySuccessfulLookups = CopyOnWriteArrayList<Long>()
        val freed = CopyOnWriteArrayList<Long>()
        val counting = WindowsKnownFolders(
            io = Dispatchers.IO,
            env = System::getenv,
            libraries = lazyOf(libraries),
            lookup = { id: Guid, out: MemorySegment ->
                libraries.lookUpKnownFolder(id, out).also { result ->
                    if (result == 0) returnedBySuccessfulLookups += out.get(ValueLayout.ADDRESS, 0).address()
                }
            },
            freeTaskMemory = { address: MemorySegment ->
                freed += address.address()
                libraries.freeTaskMemory(address)
            },
        )

        repeat(100) { counting.suggested() }

        assertTrue(returnedBySuccessfulLookups.isNotEmpty(), "no lookup succeeded, so there is nothing to free")
        assertEquals(returnedBySuccessfulLookups.size, freed.size, "every successful lookup frees its string exactly once")
        assertEquals(returnedBySuccessfulLookups.toList(), freed.toList(), "each freed address is the one the lookup returned")
    }
}
