package photopher.ui.folders

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import photopher.core.library.LibrarySnapshot
import photopher.core.place.TrackedFolderId
import photopher.core.tracking.NameRules
import photopher.core.work.LockState
import photopher.services.tracking.FolderNaming
import photopher.ui.dialogs.DialogFlow
import photopher.ui.dialogs.FolderDialog
import photopher.ui.dialogs.NameBoxState
import photopher.ui.dialogs.NamePurpose
import photopher.ui.shell.InputGate
import photopher.ui.shell.savedOrReport

/**
 * Changing what a chosen folder is called: **Change name** in its row opens the dialog, and the dialog's **Change name**
 * saves the name. The screens follow the library [snapshot], so nothing else has to be told.
 *
 * Nothing opens during a lock, or while the dialog is open or a name is being saved. The dialog closes before the name is saved.
 *
 * Errors: when the disk is full or the saving throws, the name stays as it was and that is reported once through
 * [reportProblem]; it can be tried again. The user-facing message for this comes with a later feature.
 *
 * Main thread only. [scope] runs the saving.
 */
class ChangeNameFlow(
    private val naming: FolderNaming,
    private val snapshot: StateFlow<LibrarySnapshot>,
    private val lockState: StateFlow<LockState>,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) : DialogFlow {
    private class Open(val folder: TrackedFolderId, val dialog: FolderDialog.NameIt)

    private var open: Open? = null
    private var saving = false
    private val dialogState = MutableStateFlow<FolderDialog.NameIt?>(null)

    /** The dialog open now, or null. */
    val dialog: StateFlow<FolderDialog.NameIt?> get() = dialogState

    override fun isUnderWay(): Boolean = saving || open != null

    /** **Change name** in the row of [folder]: opens the dialog with its name now. Does nothing when it is no longer there. */
    fun open(folder: TrackedFolderId) {
        if (open != null || saving || !InputGate.allows(lockState.value)) return
        val tracked = snapshot.value.trackedFolders
        val current = tracked.find { it.id == folder } ?: return
        // Its own name isn't "already used": it may be kept, or only change its capitals.
        val otherNames = tracked.filter { it.id != folder }.map { it.name }
        val name = NameBoxState(current.name) { NameRules.checkFolderName(it, otherNames) }
        show(Open(folder, FolderDialog.NameIt(name, current.path, NamePurpose.CHANGE_NAME)))
    }

    /** The dialog's **Change name**. Does nothing while it is greyed out. */
    fun confirm() {
        val confirmed = open ?: return
        val name = confirmed.dialog.name.confirmedName() ?: return
        show(null)
        saving = true
        scope.launch {
            try {
                savedOrReport("change a folder's name", reportProblem) { naming.rename(confirmed.folder, name) }
            } finally {
                saving = false
            }
        }
    }

    /** The dialog's **Cancel**, or Escape: the name stays as it was. */
    fun dismiss() = show(null)

    private fun show(next: Open?) {
        open = next
        dialogState.value = next?.dialog
    }
}
