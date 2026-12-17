package photopher.platform.files

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.place.PlaceList
import photopher.core.place.UnchangedPathKeys
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.OnlineOnlyProbe
import photopher.core.ports.RawAttributeBits
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/** The guard in front of the file port: allowed places, links and files stored only online. Real files live in a temp folder. */
class LocalFilesGuardTest {
    @TempDir
    lateinit var dir: Path

    private val fileEntry = DirEntry("a.jpg", EntryKind.FILE, 5, 6, hidden = false, system = false)
    private val dirEntry = DirEntry("photos", EntryKind.DIRECTORY, 0, 7, hidden = false, system = false)
    private val linkEntry = DirEntry("a.jpg", EntryKind.LINK, 0, 7, hidden = false, system = false)
    private val bits = RawAttributes(0x20, 0)

    /** A lister that answers from fixed values and counts how often it was asked. */
    private class CountingLister(
        var listing: RawListResult = RawListResult.Listed(emptyList()),
        var entry: FileResult<ListedEntry> = FileResult.Absent,
    ) : Lister {
        val listCalls = AtomicInteger()
        val entryCalls = AtomicInteger()
        override fun list(dir: Path): RawListResult = listing.also { listCalls.incrementAndGet() }
        override fun entry(path: Path): FileResult<ListedEntry> = entry.also { entryCalls.incrementAndGet() }
        val totalCalls get() = listCalls.get() + entryCalls.get()
    }

    private class RecordingProbe(private val answer: (Path, EntryKind, RawAttributeBits?) -> Boolean = { _, _, _ -> false }) : OnlineOnlyProbe {
        val asked = CopyOnWriteArrayList<Triple<Path, EntryKind, RawAttributeBits?>>()
        override fun isOnlineOnly(path: Path, kind: EntryKind, bits: RawAttributeBits?): Boolean {
            asked += Triple(path, kind, bits)
            return answer(path, kind, bits)
        }
    }

    private val everywhere = AllowedPlaces { true }
    private val nowhere = AllowedPlaces { false }

    private fun files(
        lister: Lister,
        allowed: AllowedPlaces = everywhere,
        probe: OnlineOnlyProbe = RecordingProbe(),
        maxReadBytes: Long = Int.MAX_VALUE - 8L,
    ) = LocalFiles(lister, Dispatchers.IO, allowed = allowed, probe = probe, maxReadBytes = maxReadBytes)

    private fun realFile(name: String = "a.jpg", bytes: ByteArray = byteArrayOf(1, 2, 3)): Path =
        dir.resolve(name).also { Files.write(it, bytes) }

