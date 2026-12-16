package photopher.platform.files

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.FileSystemPort
import photopher.core.ports.OnlineOnlyProbe
import photopher.core.ports.RawAttributeBits
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path

/**
 * The file-system port's implementation: a [Lister] plus NIO reads; every call switches to [io]. It is
 * also the guard in front of the user's files:
 *
 * - [list] and [read] refuse (`Refused`) any path outside [allowed], without asking the lister;
 * - a link is never listed or read (it gives Absent);
 * - a file or folder the [probe] says is stored only online is never opened, so never downloaded: a file
 *   gives Absent, a folder gives `OnlineOnlyFolder`;
 * - [attributes] is not guarded and reads no content, so a caller can check a place before it is allowed.
 *
 * Blocking calls cannot be interrupted, so cancelling a caller waits for the call in progress.
 *
 * [allowed] and [probe] have no defaults: a default that let everything through would switch the guard off
 * silently.
 *
 * @param maxReadBytes the largest file [read] will load; a constructor parameter so the "too large" branch is testable
 */
internal class LocalFiles(
    private val lister: Lister,
    private val io: CoroutineDispatcher,
    allowed: AllowedPlaces,
    private val probe: OnlineOnlyProbe,
    private val maxReadBytes: Long = Int.MAX_VALUE - 8L,
) : FileSystemPort {
    private val guard = PlaceGuard(allowed)

    override suspend fun list(dir: Path): ListResult {
        if (!guard.permits(dir)) return ListResult.Refused
        return withContext(io) {
            when (val own = lister.entry(dir)) {
                FileResult.Absent -> ListResult.Absent
                FileResult.NotAllowed -> ListResult.NotAllowed
                FileResult.Refused -> ListResult.Refused
                is FileResult.Failed -> ListResult.Failed(own.reason)
                is FileResult.Ok -> listFolder(dir, own.value)
            }
        }
    }

    /** [own] is the folder's own entry: a link or a file is no folder to list, and an online-only one is left alone. */
    private fun listFolder(dir: Path, own: ListedEntry): ListResult = when {
        own.entry.kind != EntryKind.DIRECTORY -> ListResult.Absent
        probe.isOnlineOnly(dir, own.entry.kind, bitsOf(own)) -> ListResult.OnlineOnlyFolder
        else -> when (val raw = lister.list(dir)) {
            is RawListResult.Listed -> ListResult.Listed(raw.entries.map { withOnlineOnly(dir.resolve(it.entry.name), it) })
            is RawListResult.NotListed -> raw.problem
        }
    }

    override suspend fun attributes(path: Path): FileResult<DirEntry> = withContext(io) {
        when (val result = lister.entry(path)) {
            is FileResult.Ok -> FileResult.Ok(withOnlineOnly(path, result.value))
            FileResult.Absent -> FileResult.Absent
            FileResult.NotAllowed -> FileResult.NotAllowed
            FileResult.Refused -> FileResult.Refused
            is FileResult.Failed -> result
        }
    }

    override suspend fun read(path: Path): FileResult<ByteArray> {
        if (!guard.permits(path)) return FileResult.Refused
        return withContext(io) {
            // The size comes from the entry first, so a huge file is refused before anything is allocated.
            val own = when (val result = lister.entry(path)) {
                FileResult.Absent -> return@withContext FileResult.Absent
                FileResult.NotAllowed -> return@withContext FileResult.NotAllowed
                FileResult.Refused -> return@withContext FileResult.Refused
                is FileResult.Failed -> return@withContext result
                is FileResult.Ok -> result.value
            }
            if (own.entry.kind == EntryKind.LINK) return@withContext FileResult.Absent
            if (probe.isOnlineOnly(path, own.entry.kind, bitsOf(own))) return@withContext FileResult.Absent
            if (own.entry.sizeBytes > maxReadBytes) return@withContext FileResult.Failed("too large to read")
            readBytes(path)
        }
    }

    private fun readBytes(path: Path): FileResult<ByteArray> = try {
        FileResult.Ok(Files.readAllBytes(path))
    } catch (_: NoSuchFileException) {
        FileResult.Absent
    } catch (_: AccessDeniedException) {
        FileResult.NotAllowed
    } catch (e: IOException) {
        FileResult.Failed(e.message ?: e::class.java.simpleName)
    }

    private fun bitsOf(listed: ListedEntry): RawAttributeBits? = listed.raw?.let { RawAttributeBits(it.attributeBits) }

    /** [listed], found at [at], as a core entry flagged when it is stored only online. */
    private fun withOnlineOnly(at: Path, listed: ListedEntry): DirEntry =
        listed.entry.copy(onlineOnly = probe.isOnlineOnly(at, listed.entry.kind, bitsOf(listed)))
}
