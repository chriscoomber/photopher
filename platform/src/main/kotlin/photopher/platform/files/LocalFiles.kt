package photopher.platform.files

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import photopher.core.files.DirEntry
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.ports.FileSystemPort
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path

/**
 * The file-system port's implementation: a [Lister] plus NIO reads; every call switches to [io].
 * Blocking calls cannot be interrupted, so cancelling a caller waits for the call in progress.
 *
 * @param maxReadBytes the largest file [read] will load; a constructor parameter so the "too large" branch is testable
 */
internal class LocalFiles(
    private val lister: Lister,
    private val io: CoroutineDispatcher,
    private val maxReadBytes: Long = Int.MAX_VALUE - 8L,
) : FileSystemPort {
    override suspend fun list(dir: Path): ListResult {
        WindowsPaths.requireAbsoluteAndNormalised(dir)
        return withContext(io) {
            when (val raw = lister.list(dir)) {
                is RawListResult.Listed -> ListResult.Listed(raw.entries.map { it.entry })
                is RawListResult.NotListed -> raw.problem
            }
        }
    }

    override suspend fun attributes(path: Path): FileResult<DirEntry> = withContext(io) { entryOf(path) }

    override suspend fun read(path: Path): FileResult<ByteArray> = withContext(io) {
        // The size comes from the entry first, so a huge file is refused before anything is allocated.
        val entry = entryOf(path)
        if (entry is FileResult.Ok && entry.value.sizeBytes > maxReadBytes) {
            return@withContext FileResult.Failed("too large to read")
        }
        try {
            FileResult.Ok(Files.readAllBytes(path))
        } catch (_: NoSuchFileException) {
            FileResult.Absent
        } catch (_: AccessDeniedException) {
            FileResult.NotAllowed
        } catch (e: IOException) {
            FileResult.Failed(e.message ?: e::class.java.simpleName)
        } catch (e: OutOfMemoryError) {
            FileResult.Failed("too large to read")
        }
    }

    private fun entryOf(path: Path): FileResult<DirEntry> = when (val result = lister.entry(path)) {
        is FileResult.Ok -> FileResult.Ok(result.value.entry)
        FileResult.Absent -> FileResult.Absent
        FileResult.NotAllowed -> FileResult.NotAllowed
        is FileResult.Failed -> result
    }
}
