package photopher.ui.shell

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import photopher.core.grouping.Grouping
import photopher.core.grouping.ShowBy
import photopher.core.library.LibrarySnapshot
import photopher.core.work.LockJob
import photopher.core.work.LockOutcome
import photopher.ui.browse.ShowByChoice
import photopher.ui.nav.NavState

/**
 * What the user is told after a lock's work, and where its messages take them. For now: the end of an added
 * folder's first look raises its notice (photos found, nothing found, or already inside another folder), and
 * **Show them** goes to that folder's group at the top level of My photos (a combined chain's group included).
 * Other jobs, and a look that stopped early, raise nothing yet.
 *
 * It collects [outcomes] in [scope] from the start, for the whole window, so no outcome is missed while the user
 * moves around. Main thread only.
 */
class AfterChange(
    outcomes: Flow<LockOutcome>,
    private val messages: MessagesState,
    private val nav: NavState,
    private val snapshot: StateFlow<LibrarySnapshot>,
    private val grouping: Grouping,
    private val showBy: ShowByChoice,
    scope: CoroutineScope,
) {
    init {
        scope.launch { outcomes.collect(::onOutcome) }
    }

    private fun onOutcome(outcome: LockOutcome) {
        val job = outcome.job as? LockJob.FolderAdded ?: return
        val summary = (outcome as? LockOutcome.Finished)?.result?.addedFolder ?: return
        val outer = summary.alreadyInsideOf
        val found = when {
            outer != null -> FolderAddedNotice.AlreadyInside(outer)
            summary.photos > 0 -> FolderAddedNotice.Found(summary.photos)
            else -> FolderAddedNotice.NothingFound
        }
        messages.addNotice(FolderAddedNotice(job.folder, job.name, found))
    }

    /**
     * **Show them** on [notice]: leaves the photo view and shows the folder's top-level group; the top level when it
     * has none (yet). However the photos were shown, they are by folder from then on, and that is saved first: if it
     * can't be, the user stays where she is. The notice stays: only its **OK** removes it.
     */
    fun showThem(notice: FolderAddedNotice) {
        showBy.chooseThen(ShowBy.FOLDER) { nav.showTopLevelFolder(grouping.topLevelKeyOf(snapshot.value, notice.folder)) }
    }
}
