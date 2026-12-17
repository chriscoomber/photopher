package photopher.ui.welcome

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import photopher.core.ports.SaveResult
import photopher.core.tracking.Suggestion
import photopher.services.tracking.FolderTracking
import photopher.services.welcome.WelcomeActions
import java.nio.file.Path

/** One suggested folder and whether the user has ticked it. */
data class WelcomeRow(val suggestion: Suggestion, val ticked: Boolean)

/** What Welcome has to show. */
sealed interface WelcomeView {
    /** The suggestions are still being worked out. */
    data object Loading : WelcomeView

    /** The suggestions have arrived, in order. */
    data class Ready(val rows: List<WelcomeRow>) : WelcomeView {
        /** How many rows are ticked. */
        val tickedCount: Int get() = rows.count { it.ticked }

        /** The main button works only while something is ticked. */
        val mainButtonEnabled: Boolean get() = tickedCount > 0

        /** False when there is nothing to suggest. */
        val hasSuggestions: Boolean get() = rows.isNotEmpty()
    }
}

/**
 * The logic of the Welcome screen. Main thread only; it never blocks, because the services it calls suspend.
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
    private val onFinished: () -> Unit,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) {
    private val state = MutableStateFlow<WelcomeView>(WelcomeView.Loading)
    private var loadStarted = false

    // A press is ignored while its save runs (a save takes milliseconds), so a double press writes once.
    private var saving = false

    /** What to show now. */
    val view: StateFlow<WelcomeView> get() = state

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
            state.value = WelcomeView.Ready(rows)
        }
    }

    /** Ticks the row for [path], or unticks it. */
    fun toggle(path: Path) {
        state.update { view ->
            if (view !is WelcomeView.Ready) view
            else WelcomeView.Ready(view.rows.map { if (it.suggestion.path == path) it.copy(ticked = !it.ticked) else it })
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
