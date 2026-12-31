package photopher.ui.shell

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import photopher.core.grouping.GroupKey
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.place.TrackedFolderId
import photopher.core.scan.ScanResult
import photopher.core.work.LibraryChange
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import photopher.ui.browse.ShowByChoice
import photopher.ui.nav.NavState

/**
 * What the user is told after a lock's work, and where its messages take them. After any work, also work that stopped early: that the
 * photo she had open, or the group she was in, went away ([WentAwayRule]), while [onFilesChanged] gets the photos still there whose files were
 * read again. Then, for now, the end of a look for new photos the user asked for raises its notice: what it found, and the chosen folders it
 * couldn't look in. The end of an added
 * folder's first look raises its notice (photos found, only left-out images, nothing found, or already inside another
 * folder), **Check them** goes to the left-out images, and **Show them** goes to that folder's group at the top level of My photos (a combined chain's group included).
 * Other jobs, and a look that stopped early, raise nothing more yet.
 *
 * It collects [outcomes] in [scope] from the start, for the whole window, so no outcome is missed while the user
 * moves around. Main thread only; the grouping work runs on [cpu].
 */
class AfterChange(
    outcomes: Flow<LockOutcome>,
    private val messages: MessagesState,
    private val nav: NavState,
    private val snapshot: StateFlow<LibrarySnapshot>,
    private val grouping: Grouping,
    private val showBy: ShowByChoice,
    private val cpu: CoroutineDispatcher,
    scope: CoroutineScope,
    private val onFilesChanged: (Set<PhotoId>) -> Unit,
) {
    private val wentAway = WentAwayRule(grouping)

    init {
        scope.launch { outcomes.collect(::onOutcome) }
    }

    private suspend fun onOutcome(outcome: LockOutcome) {
        onFilesChanged(outcome.library.changed)
        tellWhatWentAway(outcome.library)
        tellAddedFolder(outcome)
        if (outcome is LockOutcome.Finished && outcome.job == LockJob.LookForNewPhotos) tellLook(outcome.result)
    }

    private suspend fun tellWhatWentAway(change: LibraryChange) {
        // Asked in any case: it also forgets the moves that no later lock can be about.
        nav.forgetMovesUpTo(change.versionBefore)
        if (change.wentAway.isEmpty()) return
        val was = nav.whereSheWas(change.versionBefore)
        withContext(cpu) { wentAway.noticesFor(was, change) }.forEach(messages::addNotice)
    }

    private fun tellAddedFolder(outcome: LockOutcome) {
        val job = outcome.job as? LockJob.FolderAdded ?: return
        val summary = (outcome as? LockOutcome.Finished)?.result?.addedFolder ?: return
        val outer = summary.alreadyInsideOf
        val found = when {
            outer != null -> FolderAddedNotice.AlreadyInside(outer.id, outer.name)
            summary.photos > 0 -> FolderAddedNotice.Found(summary.photos)
            summary.leftOut > 0 -> FolderAddedNotice.OnlyLeftOut(summary.leftOut)
            else -> FolderAddedNotice.NothingFound
        }
        messages.addNotice(FolderAddedNotice(job.folder, job.name, found))
    }

    private suspend fun tellLook(result: ScanResult.Finished) {
        val notReached = if (result.notReached.isEmpty()) emptyList() else {
            val library = snapshot.value
            withContext(cpu) { grouping.chosenFolders(library) }.map { it.folder }.filter { it.id in result.notReached }
        }
        // The last folder may have gone part-way, after something was found in it: then that is what she is told.
        val nothingReached = result.newPhotos == 0 && result.newLeftOut == 0 &&
            notReached.isNotEmpty() && notReached.size == snapshot.value.trackedFolders.size
        messages.addNotice(
            LookedForNewPhotosNotice(
                if (nothingReached) LookedForNewPhotosNotice.Outcome.NothingReached
                else LookedForNewPhotosNotice.Outcome.Looked(result.newPhotos, result.newLeftOut, notReached.map { it.name }),
            ),
        )
    }

    /**
     * **Show them** on [notice]: leaves the photo view and shows the folder's top-level group; the top level when it
     * has none (yet). However the photos were shown, they are by folder from then on, and that is saved first: if it
     * can't be, the user stays where she is. The notice stays: only its **OK** removes it.
     *
     * Finding the group takes a moment. A click elsewhere in that moment gives way to it, because Folder is saved by
     * then and the screen must show it; only a **Show by** button pressed later wins.
     */
    fun showThem(notice: FolderAddedNotice) {
        showBy.chooseThen(ShowBy.FOLDER) { nav.showTopLevelFolder(topLevelGroupOf(notice.folder)) }
    }

    /** **Check them**: leaves the photo view and shows the left-out images. The notice stays: only its **OK** removes it. */
    fun checkThem() = nav.goToLeftOut()

    /** The key of [folder]'s top-level group in the snapshot current when this returns; null when it has none. */
    private suspend fun topLevelGroupOf(folder: TrackedFolderId): GroupKey? {
        while (true) {
            val asked = snapshot.value
            val key = withContext(cpu) { grouping.topLevelKeyOf(asked, folder) }
            // A change meanwhile can give the folder another group (a chain that split), so look again.
            if (snapshot.value === asked) return key
        }
    }
}
