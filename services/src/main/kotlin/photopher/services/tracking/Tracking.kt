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
import photopher.core.library.LibrarySnapshot
import photopher.core.library.TrackedFolder
import photopher.core.place.PathKeyPolicy
import photopher.core.place.TrackedFolderId
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.Clock
import photopher.core.ports.DriveDetails
import photopher.core.ports.DriveInfo
import photopher.core.ports.FileSystemPort
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolders
import photopher.core.ports.LockJobs
import photopher.core.ports.SaveResult
import photopher.core.tracking.AddCheck
import photopher.core.tracking.NameRules
import photopher.core.tracking.NewTrackedFolder
import photopher.core.tracking.PickedFolder
import photopher.core.tracking.StopImpact
import photopher.core.tracking.StopPlan
import photopher.core.tracking.Suggestion
import photopher.core.work.LockJob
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

/** What adding a folder at any time needs of tracking. */
interface FolderAdding {
    /**
     * Checks a folder the user picked, reading only attributes and drive details (nothing is opened or listed):
     * already tracked, the top of a drive, a place that can't be used, or a folder that can be added once named.
     */
    suspend fun checkAdd(path: Path): AddCheck

    /**
     * Tracks [picked] under [name] (end spaces dropped), with its reached-by-outer flag and those of the tracked
     * folders it now surrounds, in one catalog transaction; then allows it and sends its first look, so the look's
     * first read is already allowed. DiskFull changes, allows and sends nothing. Gives the new folder's ID.
     */
    suspend fun add(picked: PickedFolder, name: String): SaveResult<TrackedFolderId>
}

/** What changing a tracked folder's name needs of tracking. */
fun interface FolderNaming {
    /**
     * Calls the tracked folder [id] by another [name] in Photopher (end spaces dropped), which must have passed
     * [NameRules.checkFolderName] against the other folders' names; its own in other capitals is fine. Nothing else changes:
     * no look starts, and nothing on the computer is read or renamed. False when it is not tracked. DiskFull changes
     * nothing; any other failure is thrown, with nothing changed.
     */
    suspend fun rename(id: TrackedFolderId, name: String): SaveResult<Boolean>
}

/** What stopping to use a tracked folder needs of tracking. Neither call looks at a file or folder, so both work for one that is gone. */
interface FolderStopping {
    /**
     * What the user would lose by stopping to use [id], judged by the [library] she sees and the choices in the catalog; null
     * when it is not tracked there. Any failure to read the catalog is thrown.
     */
    suspend fun stopImpact(library: LibrarySnapshot, id: TrackedFolderId): StopImpact?

    /**
     * Stops using the folder [id] and forgets all that was known of it, but for what another tracked folder reaches (see
     * [StopPlan]), in one catalog transaction; then nothing in its place may be read any more unless it is inside another tracked
     * folder. No look starts and no lock is on. False when it is not tracked. DiskFull changes nothing; any other failure is
     * thrown, with nothing changed.
     */
    suspend fun stop(id: TrackedFolderId): SaveResult<Boolean>
}

