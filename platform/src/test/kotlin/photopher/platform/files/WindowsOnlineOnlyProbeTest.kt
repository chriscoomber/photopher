package photopher.platform.files

import photopher.core.files.EntryKind
import photopher.core.ports.RawAttributeBits
import photopher.platform.OsFamily
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Windows rule for "stored only online", from attribute bits already read. Pure: it asks the system nothing. */
class WindowsOnlineOnlyProbeTest {
    private val probe = PlatformFiles.onlineOnlyProbe(OsFamily.WINDOWS)
    private val somePath: Path = Paths.get("").toAbsolutePath().resolve("entry")
    private val archive = 0x20

    private fun isOnlineOnly(kind: EntryKind, bits: Int?) = probe.isOnlineOnly(somePath, kind, bits?.let(::RawAttributeBits))

    @Test
    fun `a file recalled on data access is online only`() {
        assertTrue(isOnlineOnly(EntryKind.FILE, archive or WindowsFileAttributes.RECALL_ON_DATA_ACCESS))
    }

    @Test
    fun `a file recalled on open is online only`() {
        assertTrue(isOnlineOnly(EntryKind.FILE, archive or WindowsFileAttributes.RECALL_ON_OPEN))
    }

    @Test
    fun `an offline file is online only`() {
        assertTrue(isOnlineOnly(EntryKind.FILE, archive or WindowsFileAttributes.OFFLINE))
    }

    @Test
    fun `an ordinary file is on this computer`() {
        assertFalse(isOnlineOnly(EntryKind.FILE, archive))
    }

    @Test
    fun `a folder recalled on data access is online only`() {
        assertTrue(isOnlineOnly(EntryKind.DIRECTORY, WindowsFileAttributes.DIRECTORY or WindowsFileAttributes.RECALL_ON_DATA_ACCESS))
    }

    @Test
    fun `a folder with only the offline bit is not online only`() {
        assertFalse(isOnlineOnly(EntryKind.DIRECTORY, WindowsFileAttributes.DIRECTORY or WindowsFileAttributes.OFFLINE))
    }

    @Test
    fun `a folder with only the recall on open bit is not online only`() {
        assertFalse(isOnlineOnly(EntryKind.DIRECTORY, WindowsFileAttributes.DIRECTORY or WindowsFileAttributes.RECALL_ON_OPEN))
    }

    @Test
    fun `an entry with no bits is on this computer`() {
        assertFalse(isOnlineOnly(EntryKind.FILE, null))
        assertFalse(isOnlineOnly(EntryKind.DIRECTORY, null))
    }

    @Test
    fun `a link is never online only`() {
        val everyBit = WindowsFileAttributes.RECALL_ON_DATA_ACCESS or WindowsFileAttributes.RECALL_ON_OPEN or WindowsFileAttributes.OFFLINE
        assertFalse(isOnlineOnly(EntryKind.LINK, everyBit or WindowsFileAttributes.REPARSE_POINT))
    }
}
