package photopher.platform.files

import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import photopher.platform.files.windows.WindowsLister
import photopher.platform.files.windows.WindowsRawAttributes
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.DosFileAttributeView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@EnabledOnOs(OS.WINDOWS)
class WindowsRawAttributesTest {
    @TempDir
    lateinit var dir: Path

    private val reader = WindowsRawAttributes(WindowsLister())

    @Test
    fun `reads the attribute bits of a hidden folder`() {
        val folder = Files.createDirectory(dir.resolve("h"))
        Files.getFileAttributeView(folder, DosFileAttributeView::class.java).setHidden(true)
        val raw = assertIs<RawAttributesResult.Found>(reader.read(folder)).raw
        assertTrue(raw.attributeBits and WindowsFileAttributes.HIDDEN != 0)
        assertTrue(raw.attributeBits and WindowsFileAttributes.DIRECTORY != 0)
    }

    @Test
    fun `reads the not-content-indexed bit`() {
        val folder = Files.createDirectory(dir.resolve("n"))
        val set = ProcessBuilder("attrib", "+I", folder.toString()).redirectErrorStream(true).start().let { it.inputStream.readAllBytes(); it.waitFor() }
        assertEquals(0, set)
        val raw = assertIs<RawAttributesResult.Found>(reader.read(folder)).raw
        assertTrue(raw.attributeBits and WindowsFileAttributes.NOT_CONTENT_INDEXED != 0)
    }

    @Test
    fun `a missing path is absent`() {
        assertEquals(RawAttributesResult.Absent, reader.read(dir.resolve("nothing")))
    }
}
