package photopher.tools.perfreport

import kotlinx.coroutines.runBlocking
import photopher.core.files.DirEntry
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.ports.FileSystemPort
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

class CountingFilesTest {
    private val path: Path = Paths.get("").toAbsolutePath().resolve("counting-files-test")

    private class Stub : FileSystemPort {
        override suspend fun list(dir: Path): ListResult = ListResult.Absent
        override suspend fun attributes(path: Path): FileResult<DirEntry> = FileResult.Absent
        override suspend fun read(path: Path): FileResult<ByteArray> = FileResult.Ok(byteArrayOf(1))
    }

    @Test
    fun `counts only reads`() = runBlocking<Unit> {
        val files = CountingFiles(Stub())
        files.list(path)
        files.attributes(path)
        assertEquals(0, files.reads)
        files.read(path)
        files.read(path)
        assertEquals(2, files.reads)
    }

    @Test
    fun `passes each call's answer through`() = runBlocking<Unit> {
        val files = CountingFiles(Stub())
        assertEquals(ListResult.Absent, files.list(path))
        assertEquals(FileResult.Absent, files.attributes(path))
        assertEquals(1, (files.read(path) as FileResult.Ok).value.size)
    }
}
