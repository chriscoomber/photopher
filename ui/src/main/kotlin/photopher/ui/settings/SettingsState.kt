package photopher.ui.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import photopher.core.settings.Settings
import photopher.services.settings.Prefs
import photopher.ui.nav.Section
import photopher.ui.shell.savedOrReport

/** What Settings says about the explanation of full window mode. */
enum class ExplanationChoice {
    /** It is shown each time. */
    SHOWN,

    /** She chose not to see it. */
    NOT_SHOWN,

    /** She has just asked for it again, here. */
    JUST_ASKED_FOR,
}

/**
 * The Settings screen's state, from the settings in [prefs]. What was just done there is said until she goes to another
 * [section]. A change that can't be saved changes nothing on screen, so it can be tried again, and [reportProblem] is told.
 *
 * Main thread only: [scope] runs on the main thread.
 */
class SettingsState(
    section: StateFlow<Section>,
    private val prefs: Prefs,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = System.err::println,
) {
    private val justAskedFor = MutableStateFlow(false)

    /** What the **Full window** section says. */
    val explanation: StateFlow<ExplanationChoice> =
        combine(prefs.settings, justAskedFor, ::choiceOf).stateIn(scope, SharingStarted.Eagerly, choiceOf(prefs.settings.value, justAskedFor = false))

    init {
        scope.launch { section.filter { it != Section.Settings }.collect { justAskedFor.value = false } }
    }

    /** **Show the explanation again**: from the next time she uses full window mode on. */
    fun explainAgain() {
        scope.launch {
            val saved = savedOrReport("save that full window is explained again", reportProblem) { prefs.update { it.copy(explainFullWindow = true) } }
            if (saved != null) justAskedFor.value = true
        }
    }

    private fun choiceOf(settings: Settings, justAskedFor: Boolean): ExplanationChoice = when {
        !settings.explainFullWindow -> ExplanationChoice.NOT_SHOWN
        justAskedFor -> ExplanationChoice.JUST_ASKED_FOR
        else -> ExplanationChoice.SHOWN
    }
}