/**
 * Decides which folders are tracked: offers the system's known folders, checks and records the chosen or picked
 * ones, changes their names, stops using them, and keeps the allowed places in step. It is the only code that writes [allowed].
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
    private val lockJobs: LockJobs,
) : FolderTracking, FolderAdding, FolderNaming, FolderStopping {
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

    override suspend fun checkAdd(path: Path): AddCheck = withContext(io) {
        val entry = (files.attributes(path) as? FileResult.Ok)?.value
        if (entry == null || entry.kind != EntryKind.DIRECTORY) return@withContext AddCheck.CantUse("$path is not a folder")
        val drive = drives.driveAt(path) ?: return@withContext AddCheck.CantUse("the drive of $path can't be read")
        val key = pathKeys.keyOf(path.toString())
        val tracked = catalogReader.trackedFolders()
        tracked.firstOrNull { it.drive == drive.identity && it.pathKey == key }?.let { return@withContext AddCheck.AlreadyTracked(it) }
        if (drives.isDriveTop(path)) return@withContext AddCheck.DriveTop
        val ownName = path.fileName?.toString() ?: path.toString()
        AddCheck.CanAdd(PickedFolder(path, key, drive, NameRules.fit(ownName), tracked.map { it.name }))
    }

    override suspend fun add(picked: PickedFolder, name: String): SaveResult<TrackedFolderId> = withContext(io) {
        val tracked = catalogReader.trackedFolders()
        val place = OuterCandidate(picked.drive.identity, picked.pathKey, picked.path)
        val candidates = tracked.map { OuterCandidate(it.drive, it.pathKey, Path.of(it.path)) }
        val reached = InnermostOuter.of(place, candidates)?.let { reachedByOuter.reaches(it.path, picked.path) } ?: false
        // Every tracked folder whose innermost outer folder is now the new one gets its flag towards the new one.
        val surrounded = tracked.filter { inner ->
            val own = OuterCandidate(inner.drive, inner.pathKey, Path.of(inner.path))
            InnermostOuter.of(own, candidates + place) === place
        }
        // A surrounded folder that is not there keeps its flag, as a walk would leave it.
        val changes = surrounded.mapNotNull { inner ->
            when (reachedByOuter.check(picked.path, Path.of(inner.path))) {
                ReachedByOuter.Reach.REACHED -> inner.id to true
                ReachedByOuter.Reach.NOT_REACHED -> inner.id to false
                ReachedByOuter.Reach.GONE -> null
            }
        }.toMap()
        val trimmed = name.trim()
        val folder = NewTrackedFolder(picked.drive, picked.path.toString(), trimmed, NameRules.nameKey(trimmed), reached, clock.now().toEpochMilli())
        when (val saved = catalogWriter.addTrackedFolders(listOf(folder), completingWelcome = false, reachedByOuterChanges = changes)) {
            SaveResult.DiskFull -> SaveResult.DiskFull
            is SaveResult.Ok -> {
                val id = saved.value.single()
                // Allowed only after the commit, and before the look that reads it is sent.
                allowed.add(listOf(picked.path))
                lockJobs.send(LockJob.FolderAdded(id, trimmed))
                SaveResult.Ok(id)
            }
        }
    }

    override suspend fun rename(id: TrackedFolderId, name: String): SaveResult<Boolean> {
        val stored = name.trim().also { require(it.isNotEmpty()) { "A folder must have a name" } }
        return catalogWriter.renameTrackedFolder(id, stored, NameRules.nameKey(stored))
    }

    override suspend fun stopImpact(library: LibrarySnapshot, id: TrackedFolderId): StopImpact? = withContext(io) {
        val plan = StopPlan.of(id, library.trackedFolders) ?: return@withContext null
        val stopped = plan.stopped
        val losesChoices = plan.stillInside == null && catalogReader.anyChoiceUnder(stopped.drive, stopped.path, plan.keptPlaces)
        StopImpact.of(plan, library, losesChoices)
    }

    override suspend fun stop(id: TrackedFolderId): SaveResult<Boolean> = withContext(io) {
        val folder = catalogReader.trackedFolders().find { it.id == id } ?: return@withContext SaveResult.Ok(false)
        val saved = catalogWriter.forgetTrackedFolder(id)
        // Only after the commit: until then its photos are still shown, and may be read.
        if (saved == SaveResult.Ok(true)) allowed.remove(Path.of(folder.path))
        saved
    }

    /** True when the innermost tracked or chosen folder around [suggestion] on its drive walks into it. */
    private suspend fun isReachedByOuter(suggestion: Suggestion, chosen: List<Suggestion>, existing: List<TrackedFolder>): Boolean {
        val own = OuterCandidate(suggestion.drive.identity, pathKeys.keyOf(suggestion.path.toString()), suggestion.path)
        val around = chosen.filter { it !== suggestion }.map { OuterCandidate(it.drive.identity, pathKeys.keyOf(it.path.toString()), it.path) } +
            existing.map { OuterCandidate(it.drive, it.pathKey, Path.of(it.path)) }
        val outer = InnermostOuter.of(own, around) ?: return false
        return reachedByOuter.reaches(outer.path, suggestion.path)
    }

    private companion object {
        /** How long a check on the known folders may take before it is given up on. */
        const val CHECK_LIMIT_SECONDS = 2
    }
}
