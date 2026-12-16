package photopher.services.welcome

import photopher.core.place.TrackedFolderId
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.LockJobs
import photopher.core.ports.SaveResult
import photopher.core.tracking.Suggestion
import photopher.core.work.LockJob
import photopher.services.tracking.FolderTracking

/** What the Welcome screen can do. */
interface WelcomeActions {
    /** Tracks [chosen] (not empty) and completes Welcome in one transaction, then sends the first scan. */
    suspend fun complete(chosen: List<Suggestion>): SaveResult<Unit>

    /** Completes Welcome with nothing tracked. Sends nothing. */
    suspend fun skip(): SaveResult<Unit>
}

/**
 * Finishes Welcome. Closing the window on Welcome calls nothing here, so nothing is written and Welcome
 * shows again next time.
 */
class Welcome(
    private val tracking: FolderTracking,
    private val catalogReader: CatalogReader,
    private val catalogWriter: CatalogWriter,
    private val lockJobs: LockJobs,
) : WelcomeActions {
    /** True once the user has gone through Welcome (either way). */
    suspend fun isCompleted(): Boolean = catalogReader.appState().welcomeCompleted

    override suspend fun complete(chosen: List<Suggestion>): SaveResult<Unit> {
        require(chosen.isNotEmpty()) { "complete needs at least one chosen folder; use skip for none" }
        val ids: List<TrackedFolderId> = when (val tracked = tracking.addSuggested(chosen, completingWelcome = true)) {
            is SaveResult.Ok -> tracked.value
            SaveResult.DiskFull -> return SaveResult.DiskFull
        }
        // The folders are allowed by now, so the scan's reads are not refused.
        lockJobs.send(LockJob.FirstScan(ids))
        return SaveResult.Ok(Unit)
    }

    override suspend fun skip(): SaveResult<Unit> = catalogWriter.completeWelcome()
}
