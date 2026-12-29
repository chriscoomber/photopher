package photopher.data.settings

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import photopher.core.ports.SaveResult
import photopher.core.ports.SettingsFile
import photopher.core.ports.SettingsLoad
import photopher.core.settings.Settings
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
import java.nio.file.StandardOpenOption.WRITE

/**
 * The settings as a small JSON file at [path], in a folder that exists. Reads and writes run on [io].
 *
 * A save writes a temporary file beside it, flushes that to the disk and moves it over the old one in one step, so a
 * crash or a power cut leaves either the old settings or the new ones.
 *
 * @param write writes the bytes to a file and flushes them; replaceable so tests can make it fail
 * @param freeBytes the room left on the disk of a folder; replaceable for the same reason
 */
class SettingsJsonFile(
    private val path: Path,
    private val io: CoroutineDispatcher,
    private val write: (Path, ByteArray) -> Unit = ::writeFlushed,
    private val freeBytes: (Path) -> Long = { Files.getFileStore(it).usableSpace },
) : SettingsFile {
    private val folder: Path = path.toAbsolutePath().parent
    private val temporary: Path = folder.resolve("${path.fileName}.tmp")

    // Unknown keys are ignored because a later version, or the other edition, may have written settings of its own.
    // For the same reason a choice this version doesn't know gives that setting its default, and the others are kept.
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true; prettyPrint = true }

    override suspend fun load(): SettingsLoad = withContext(io) {
        try {
            SettingsLoad.Ok(json.decodeFromString<Settings>(Files.readString(path)))
        } catch (_: NoSuchFileException) {
            SettingsLoad.Missing
        } catch (e: IOException) {
            // It includes text that isn't UTF-8, as well as a file Windows won't let us open.
            SettingsLoad.Damaged(e.toString())
        } catch (e: IllegalArgumentException) {
            // Both of the library's documented failures: text that isn't JSON, and JSON that doesn't make a Settings.
            SettingsLoad.Damaged(e.toString())
        }
    }

    override suspend fun save(settings: Settings): SaveResult<Unit> = withContext(io) {
        val bytes = json.encodeToString(settings).encodeToByteArray()
        try {
            write(temporary, bytes)
            Files.move(temporary, path, ATOMIC_MOVE) // on Windows and on Unix this replaces the file already there
            SaveResult.Ok(Unit)
        } catch (e: IOException) {
            val full = isFull(bytes.size)
            deleteTemporary(e)
            if (full) SaveResult.DiskFull else throw e
        }
    }

    /** Whether the disk has no room for [size] bytes: an IOException says so only in the system's own language. */
    private fun isFull(size: Int): Boolean = try {
        freeBytes(folder) < size
    } catch (_: IOException) {
        false
    }

    private fun deleteTemporary(failure: IOException) {
        try {
            Files.deleteIfExists(temporary)
        } catch (e: IOException) {
            // A file left behind does no harm: the next save writes over it. The first failure is the one to tell.
            failure.addSuppressed(e)
        }
    }
}

private fun writeFlushed(target: Path, bytes: ByteArray) {
    FileChannel.open(target, CREATE, WRITE, TRUNCATE_EXISTING).use { channel ->
        val buffer = ByteBuffer.wrap(bytes)
        while (buffer.hasRemaining()) channel.write(buffer)
        channel.force(true)
    }
}
