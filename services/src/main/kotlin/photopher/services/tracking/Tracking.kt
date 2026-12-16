package photopher.services.tracking

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.library.TrackedFolder
import photopher.core.place.PathKey
import photopher.core.place.PathKeyPolicy
import photopher.core.place.TrackedFolderId
import photopher.core.place.covers
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.Clock
import photopher.core.ports.DriveDetails
import photopher.core.ports.DriveInfo
import photopher.core.ports.FileSystemPort
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolders
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules
import photopher.core.tracking.NewTrackedFolder
import photopher.core.tracking.Suggestion
import java.nio.file.Path
import kotlin.time.Duration.Companion.seconds

/** What Welcome needs of tracking. */
interface FolderTracking {
    /** The folders to offer on Welcome, with their names filled in. */
    suspend fun suggestions(): List<Suggestion>

    /**
     * Tracks [chosen] in one catalog transaction (with the Welcome flag when [completingWelcome]),
     * then adds them to the allowed places, before returning. DiskFull changes nothing.
     */
    suspend fun addSuggested(chosen: List<Suggestion>, completingWelcome: Boolean): SaveResult<List<TrackedFolderId>>
}

/**
 * Decides which folders are tracked: offers the system's known folders, records the chosen ones, and keeps
 * the allowed places in step. It is the only code that writes [allowed].
 *
 * The checks behind [suggestions] run in a scope owned by this class, not the caller's: a folder redirected
 * to a network share that can't be reached can block a system call for tens of seconds, and a blocked call
 * can't be cancelled, only stopped being waited for. That scope lives as long as the app and is never
 * cancelled; a blocked check ends when its call returns and its result is ignored.
 */
class Tracking(
    private val knownFolders: KnownFolders,
    private val files: FileSystemPort,
    private val drives: DriveInfo,
    private val catalogReader: CatalogReader,
    private val catalogWriter: CatalogWriter,
    private val allowed: AllowedPlaceSet,
    private val pathKeys: PathKeyPolicy,
    private val clock: Clock,
    private val io: CoroutineDispatcher,
) : FolderTracking {
    private val checkScope = CoroutineScope(SupervisorJob() + io)
    private val rule = SuggestionRule(pathKeys)
    private val reachedByOuter = ReachedByOuter(files)

    /** Loads every tracked folder's path into the allowed places. Called once at start-up, before any read. */
    suspend fun loadAllowedPlaces() {
        allowed.replaceAll(catalogReader.trackedFolders().map { Path.of(it.path) })
    }

    override suspend fun suggestions(): List<Suggestion> = withContext(io) {
        val known = finishedWithin(listOf(checkScope.async { knownFolders.suggested() })).single()
            ?: return@withContext emptyList()
        val kept = rule.keep(known, knownFolders.syncRoots())

        // One shared deadline for every folder check; only checks that are complete at the deadline count.
        val checked = finishedWithin(kept.map { folder -> checkScope.async { check(folder) } })
        val usable = checked.filterNotNull()

        val namer = SuggestionNamer(catalogReader.trackedFolders().map { it.name })
        usable.map { (folder, drive) -> Suggestion(folder.kind, folder.path, namer.nameFor(folder.path), drive) }
    }

    /** The folder with its drive when it is a real folder (not a link or file) on a readable drive. */
    private suspend fun check(folder: KnownFolder): Pair<KnownFolder, DriveDetails>? {
        val entry = (files.attributes(folder.path) as? FileResult.Ok)?.value ?: return null
        if (entry.kind != EntryKind.DIRECTORY) return null
        val drive = drives.driveAt(folder.path) ?: return null
        return folder to drive
    }

    /**
     * Waits for [calls] up to the check limit, then returns each result that is complete by then, in order,
     * and null for the rest. Never waits past the limit, even for a call that ignores cancellation.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun <T> finishedWithin(calls: List<Deferred<T>>): List<T?> {
        // join, not await: a failed call must not hide the others, and it is rethrown when read below.
        withTimeoutOrNull(CHECK_LIMIT_SECONDS.seconds) { calls.joinAll() }
        return calls.map { if (it.isCompleted) it.getCompleted() else null }
    }

    override suspend fun addSuggested(chosen: List<Suggestion>, completingWelcome: Boolean): SaveResult<List<TrackedFolderId>> =
        withContext(io) {
            val existing = catalogReader.trackedFolders()
            val newFolders = chosen.map { suggestion ->
                NewTrackedFolder(
                    drive = suggestion.drive,
                    path = suggestion.path.toString(),
                    name = suggestion.name,
                    nameKey = NameRules.nameKey(suggestion.name),
                    reachedByOuter = isReachedByOuter(suggestion, chosen, existing),
                    addedAtMillis = clock.now().toEpochMilli(),
                )
            }
            val saved = catalogWriter.addTrackedFolders(newFolders, completingWelcome)
            // Allowed only after the commit, and before the caller can send a job that reads.
            if (saved is SaveResult.Ok) allowed.add(chosen.map { it.path })
            saved
        }

    /** True when the innermost tracked or chosen folder around [suggestion] on its drive walks into it. */
    private suspend fun isReachedByOuter(suggestion: Suggestion, chosen: List<Suggestion>, existing: List<TrackedFolder>): Boolean {
        val key = pathKeys.keyOf(suggestion.path.toString())
        val around = chosen.filter { it !== suggestion }.map { Candidate(it.drive.identity, pathKeys.keyOf(it.path.toString()), it.path) } +
            existing.map { Candidate(it.drive, it.pathKey, Path.of(it.path)) }
        val outer = around
            .filter { it.drive == suggestion.drive.identity && it.key != key && it.key.covers(key) }
            .maxByOrNull { it.key.value.length }
            ?: return false
        return reachedByOuter.reaches(outer.path, suggestion.path)
    }

    private class Candidate(val drive: photopher.core.place.DriveIdentity, val key: PathKey, val path: Path)

    private companion object {
        /** How long a check on the known folders may take before it is given up on. */
        const val CHECK_LIMIT_SECONDS = 2
    }
}
