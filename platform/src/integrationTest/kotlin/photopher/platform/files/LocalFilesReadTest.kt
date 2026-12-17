package photopher.platform.files

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import photopher.core.files.FileResult
import photopher.core.place.PlaceList
import photopher.core.place.UnchangedPathKeys
import photopher.platform.OsFamily
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

class LocalFilesReadTest {
    @TempDir
    lateinit var dir: Path

    // The temp folder is only known once the test starts, so the guard is built on first use.
    private val files by lazy {
        LocalFiles(
            PortableLister(), Dispatchers.IO, PlaceList(listOf(dir), UnchangedPathKeys),
            PlatformFiles.onlineOnlyProbe(OsFamily.of(System.getProperty("os.name"))),
        )
    }

    @Test
    fun `reading gives the whole file's bytes`() = runBlocking<Unit> {
        val bytes = ByteArray(100_000) { (it * 7).toByte() }
        val file = dir.resolve("a.bin").also { Files.write(it, bytes) }
        assertContentEquals(bytes, assertIs<FileResult.Ok<ByteArray>>(files.read(file)).value)
    }

    @Test
    fun `reading a missing file is absent`() = runBlocking<Unit> {
        assertEquals(FileResult.Absent, files.read(dir.resolve("nothing.bin")))
    }

    @Test
    fun `reading a file the user may not read is not allowed`() = runBlocking<Unit> {
        val file = dir.resolve("secret.bin").also { Files.writeString(it, "x") }
        val isWindows = System.getProperty("os.name").startsWith("Windows")
        assumeTrue(isWindows, "denying a file needs the Windows permission tool")
        val user = System.getProperty("user.name")
        fun icacls(vararg args: String) = ProcessBuilder("icacls", file.toString(), *args).redirectErrorStream(true).start().let { it.inputStream.readAllBytes(); it.waitFor() }
        assumeTrue(icacls("/deny", "$user:(R)") == 0, "this machine does not allow changing a file's permissions")
        try {
            assertEquals(FileResult.NotAllowed, files.read(file))
        } finally {
            icacls("/remove:d", user)
        }
    }
}
