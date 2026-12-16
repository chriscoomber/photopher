package photopher.platform.files

import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EntryRuleTest {
    private val epochAsFileTime = 116_444_736_000_000_000L

    private fun raw(
        name: String = "a.jpg",
        attributes: Int = 0x20,
        tag: Int = 0,
        sizeHigh: Int = 0,
        sizeLow: Int = 10,
        time: Long = epochAsFileTime + 10_000L * 5_000,
    ) = RawEntry(name, attributes, tag, sizeHigh, sizeLow, time)

    private val cloudTag = 0x9000001A.toInt()

    @Test
    fun `a plain file gives a file entry with its size and time`() {
        assertEquals(DirEntry("a.jpg", EntryKind.FILE, 10, 5_000, hidden = false, system = false), EntryRule.entryOf(raw()))
    }

    @Test
    fun `a folder gives a directory entry`() {
        assertEquals(EntryKind.DIRECTORY, EntryRule.entryOf(raw(attributes = WindowsFileAttributes.DIRECTORY))!!.kind)
    }

    @Test
    fun `a symbolic link to a file is a link`() {
        val link = raw(attributes = WindowsFileAttributes.REPARSE_POINT, tag = WindowsFileAttributes.TAG_SYMLINK)
        assertEquals(EntryKind.LINK, EntryRule.entryOf(link)!!.kind)
    }

    @Test
    fun `a symbolic link to a folder is a link`() {
        val link = raw(attributes = WindowsFileAttributes.REPARSE_POINT or WindowsFileAttributes.DIRECTORY, tag = WindowsFileAttributes.TAG_SYMLINK)
        assertEquals(EntryKind.LINK, EntryRule.entryOf(link)!!.kind)
    }

    @Test
    fun `a junction is a link`() {
        val junction = raw(attributes = WindowsFileAttributes.REPARSE_POINT or WindowsFileAttributes.DIRECTORY, tag = WindowsFileAttributes.TAG_MOUNT_POINT)
        assertEquals(EntryKind.LINK, EntryRule.entryOf(junction)!!.kind)
    }

    @Test
    fun `a cloud-tagged file is an ordinary file`() {
        assertEquals(EntryKind.FILE, EntryRule.entryOf(raw(attributes = WindowsFileAttributes.REPARSE_POINT, tag = cloudTag))!!.kind)
    }

    @Test
    fun `a cloud-tagged folder is an ordinary directory`() {
        val folder = raw(attributes = WindowsFileAttributes.REPARSE_POINT or WindowsFileAttributes.DIRECTORY, tag = cloudTag)
        assertEquals(EntryKind.DIRECTORY, EntryRule.entryOf(folder)!!.kind)
    }

    @Test
    fun `a file with any other reparse tag is an ordinary file`() {
        assertEquals(EntryKind.FILE, EntryRule.entryOf(raw(attributes = WindowsFileAttributes.REPARSE_POINT, tag = 0x80000017.toInt()))!!.kind)
    }

    @Test
    fun `a folder with any other reparse tag is an ordinary directory`() {
        val folder = raw(attributes = WindowsFileAttributes.REPARSE_POINT or WindowsFileAttributes.DIRECTORY, tag = 0x80000017.toInt())
        assertEquals(EntryKind.DIRECTORY, EntryRule.entryOf(folder)!!.kind)
    }

    @Test
    fun `a tag without the reparse-point attribute is ignored`() {
        assertEquals(EntryKind.FILE, EntryRule.entryOf(raw(attributes = 0x20, tag = WindowsFileAttributes.TAG_SYMLINK))!!.kind)
    }

    @Test
    fun `the hidden bit sets the hidden flag`() {
        val entry = EntryRule.entryOf(raw(attributes = WindowsFileAttributes.HIDDEN))!!
        assertEquals(true, entry.hidden)
        assertEquals(false, entry.system)
    }

    @Test
    fun `the system bit sets the system flag`() {
        val entry = EntryRule.entryOf(raw(attributes = WindowsFileAttributes.SYSTEM))!!
        assertEquals(true, entry.system)
        assertEquals(false, entry.hidden)
    }

    @Test
    fun `the size joins the high and low halves as unsigned numbers`() {
        assertEquals((1L shl 32) or 0xFFFFFFFFL, EntryRule.entryOf(raw(sizeHigh = 1, sizeLow = -1))!!.sizeBytes)
        assertEquals(0x80000000L shl 32, EntryRule.entryOf(raw(sizeHigh = Int.MIN_VALUE, sizeLow = 0))!!.sizeBytes.let { it })
    }

    @Test
    fun `the file time converts to epoch milliseconds, rounded down`() {
        assertEquals(1_000L, EntryRule.fileTimeToMillis(epochAsFileTime + 10_000L * 1_000 + 9_999))
        assertEquals(0L, EntryRule.fileTimeToMillis(epochAsFileTime))
    }

    @Test
    fun `a file time before 1970 rounds down as NIO does`() {
        assertEquals(-1L, EntryRule.fileTimeToMillis(epochAsFileTime - 1))
        assertEquals(-1L, EntryRule.fileTimeToMillis(epochAsFileTime - 10_000))
        assertEquals(-2L, EntryRule.fileTimeToMillis(epochAsFileTime - 10_001))
    }

    @Test
    fun `dot entries give no entry`() {
        assertNull(EntryRule.entryOf(raw(name = ".")))
        assertNull(EntryRule.entryOf(raw(name = "..")))
    }
}
