package photopher.platform.files

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocalFilesTest {
    private val root: Path = Paths.get("").toAbsolutePath()
    private val entryA = DirEntry("a.jpg", EntryKind.FILE, 5, 6, hidden = false, system = false)
    private val entryB = DirEntry("b", EntryKind.DIRECTORY, 0, 7, hidden = true, system = false)

    private class FakeLister(
        var listing: RawListResult = RawListResult.Listed(emptyList()),
        var entry: FileResult<ListedEntry> = FileResult.Absent,
    ) : Lister {
        var threadSeen: String? = null
        override fun list(dir: Path): RawListResult = listing.also { threadSeen = Thread.currentThread().name }
        override fun entry(path: Path): FileResult<ListedEntry> = entry.also { threadSeen = Thread.currentThread().name }
    }

    private val raw = RawAttributes(0x20, 0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun TestScope.dispatcher(): CoroutineDispatcher = StandardTestDispatcher(testScheduler)

    @Test
    fun `a listing gives the lister's entries in order without their raw bits`() = runTest {
        val lister = FakeLister(listing = RawListResult.Listed(listOf(ListedEntry(entryB, raw), ListedEntry(entryA, raw))))
        val result = LocalFiles(lister, dispatcher()).list(root)
        assertEquals(ListResult.Listed(listOf(entryB, entryA)), result)
    }

    @Test
    fun `a folder the lister could not list gives the lister's problem unchanged`() = runTest {
        val lister = FakeLister(listing = RawListResult.NotListed(ListResult.NotAllowed))
        assertEquals(ListResult.NotAllowed, LocalFiles(lister, dispatcher()).list(root))
    }

    @Test
    fun `attributes give the lister's entry`() = runTest {
        val lister = FakeLister(entry = FileResult.Ok(ListedEntry(entryA, raw)))
        assertEquals(FileResult.Ok(entryA), LocalFiles(lister, dispatcher()).attributes(root.resolve("a.jpg")))
    }

    @Test
    fun `a file larger than the read limit fails as too large to read without being read`() = runBlocking {
        // The path does not exist: had the file been read, the result would be Absent.
        val lister = FakeLister(entry = FileResult.Ok(ListedEntry(entryA.copy(sizeBytes = 11), raw)))
        val files = LocalFiles(lister, kotlinx.coroutines.Dispatchers.IO, maxReadBytes = 10)
        assertEquals(FileResult.Failed("too large to read"), files.read(root.resolve("does-not-exist.jpg")))
    }

    @Test
    fun `every call runs on the IO context`() = runBlocking {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "fake-io") }
        try {
            val lister = FakeLister(entry = FileResult.Ok(ListedEntry(entryA, raw)))
            val files = LocalFiles(lister, executor.asCoroutineDispatcher())
            files.list(root)
            assertTrue(lister.threadSeen!!.startsWith("fake-io"))
            lister.threadSeen = null
            files.attributes(root)
            assertTrue(lister.threadSeen!!.startsWith("fake-io"))
            lister.threadSeen = null
            files.read(root.resolve("missing.bin"))
            assertTrue(lister.threadSeen!!.startsWith("fake-io"))
        } finally {
            executor.shutdown()
        }
    }
}