    @Test
    fun `refuses a read outside the allowed places without asking the lister`() = runBlocking<Unit> {
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(fileEntry, bits)))
        val path = realFile()

        assertEquals(FileResult.Refused, files(lister, allowed = nowhere).read(path))
        assertEquals(0, lister.totalCalls)
    }

    @Test
    fun `refuses a listing outside the allowed places`() = runBlocking<Unit> {
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(dirEntry, bits)))

        assertEquals(ListResult.Refused, files(lister, allowed = nowhere).list(dir))
        assertEquals(0, lister.totalCalls)
    }

    @Test
    fun `rejects a relative path`() = runBlocking<Unit> {
        val files = files(CountingLister())
        assertFailsWith<IllegalArgumentException> { files.read(Paths.get("relative", "a.jpg")) }
        assertFailsWith<IllegalArgumentException> { files.list(Paths.get("relative")) }
        Unit
    }

    @Test
    fun `rejects a path that is not normalised`() = runBlocking<Unit> {
        val files = files(CountingLister())
        val notNormalised = dir.resolve("sub").resolve("..").resolve("a.jpg")
        assertFailsWith<IllegalArgumentException> { files.read(notNormalised) }
        assertFailsWith<IllegalArgumentException> { files.list(dir.resolve("sub").resolve("..")) }
        Unit
    }

    @Test
    fun `reads a file inside an allowed place`() = runBlocking<Unit> {
        val bytes = byteArrayOf(9, 8, 7, 6)
        val path = realFile(bytes = bytes)
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(fileEntry.copy(sizeBytes = 4), bits)))
        val allowed = PlaceList(listOf(dir), UnchangedPathKeys)

        val result = files(lister, allowed = allowed).read(path)

        assertContentEquals(bytes, assertIs<FileResult.Ok<ByteArray>>(result).value)
    }

    @Test
    fun `a path that only starts like an allowed place is refused`() = runBlocking<Unit> {
        val allowedFolder = Files.createDirectory(dir.resolve("photos"))
        val lookalike = Files.createDirectory(dir.resolve("photos2"))
        Files.write(lookalike.resolve("a.jpg"), byteArrayOf(1))
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(fileEntry, bits)))
        val files = files(lister, allowed = PlaceList(listOf(allowedFolder), UnchangedPathKeys))

        assertEquals(FileResult.Refused, files.read(lookalike.resolve("a.jpg")))
        assertEquals(ListResult.Refused, files.list(lookalike))
    }

    @Test
    fun `a link at read time gives absent and the file is not read`() = runBlocking<Unit> {
        val path = realFile()
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(linkEntry, bits)))

        assertEquals(FileResult.Absent, files(lister).read(path))
    }

    @Test
    fun `a file the probe marks as online only gives absent and is not read`() = runBlocking<Unit> {
        val path = realFile()
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(fileEntry, bits)))
        val probe = RecordingProbe { p, _, _ -> p == path }

        assertEquals(FileResult.Absent, files(lister, probe = probe).read(path))
    }

    @Test
    fun `a missing entry gives absent`() = runBlocking<Unit> {
        val path = realFile()
        val lister = CountingLister(entry = FileResult.Absent)

        assertEquals(FileResult.Absent, files(lister).read(path))
    }

    @Test
    fun `an entry the user may not read gives not allowed`() = runBlocking<Unit> {
        val path = realFile()
        val lister = CountingLister(entry = FileResult.NotAllowed)

        assertEquals(FileResult.NotAllowed, files(lister).read(path))
    }

    @Test
    fun `an entry that could not be read gives the lister's failure`() = runBlocking<Unit> {
        val path = realFile()
        val lister = CountingLister(entry = FileResult.Failed("boom"))

        assertEquals(FileResult.Failed("boom"), files(lister).read(path))
    }

    @Test
    fun `asks the probe about a file with the lister's raw bits`() = runBlocking<Unit> {
        val path = realFile()
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(fileEntry, RawAttributes(0x400020, 0))))
        val probe = RecordingProbe()

        files(lister, probe = probe).read(path)

        assertEquals(listOf(Triple(path, EntryKind.FILE, RawAttributeBits(0x400020))), probe.asked.toList())
    }

    @Test
    fun `a lister with no raw bits asks the probe with none`() = runBlocking<Unit> {
        val path = realFile()
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(fileEntry, null)))
        val probe = RecordingProbe()

        files(lister, probe = probe).read(path)

        assertEquals(listOf(Triple(path, EntryKind.FILE, null)), probe.asked.toList())
    }

    @Test
    fun `lists entries with the probe's online-only flag`() = runBlocking<Unit> {
        val here = fileEntry.copy(name = "here.jpg")
        val cloud = fileEntry.copy(name = "cloud.jpg")
        val lister = CountingLister(
            listing = RawListResult.Listed(listOf(ListedEntry(here, RawAttributes(0x20, 0)), ListedEntry(cloud, RawAttributes(0x400020, 0)))),
            entry = FileResult.Ok(ListedEntry(dirEntry, bits)),
        )
        val probe = RecordingProbe { p, _, _ -> p == dir.resolve("cloud.jpg") }

        val result = files(lister, probe = probe).list(dir)

        assertEquals(ListResult.Listed(listOf(here, cloud.copy(onlineOnly = true))), result)
        assertEquals(
            Triple(dir.resolve("cloud.jpg"), EntryKind.FILE, RawAttributeBits(0x400020)),
            probe.asked.single { it.first == dir.resolve("cloud.jpg") },
        )
    }

    @Test
    fun `a folder the probe marks as online only is reported as such and not listed`() = runBlocking<Unit> {
        val lister = CountingLister(
            listing = RawListResult.Listed(listOf(ListedEntry(fileEntry, bits))),
            entry = FileResult.Ok(ListedEntry(dirEntry, RawAttributes(0x400010, 0))),
        )
        val probe = RecordingProbe { p, kind, _ -> p == dir && kind == EntryKind.DIRECTORY }

        assertEquals(ListResult.OnlineOnlyFolder, files(lister, probe = probe).list(dir))
        assertEquals(0, lister.listCalls.get())
    }

    @Test
    fun `a folder that is a link is not listed`() = runBlocking<Unit> {
        val lister = CountingLister(
            listing = RawListResult.Listed(listOf(ListedEntry(fileEntry, bits))),
            entry = FileResult.Ok(ListedEntry(linkEntry, bits)),
        )

        assertEquals(ListResult.Absent, files(lister).list(dir))
        assertEquals(0, lister.listCalls.get())
    }

    @Test
    fun `a listing of a path that is a file gives absent and lists nothing`() = runBlocking<Unit> {
        val lister = CountingLister(
            listing = RawListResult.Listed(listOf(ListedEntry(fileEntry, bits))),
            entry = FileResult.Ok(ListedEntry(fileEntry.copy(name = "photos"), bits)),
        )

        assertEquals(ListResult.Absent, files(lister).list(dir))
        assertEquals(0, lister.listCalls.get())
    }

    @Test
    fun `a folder with no entry of its own gives absent when listed`() = runBlocking<Unit> {
        val lister = CountingLister(listing = RawListResult.Listed(listOf(ListedEntry(fileEntry, bits))), entry = FileResult.Absent)

        assertEquals(ListResult.Absent, files(lister).list(dir))
        assertEquals(0, lister.listCalls.get())
    }

    @Test
    fun `attributes answer outside the allowed places`() = runBlocking<Unit> {
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(fileEntry, bits)))

        assertEquals(FileResult.Ok(fileEntry), files(lister, allowed = nowhere).attributes(dir.resolve("a.jpg")))
    }

    @Test
    fun `attributes carry the online-only flag`() = runBlocking<Unit> {
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(fileEntry, RawAttributes(0x400020, 0))))
        val probe = RecordingProbe { _, _, _ -> true }

        assertEquals(FileResult.Ok(fileEntry.copy(onlineOnly = true)), files(lister, probe = probe).attributes(dir.resolve("a.jpg")))
    }

    @Test
    fun `a file larger than the limit is not read`() = runBlocking<Unit> {
        val path = realFile(bytes = ByteArray(11))
        val lister = CountingLister(entry = FileResult.Ok(ListedEntry(fileEntry.copy(sizeBytes = 11), bits)))

        assertEquals(FileResult.Failed("too large to read"), files(lister, maxReadBytes = 10).read(path))
    }
}
