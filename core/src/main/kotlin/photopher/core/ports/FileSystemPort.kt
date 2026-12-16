package photopher.core.ports

import photopher.core.files.DirEntry
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import java.nio.file.Path

/**
 * The only way the app lists and reads the user's files. Every function switches to the IO context
 * itself. Nothing here follows a link while listing; reads follow NIO's defaults until the guard
 * arrives. Expected failures are results, never exceptions.
 */
interface FileSystemPort {
    /**
     * The folder's entries, "." and ".." left out. [dir] must be absolute and normalised
     * (`IllegalArgumentException` otherwise: a programming error).
     */
    suspend fun list(dir: Path): ListResult

    /** The entry for [path] itself, from the same data a listing gives. Opens nothing. */
    suspend fun attributes(path: Path): FileResult<DirEntry>

    /** The whole file's bytes. */
    suspend fun read(path: Path): FileResult<ByteArray>
}
