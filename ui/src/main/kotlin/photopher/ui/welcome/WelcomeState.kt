package photopher.ui.welcome

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import photopher.core.place.PathKeyPolicy
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules
import photopher.core.tracking.PickedFolder
import photopher.core.tracking.Suggestion
import photopher.services.tracking.FolderTracking
import photopher.services.welcome.WelcomeActions
import photopher.ui.dialogs.FolderDialog
import photopher.ui.dialogs.FolderPickStep
import photopher.ui.dialogs.NameBoxState
import photopher.ui.dialogs.NamePurpose
import photopher.ui.dialogs.PickResult
import java.nio.file.Path

/** One suggested or picked folder and whether the user has ticked it. */
data class WelcomeRow(val suggestion: Suggestion, val ticked: Boolean)

/** What Welcome has to show. */
sealed interface WelcomeView {
    /** The suggestions are still being worked out. */
    data object Loading : WelcomeView

    /**
     * The suggestions have arrived, in order, followed by any folders the user picked. [foundAny] is false when
     * nothing could be suggested, so the screen asks her to choose a folder instead of offering a list.
     */
    data class Ready(val rows: List<WelcomeRow>, val foundAny: Boolean = rows.isNotEmpty()) : WelcomeView {
        /** How many rows are ticked. */
        val tickedCount: Int get() = rows.count { it.ticked }

        /** The main button works only while something is ticked. */
        val mainButtonEnabled: Boolean get() = tickedCount > 0

        /** False while there is no row at all: nothing suggested and nothing picked yet. */
        val hasSuggestions: Boolean get() = rows.isNotEmpty()
    }
}

/**
 * The logic of the Welcome screen. Main thread only; it never blocks, because the services it calls suspend.
 *
 * **Choose a different folder…** ([chooseFolder]) picks a folder through [pickStep]. A folder already in the list
 * (same drive, same place by [pathKeys]) just gets its row ticked, with no dialog. Otherwise the naming dialog opens
 * with **Add to the list**, checking the name against every row, ticked or not; the folder then becomes a new,
 * ticked row. Nothing is tracked until the main button. The top of a drive adds nothing until the whole-drive warning
 * exists.
 *
 * [onFinished] is called once the choice has been saved, to move on to My photos. A full disk keeps the screen as
 * it was and says so through [reportProblem] (a developer-facing line; the user-facing message comes later).
 *
 * Unexpected failures are handled the same way. A load that throws (an `Exception` other than cancellation, or a
 * `LinkageError` such as a system library that fails to link) shows the no-suggestions view and reports once. A
 * save that throws keeps the screen as it was, does not call [onFinished], lets the buttons work again and reports
 * once. Any other `Error` (for example out of memory) is not caught.
 */
