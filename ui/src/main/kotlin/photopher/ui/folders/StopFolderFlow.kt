package photopher.ui.folders

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.place.TrackedFolderId
import photopher.core.tracking.StopImpact
import photopher.core.work.LockState
import photopher.services.tracking.FolderStopping
import photopher.ui.dialogs.FolderDialog
import photopher.ui.dialogs.DialogFlow
import photopher.ui.nav.Section
import photopher.ui.shell.InputGate
import photopher.ui.shell.MessagesState
import photopher.ui.shell.savedOrReport

/**
 * Stopping to use a chosen folder: **Stop using this folder** in its row opens the dialog that says what she would lose, and the
 * dialog's button of that name stops it and then says so in a message. The screens follow the library [snapshot].
 *
 * What she would lose is worked out first, so the dialog opens a moment after the press, complete. It doesn't open when she has
 * gone elsewhere ([section]) or to another dialog ([otherDialogOpen]) in that moment. Nothing opens during a lock, or while
 * this dialog is open, being worked out, or its folder being stopped. The dialog closes before the folder is stopped.
 *
 * Errors, each reported once through [reportProblem], after which it can be tried again:
 * - when it can't be worked out what she would lose, no dialog opens, as it could not warn her. That is only logged: she is told nothing;
 * - when the disk is full or the stopping throws, everything stays. She is told nothing yet: a later feature brings the message for a
 *   save that failed.
 *
 * Main thread only; the names are put in order on [cpu]. [scope] runs the rest.
 */
class StopFolderFlow(
    private val stopping: FolderStopping,
    private val grouping: Grouping,
    private val snapshot: StateFlow<LibrarySnapshot>,
    private val section: StateFlow<Section>,
    private val lockState: StateFlow<LockState>,
    private val messages: MessagesState,
    private val cpu: CoroutineDispatcher,
    private val scope: CoroutineScope,
    private val otherDialogOpen: () -> Boolean,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) : DialogFlow {
    private class Open(val folder: TrackedFolderId, val dialog: FolderDialog.StopUsing)

    private var open: Open? = null
    private var busy = false
    private val dialogState = MutableStateFlow<FolderDialog.StopUsing?>(null)

    /** The dialog open now, or null. */
    val dialog: StateFlow<FolderDialog.StopUsing?> get() = dialogState

    override fun isUnderWay(): Boolean = busy || open != null

    /** **Stop using this folder** in the row of [folder]. Does nothing when it is no longer there. */
    fun open(folder: TrackedFolderId) {
        if (open != null || !mayOpen()) return
        whileBusy {
            val dialog = dialogFor(folder)
            if (dialog != null && mayOpen()) show(Open(folder, dialog))
        }
    }

    /** The dialog's **Stop using this folder**. */
    fun confirm() {
        val confirmed = open ?: return
        show(null)
        whileBusy {
            val stopped = savedOrReport("stop using a folder", reportProblem) { stopping.stop(confirmed.folder) }
            if (stopped == true) messages.folderStopped(confirmed.folder, confirmed.dialog.name)
        }
    }

    /** The dialog's **Cancel**, or Escape: nothing changes. */
    fun dismiss() = show(null)

    private fun mayOpen() = InputGate.allows(lockState.value) && section.value == Section.Folders && !otherDialogOpen()

    /** Runs [work] unless some is under way. */
    private fun whileBusy(work: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch { try { work() } finally { busy = false } }
    }

    private suspend fun dialogFor(folder: TrackedFolderId): FolderDialog.StopUsing? = try {
        val library = snapshot.value
        stopping.stopImpact(library, folder)?.let { impact -> withContext(cpu) { wordsOf(impact, library) } }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        reportProblem("Photopher could not work out what stopping to use a folder would lose: $e")
        null
    }

    private fun wordsOf(impact: StopImpact, library: LibrarySnapshot) = FolderDialog.StopUsing(
        name = impact.folder.name,
        insideOf = impact.stillInside?.name,
        photosInAlbums = impact.photosInAlbums,
        albums = grouping.albums(library).filter { it.id in impact.albums }.map { it.name },
        forgetsChoices = impact.forgetsChoices,
        staying = grouping.chosenFolders(library).filter { it.folder in impact.staying }.map { it.folder.name },
    )

    private fun show(next: Open?) {
        open = next
        dialogState.value = next?.dialog
    }
}
