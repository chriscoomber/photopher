package photopher.platform.files

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.place.PlaceList
import photopher.core.place.UnchangedPathKeys
import photopher.platform.OsFamily
import photopher.platform.files.windows.WindowsLister
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.DosFileAttributeView
import java.nio.file.attribute.FileTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The Windows lister against real temp folders. Nothing here touches a user folder. */
@EnabledOnOs(OS.WINDOWS)
class WindowsListerTest {
    @TempDir
    lateinit var dir: Path

    private val lister = WindowsLister()
    // The temp folder is only known once the test starts, so the guard is built on first use.
    private val files by lazy {
        LocalFiles(lister, Dispatchers.IO, PlaceList(listOf(dir), UnchangedPathKeys), PlatformFiles.onlineOnlyProbe(OsFamily.WINDOWS))
    }

    private fun listed(folder: Path = dir): List<DirEntry> =
        assertIs<ListResult.Listed>(runBlocking { files.list(folder) }).entries

    private fun write(name: String, text: String = "hello", at: Path = dir): Path =
        at.resolve(name).also { Files.writeString(it, text) }

    @Test
    fun `lists each entry's size, modified time and hidden and system flags`() {
        val plain = write("plain.jpg", "12345")
        Files.setLastModifiedTime(plain, FileTime.fromMillis(1_700_000_123_456L))
        val hiddenFolder = Files.createDirectory(dir.resolve("hidden-folder"))
        Files.getFileAttributeView(hiddenFolder, DosFileAttributeView::class.java).setHidden(true)
        val system = write("system.dat")
        Files.getFileAttributeView(system, DosFileAttributeView::class.java).setSystem(true)

        val byName = listed().associateBy { it.name }
        assertEquals(setOf("plain.jpg", "hidden-folder", "system.dat"), byName.keys)
        assertEquals(DirEntry("plain.jpg", EntryKind.FILE, 5, 1_700_000_123_456L, hidden = false, system = false), byName.getValue("plain.jpg"))
        assertEquals(EntryKind.DIRECTORY, byName.getValue("hidden-folder").kind)
        assertTrue(byName.getValue("hidden-folder").hidden)
        assertTrue(byName.getValue("system.dat").system)
    }

    @Test
    fun `the listing agrees with the attributes of each path`() = runBlocking<Unit> {
        write("a.jpg", "abc")
        Files.createDirectory(dir.resolve("sub"))
        for (entry in listed()) {
            val attributes = assertIs<FileResult.Ok<DirEntry>>(files.attributes(dir.resolve(entry.name))).value
            assertEquals(entry, attributes)
            assertEquals(entry.fingerprint, attributes.fingerprint)
        }
    }

    @Test
    fun `lists and reads attributes of a file that another program holds open exclusively`() = runBlocking<Unit> {
        val file = write("held.jpg", "12345678")
        TestWindowsCalls.holdExclusively(file).use {
            val entry = listed().single()
            assertEquals(8, entry.sizeBytes)
            val attributes = assertIs<FileResult.Ok<DirEntry>>(files.attributes(file)).value
            assertEquals(entry, attributes)
        }
    }

    @Test
    fun `lists a folder whose path is longer than 260 characters`() {
        var deep = dir
        while (deep.toString().length < 320) deep = deep.resolve("a-rather-long-folder-name-" + deep.nameCount)
        Files.createDirectories(Path.of("\\\\?\\$deep"))
        write("deep.jpg", "x", Path.of("\\\\?\\$deep"))
        assertEquals(listOf("deep.jpg"), listed(deep).map { it.name })
    }

    @Test
    fun `an empty folder lists no entries`() {
        assertEquals(emptyList(), listed())
    }

    @Test
    fun `a missing folder is absent`() = runBlocking<Unit> {
        assertEquals(ListResult.Absent, files.list(dir.resolve("nothing-here")))
        assertEquals(ListResult.Absent, files.list(dir.resolve("nothing-here").resolve("deeper")))
    }

    @Test
    fun `a file given as a folder lists as absent`() = runBlocking<Unit> {
        // The guard asks for the entry first: a file is no folder, so nothing is listed and the folder counts as gone.
        assertEquals(ListResult.Absent, files.list(write("file.txt")))
    }

    @Test
    fun `a folder the user may not list is not allowed`() = runBlocking<Unit> {
        val locked = Files.createDirectory(dir.resolve("locked"))
        val user = System.getProperty("user.name")
        val denied = ProcessBuilder("icacls", locked.toString(), "/deny", "$user:(RD)").redirectErrorStream(true).start().let { it.inputStream.readAllBytes(); it.waitFor() }
        assumeTrue(denied == 0, "this machine does not allow changing a folder's permissions")
        try {
            assertEquals(ListResult.NotAllowed, files.list(locked))
        } finally {
            ProcessBuilder("icacls", locked.toString(), "/remove:d", user).redirectErrorStream(true).start().let { it.inputStream.readAllBytes(); it.waitFor() }
        }
    }

