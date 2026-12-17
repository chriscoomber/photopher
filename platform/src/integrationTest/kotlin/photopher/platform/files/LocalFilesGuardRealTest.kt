package photopher.platform.files

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.place.PlaceList
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.platform.OsFamily
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * The guarded file port built the way the app builds it, over a real temp tree: an allowed folder, a folder
 * beside it that is not allowed, and links. Nothing here touches a user folder.
 */
@EnabledOnOs(OS.WINDOWS)
class LocalFilesGuardRealTest {
    @TempDir
    lateinit var temp: Path

    private val allowedFolder by lazy { Files.createDirectories(temp.resolve("allowed")) }
    private val otherFolder by lazy { Files.createDirectories(temp.resolve("other")) }
    private val files by lazy {
        PlatformFiles.forOs(OsFamily.WINDOWS, Dispatchers.IO, PlaceList(listOf(allowedFolder), UpperCaseUtf16PathKeys))
    }

    private fun mklinkJunction(link: Path, target: Path) {
        val made = ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), target.toString()).redirectErrorStream(true).start()
            .let { it.inputStream.readAllBytes(); it.waitFor() }
        assertEquals(0, made, "mklink /J failed")
    }

    /** Makes the symbolic link, or skips naming the real cause: Windows error 1314 means the right is not held. */
    private fun symlinkOrSkip(link: Path, target: Path) {
        try {
            Files.createSymbolicLink(link, target)
        } catch (e: FileSystemException) {
            val missingRight = e.reason?.contains("privilege", ignoreCase = true) == true
            val message = if (missingRight) "creating a symbolic link needs a right this account does not hold (Windows error 1314)"
            else "creating a symbolic link failed with an unexpected error: $e"
            assumeTrue(false, message)
        } catch (e: Exception) {
            assumeTrue(false, "creating a symbolic link failed with an unexpected error: $e")
        }
    }

    @Test
    fun `a guarded read of a file in an allowed temp folder succeeds`() = runBlocking<Unit> {
        val bytes = ByteArray(5_000) { (it * 31).toByte() }
        val file = allowedFolder.resolve("photo.jpg").also { Files.write(it, bytes) }
        assertContentEquals(bytes, assertIs<FileResult.Ok<ByteArray>>(files.read(file)).value)
    }

    @Test
    fun `a guarded read outside it is refused`() = runBlocking<Unit> {
        val outside = otherFolder.resolve("photo.jpg").also { Files.writeString(it, "not yours") }
        assertEquals(FileResult.Refused, files.read(outside))
    }

    @Test
    fun `a guarded listing outside it is refused`() = runBlocking<Unit> {
        otherFolder.resolve("photo.jpg").also { Files.writeString(it, "not yours") }
        assertEquals(ListResult.Refused, files.list(otherFolder))
    }

    @Test
    fun `a guarded listing of an allowed folder lists its entries`() = runBlocking<Unit> {
        Files.writeString(allowedFolder.resolve("a.jpg"), "x")
        Files.createDirectory(allowedFolder.resolve("sub"))
        val listed = assertIs<ListResult.Listed>(files.list(allowedFolder))
        assertEquals(setOf("a.jpg", "sub"), listed.entries.map { it.name }.toSet())
    }

    @Test
    fun `a folder that only starts like the allowed one is refused`() = runBlocking<Unit> {
        val lookalike = Files.createDirectories(temp.resolve("allowed-and-more"))
        val file = lookalike.resolve("photo.jpg").also { Files.writeString(it, "x") }
        assertEquals(FileResult.Refused, files.read(file))
        assertEquals(ListResult.Refused, files.list(lookalike))
    }

    @Test
    fun `a junction inside an allowed folder reads as absent and is not listed`() = runBlocking<Unit> {
        val target = Files.createDirectories(otherFolder.resolve("target"))
        Files.writeString(target.resolve("inside.jpg"), "x")
        val junction = allowedFolder.resolve("junction")
        mklinkJunction(junction, target)
        assertEquals(FileResult.Absent, files.read(junction))
        assertEquals(ListResult.Absent, files.list(junction))
    }

    @Test
    fun `a symbolic link to a file inside an allowed folder reads as absent`() = runBlocking<Unit> {
        val target = otherFolder.resolve("target.jpg").also { Files.writeString(it, "x") }
        val link = allowedFolder.resolve("link.jpg")
        symlinkOrSkip(link, target)
        assertEquals(FileResult.Absent, files.read(link))
    }

    @Test
    fun `a symbolic link to a folder inside an allowed folder is not listed`() = runBlocking<Unit> {
        val target = Files.createDirectories(otherFolder.resolve("target"))
        val link = allowedFolder.resolve("link")
        symlinkOrSkip(link, target)
        assertEquals(ListResult.Absent, files.list(link))
    }

    @Test
    fun `a missing file in an allowed folder reads as absent`() = runBlocking<Unit> {
        assertEquals(FileResult.Absent, files.read(allowedFolder.resolve("never-there.jpg")))
    }
}
