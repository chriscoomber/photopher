package photopher.platform.windows

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.KnownFolders
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.nio.file.Paths

/**
 * The Windows known folders (Pictures, Desktop, Downloads) from `SHGetKnownFolderPath`, which does not check
 * that a folder exists (that could block on a network share; existence is the caller's check). Sync roots
 * come from the OneDrive environment variables, read through [env] so tests pass their own. The system
 * calls block, so they run on [io].
 */
internal class WindowsKnownFolders(
    private val io: CoroutineDispatcher,
    private val env: (String) -> String?,
    private val libraries: Lazy<SystemLibraries> = lazy { SystemLibraries() },
) : KnownFolders {
    override suspend fun suggested(): List<KnownFolder> = withContext(io) {
        KINDS.mapNotNull { (kind, id) ->
            libraries.value.knownFolderPath(id)?.let { KnownFolder(kind, Paths.get(it).toAbsolutePath().normalize()) }
        }
    }

    override suspend fun syncRoots(): List<Path> = SYNC_ROOT_VARIABLES
        .mapNotNull { env(it) }
        .filter { it.isNotBlank() }
        .mapNotNull { text -> try { Paths.get(text) } catch (_: InvalidPathException) { null } }
        .filter { it.isAbsolute }
        .map { it.normalize() }
        .distinct()

    override suspend fun pictures(): Path? = suggested().firstOrNull { it.kind == KnownFolderKind.PICTURES }?.path

    private companion object {
        val KINDS = listOf(
            KnownFolderKind.PICTURES to KnownFolderGuids.PICTURES,
            KnownFolderKind.DESKTOP to KnownFolderGuids.DESKTOP,
            KnownFolderKind.DOWNLOADS to KnownFolderGuids.DOWNLOADS,
        )
        val SYNC_ROOT_VARIABLES = listOf("OneDrive", "OneDriveConsumer", "OneDriveCommercial")
    }
}