    @Test
    fun `a junction is listed as a link`() {
        val target = Files.createDirectory(dir.resolve("target"))
        val junction = dir.resolve("junction")
        val made = ProcessBuilder("cmd", "/c", "mklink", "/J", junction.toString(), target.toString()).redirectErrorStream(true).start()
            .let { it.inputStream.readAllBytes(); it.waitFor() }
        assertEquals(0, made, "mklink /J failed")
        assertEquals(EntryKind.LINK, listed().single { it.name == "junction" }.kind)
        assertEquals(EntryKind.DIRECTORY, listed().single { it.name == "target" }.kind)
    }

    private fun symlinkOrSkip(link: Path, target: Path) {
        try {
            Files.createSymbolicLink(link, target)
        } catch (e: Exception) {
            assumeTrue(false, "symbolic links need Developer Mode or administrator rights on this machine")
        }
    }

    @Test
    fun `a symbolic link to a file is listed as a link`() {
        val target = write("target.jpg")
        symlinkOrSkip(dir.resolve("link.jpg"), target)
        assertEquals(EntryKind.LINK, listed().single { it.name == "link.jpg" }.kind)
    }

    @Test
    fun `a symbolic link to a folder is listed as a link`() {
        val target = Files.createDirectory(dir.resolve("target"))
        symlinkOrSkip(dir.resolve("link"), target)
        assertEquals(EntryKind.LINK, listed().single { it.name == "link" }.kind)
    }

    // NTFS refuses a tag without the high bit here (error 4392); this one is unregistered, so no filter handles it.
    private val thirdPartyTag = 0x8000F001.toInt()

    private fun tagOrSkip(path: Path) {
        val refused = TestWindowsCalls.setReparseTag(path, thirdPartyTag)
        assumeTrue(refused == null, "Windows refused the test reparse tag (error $refused)")
    }

    @Test
    fun `a file with a non-link reparse tag is listed as an ordinary file`() {
        val file = write("tagged.jpg", "123456")
        tagOrSkip(file)
        val entry = listed().single()
        assertEquals(EntryKind.FILE, entry.kind)
        assertEquals(6, entry.sizeBytes)
    }

    @Test
    fun `a folder with a non-link reparse tag is listed as an ordinary directory`() {
        val folder = Files.createDirectory(dir.resolve("tagged"))
        tagOrSkip(folder)
        assertEquals(EntryKind.DIRECTORY, listed().single().kind)
    }

    @Test
    fun `reading a file with a non-link reparse tag is a plain failure`() = runBlocking<Unit> {
        val file = write("tagged.jpg", "123456")
        tagOrSkip(file)
        // Windows refuses to open such a file, so the read is a plain failure, not an exception and not an empty file.
        assertIs<FileResult.Failed>(files.read(file))
        Unit
    }

    @Test
    fun `listing a folder with a non-link reparse tag is a plain failure`() = runBlocking<Unit> {
        val folder = Files.createDirectory(dir.resolve("tagged"))
        tagOrSkip(folder)
        // Windows refuses to list such a folder (error 1920): a failure the walker counts as a folder it could not list.
        assertIs<ListResult.Failed>(files.list(folder))
        Unit
    }

    @Test
    fun `the attributes of a drive root are a directory`() = runBlocking<Unit> {
        val root = dir.root
        val entry = assertIs<FileResult.Ok<DirEntry>>(files.attributes(root)).value
        assertEquals(EntryKind.DIRECTORY, entry.kind)
        assertEquals(0, entry.sizeBytes)
    }

    @Test
    fun `each listed entry keeps the raw attribute bits and reparse tag it came from`() {
        write("a.jpg")
        val junctionTarget = Files.createDirectory(dir.resolve("target"))
        ProcessBuilder("cmd", "/c", "mklink", "/J", dir.resolve("junction").toString(), junctionTarget.toString()).redirectErrorStream(true).start()
            .let { it.inputStream.readAllBytes(); it.waitFor() }
        val raw = assertIs<RawListResult.Listed>(lister.list(dir)).entries.associateBy { it.entry.name }
        assertEquals(0, raw.getValue("a.jpg").raw!!.attributeBits and WindowsFileAttributes.DIRECTORY)
        assertTrue(raw.getValue("target").raw!!.attributeBits and WindowsFileAttributes.DIRECTORY != 0)
        assertEquals(WindowsFileAttributes.TAG_MOUNT_POINT, raw.getValue("junction").raw!!.reparseTag)
        assertEquals(0, raw.getValue("a.jpg").raw!!.reparseTag)
    }
}
