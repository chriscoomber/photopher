package photopher.platform.files

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import photopher.core.files.EntryKind
import photopher.core.files.ListResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PortableListerTest {
    @TempDir
    lateinit var dir: Path

    private val lister = PortableLister()

    private fun entries() = assertIs<RawListResult.Listed>(lister.list(dir)).entries.map { it.entry }.associateBy { it.name }

    @Test
    fun `lists files and folders with their sizes and times`() {
        val file = dir.resolve("a.jpg").also { Files.writeString(it, "1234") }
        Files.setLastModifiedTime(file, FileTime.fromMillis(1_700_000_000_000))
        Files.createDirectory(dir.resolve("sub"))
        val byName = entries()
        assertEquals(EntryKind.FILE, byName.getValue("a.jpg").kind)
        assertEquals(4, byName.getValue("a.jpg").sizeBytes)
        assertEquals(1_700_000_000_000, byName.getValue("a.jpg").modifiedAtMillis)
        assertEquals(EntryKind.DIRECTORY, byName.getValue("sub").kind)
    }

    @Test
    fun `a name starting with a dot is hidden and nothing is system`() {
        Files.writeString(dir.resolve(".secret.jpg"), "x")
        Files.writeString(dir.resolve("open.jpg"), "x")
        val byName = entries()
        assertEquals(true, byName.getValue(".secret.jpg").hidden)
        assertEquals(false, byName.getValue("open.jpg").hidden)
        assertEquals(false, byName.values.any { it.system })
    }

    @Test
    fun `a symbolic link is listed as a link`() {
        val target = dir.resolve("target.jpg").also { Files.writeString(it, "x") }
        try {
            Files.createSymbolicLink(dir.resolve("link.jpg"), target)
        } catch (e: Exception) {
            assumeTrue(false, "symbolic links need Developer Mode or administrator rights on this machine")
        }
        assertEquals(EntryKind.LINK, entries().getValue("link.jpg").kind)
    }

    @Test
    fun `a missing folder is absent`() {
        assertEquals(RawListResult.NotListed(ListResult.Absent), lister.list(dir.resolve("nothing")))
    }
}
