package photopher.ui.dialogs

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import photopher.core.ports.FolderPicker
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules
import photopher.core.tracking.PickedFolder
import photopher.core.work.LockState
import photopher.services.tracking.FolderAdding
import photopher.ui.shell.InputGate

/**
 * Adding a folder from My photos: **+ Add a folder** opens the picker, then the naming dialog (or "Already in
 * Photopher"), and **Add folder** tracks the folder, which starts its look under the scan lock.
 *
 * Nothing starts during a lock or while a pick, a dialog or an add is under way, so a double press opens one picker.
 * The dialog closes before the folder is added, so the lock never starts under an open dialog.
 *
 * Errors: picking is [FolderPickStep]'s. A full disk while adding, or an add that throws (an `Exception` other than
 * cancellation, or a `LinkageError`), tracks nothing and is reported once through [reportProblem]; the button works
 * again. The user-facing messages for these come with a later feature.
 *
 * Main thread only. [scope] runs the picking and the adding.
 */
class AddFolderFlow(
    picker: FolderPicker,
    private val adding: FolderAdding,
    private val lockState: StateFlow<LockState>,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) : DialogFlow {
    private val pickStep = FolderPickStep(picker, adding, reportProblem)
    private val dialogState = MutableStateFlow<FolderDialog.AfterPicking?>(null)
    private var busy = false
    private var picked: PickedFolder? = null

    /** The dialog open now, or null. */
    val dialog: StateFlow<FolderDialog.AfterPicking?> get() = dialogState

    override fun isUnderWay(): Boolean = busy

    /** **+ Add a folder**: opens the picker and goes on from what was picked. */
    fun start() {
        if (busy || !InputGate.allows(lockState.value)) return
        busy = true
        scope.launch {
            try {
                when (val result = pickStep.pick()) {
                    PickResult.Nothing -> Unit
                    is PickResult.AlreadyIn -> dialogState.value = FolderDialog.AlreadyIn(result.name, result.place)
                    is PickResult.Name -> {
                        picked = result.picked
                        val name = NameBoxState(result.picked.filledName) { NameRules.checkFolderName(it, result.picked.namesInUse) }
                        dialogState.value = FolderDialog.NameIt(name, result.picked.path.toString(), NamePurpose.ADD_FOLDER)
                    }
                }
            } finally {
                if (dialogState.value == null) busy = false
            }
        }
    }

    /** The dialog's main button (**Add folder**, or **OK**). Does nothing while it is greyed out. */
    fun confirm() {
        when (val open = dialogState.value) {
            null -> return
            is FolderDialog.AlreadyIn -> close()
            is FolderDialog.NameIt -> {
                val name = open.name.confirmedName() ?: return
                val folder = picked ?: return
                dialogState.value = null
                scope.launch { addFolder(folder, name) }
            }
        }
    }

    /** The dialog's safe button (**Cancel**), or Escape: nothing is tracked. */
    fun dismiss() {
        if (dialogState.value != null) close()
    }

    private fun close() {
        dialogState.value = null
        picked = null
        busy = false
    }

    private suspend fun addFolder(folder: PickedFolder, name: String) {
        try {
            if (adding.add(folder, name) == SaveResult.DiskFull) reportProblem("Photopher could not add the folder: the disk is full")
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            reportProblem("Photopher could not add the folder: $e")
        } catch (e: LinkageError) {
            reportProblem("Photopher could not add the folder: $e")
        } finally {
            picked = null
            busy = false
        }
    }
}