class WelcomeState(
    private val tracking: FolderTracking,
    private val actions: WelcomeActions,
    private val pickStep: FolderPickStep,
    private val pathKeys: PathKeyPolicy,
    private val onFinished: () -> Unit,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) {
    private val state = MutableStateFlow<WelcomeView>(WelcomeView.Loading)
    private var loadStarted = false

    // A press is ignored while its save runs (a save takes milliseconds), so a double press writes once.
    private var saving = false

    // True from a press of Choose a different folder… until its dialog closes, so one press opens one picker.
    private var picking = false
    private var picked: PickedFolder? = null
    private val dialogState = MutableStateFlow<FolderDialog.AfterPicking?>(null)

    /** What to show now. */
    val view: StateFlow<WelcomeView> get() = state

    /** The naming dialog (or "Already in Photopher") open now, or null. */
    val dialog: StateFlow<FolderDialog.AfterPicking?> get() = dialogState

    /** Asks for the suggestions, once: a second call does nothing. */
    fun load() {
        if (loadStarted) return
        loadStarted = true
        scope.launch {
            val rows = try {
                tracking.suggestions().map { WelcomeRow(it, ticked = false) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                reportProblem("Photopher could not find the folders to suggest: $e")
                emptyList()
            } catch (e: LinkageError) {
                reportProblem("Photopher could not find the folders to suggest: $e")
                emptyList()
            }
            state.value = WelcomeView.Ready(rows, foundAny = rows.isNotEmpty())
        }
    }

    /** **Choose a different folder…** (or **Choose a folder…**): picks a folder and goes on from it. */
    fun chooseFolder() {
        if (picking || saving || state.value !is WelcomeView.Ready) return
        picking = true
        scope.launch {
            try {
                when (val result = pickStep.pick()) {
                    PickResult.Nothing -> Unit
                    is PickResult.AlreadyIn -> dialogState.value = FolderDialog.AlreadyIn(result.name, result.place)
                    is PickResult.Name -> offer(result.picked)
                }
            } finally {
                if (dialogState.value == null) picking = false
            }
        }
    }

    private fun offer(folder: PickedFolder) {
        val ready = state.value as? WelcomeView.Ready ?: return
        val listed = ready.rows.firstOrNull { row ->
            row.suggestion.drive.identity == folder.drive.identity && pathKeys.keyOf(row.suggestion.path.toString()) == folder.pathKey
        }
        if (listed != null) {
            state.value = ready.copy(rows = ready.rows.map { if (it === listed) it.copy(ticked = true) else it })
            return
        }
        picked = folder
        val namesInList = ready.rows.map { it.suggestion.name }
        val name = NameBoxState(folder.filledName) { NameRules.checkFolderName(it, namesInList) }
        dialogState.value = FolderDialog.NameIt(name, folder.path.toString(), NamePurpose.ADD_TO_LIST)
    }

    /** The dialog's main button (**Add to the list**, or **OK**). Does nothing while it is greyed out. */
    fun confirmDialog() {
        when (val open = dialogState.value) {
            null -> return
            is FolderDialog.AlreadyIn -> closeDialog()
            is FolderDialog.NameIt -> {
                val name = open.name.confirmedName() ?: return
                val folder = picked ?: return
                state.update { view ->
                    if (view !is WelcomeView.Ready) view
                    else view.copy(rows = view.rows + WelcomeRow(Suggestion(null, folder.path, name, folder.drive), ticked = true))
                }
                closeDialog()
            }
        }
    }

    /** The dialog's safe button (**Cancel**), or Escape: no row is added. */
    fun dismissDialog() {
        if (dialogState.value != null) closeDialog()
    }

    private fun closeDialog() {
        dialogState.value = null
        picked = null
        picking = false
    }

    /** Ticks the row for [path], or unticks it. */
    fun toggle(path: Path) {
        state.update { view ->
            if (view !is WelcomeView.Ready) view
            else view.copy(rows = view.rows.map { if (it.suggestion.path == path) it.copy(ticked = !it.ticked) else it })
        }
    }

    /** Tracks the ticked folders and moves on. Does nothing while no row is ticked. */
    fun lookForPhotos() {
        val ready = state.value as? WelcomeView.Ready ?: return
        if (!ready.mainButtonEnabled) return
        save { actions.complete(ready.rows.filter { it.ticked }.map { it.suggestion }) }
    }

    /** Skips the choice (nothing is tracked) and moves on. */
    fun notNow() {
        save { actions.skip() }
    }

    private fun save(write: suspend () -> SaveResult<Unit>) {
        if (saving) return
        saving = true
        scope.launch {
            var finished = false
            try {
                when (write()) {
                    is SaveResult.Ok -> {
                        finished = true
                        onFinished()
                    }
                    SaveResult.DiskFull -> reportProblem("Photopher could not save: the disk is full")
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                reportProblem("Photopher could not save: $e")
            } catch (e: LinkageError) {
                reportProblem("Photopher could not save: $e")
            } finally {
                // After a successful save the screen is gone, so presses stay ignored; otherwise the user may try again.
                if (!finished) saving = false
            }
        }
    }
}
