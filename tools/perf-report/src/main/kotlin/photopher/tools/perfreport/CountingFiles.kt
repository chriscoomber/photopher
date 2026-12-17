package photopher.tools.perfreport

import photopher.core.files.DirEntry
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.ports.FileSystemPort
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger

/**
 * Passes every call to [delegate] and counts the reads. The scanner reports how many files it found, not how
 * many it had to read again, so the harness counts the reads itself.
 */
internal class CountingFiles(private val delegate: FileSystemPort) : FileSystemPort {
    private val readCount = AtomicInteger()

    /** How many times [read] has been called. */
    val reads: Int get() = readCount.get()

    override suspend fun list(dir: Path): ListResult = delegate.list(dir)

    override suspend fun attributes(path: Path): FileResult<DirEntry> = delegate.attributes(path)

    override suspend fun read(path: Path): FileResult<ByteArray> {
        readCount.incrementAndGet()
        return delegate.read(path)
    }
}
