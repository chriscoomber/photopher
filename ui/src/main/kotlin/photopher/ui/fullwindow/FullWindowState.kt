package photopher.ui.fullwindow

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import photopher.services.settings.Prefs
import photopher.ui.nav.NavState
import photopher.ui.photo.PhotoSteps
import photopher.ui.photo.StepResult
import photopher.ui.shell.savedOrReport

/** Which end of the photos an arrow key tried to go past. */
enum class EndNotice {
    /** The photo shown is the first. */
    FIRST,

    /** The photo shown is the last. */
    LAST,

    /** There is only one photo, so it is both. */
    ONLY,
}

/**
 * Full window mode: the photo open in the photo view, alone in the window. It holds what is over the photo, the
 * explanation ([explaining]) and the notice at an end of the photos ([notice]), and moves through the photo view's own
 * photos with [steps]. That the mode is on is kept by [nav], and ends with the open photo, whatever closes it.
 *
 * The explanation shows on every entry, until she chooses not to see it again, which is saved in [prefs]. It is never in
 * the way: stepping and leaving close it. When the choice can't be saved, [reportProblem] is told once and the explanation
 * just shows again the next time.
 *
 * The notice never goes by itself. Stepping and leaving take it away here; every other key and click does through
 * [dismissNotice], which the caller calls.
 *
 * No press is held back here as the second of a double-click: quick steps must all count, also just after the explanation
 * has closed. The window keeps the second click of a double-click that enters or leaves the mode from what has come
 * under the pointer (`SameSpotGuard`).
 *
 * Main thread only: its methods are called from the UI and [scope] runs on the main thread.
 */
class FullWindowState(
    private val nav: NavState,
    private val steps: PhotoSteps,
    private val prefs: Prefs,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = System.err::println,
) {
    private val explainingState = MutableStateFlow(false)
    private val noticeState = MutableStateFlow<EndNotice?>(null)

    /** Whether the explanation is open. Only means anything while the mode is on. */
    val explaining: StateFlow<Boolean> get() = explainingState

    /** The notice at an end of the photos, or null. */
    val notice: StateFlow<EndNotice?> get() = noticeState

    init {
        // The photo can close by itself, when it is no longer in the library.
        scope.launch { nav.fullWindow.filter { !it }.collect { clear() } }
    }

    /** **Show in full window**: fills the window with the open photo. Does nothing when none is open. */
    fun enter() {
        clear()
        nav.enterFullWindow()
        explainingState.value = nav.fullWindow.value && prefs.settings.value.explainFullWindow
    }

    /** **Leave full window**, Escape or the mouse's back button: the photo view, at the photo reached. */
    fun leave() {
        clear()
        nav.leaveFullWindow()
    }

    /** The left arrow key: the previous photo, or at the first one a notice that says so. */
    fun previousByKey() = byKey(steps.previous(), atEnd = EndNotice.FIRST)

    /** The right arrow key: the next photo, or at the last one a notice that says so. */
    fun nextByKey() = byKey(steps.next(), atEnd = EndNotice.LAST)

    /** **Previous** at the window's edge. */
    fun previousByClick() = byClick(steps.previous())

    /** **Next** at the window's edge. */
    fun nextByClick() = byClick(steps.next())

    /** The explanation's **OK**: it goes, and shows again on the next entry. */
    fun closeExplanation() {
        explainingState.value = false
    }

    /** The explanation's **Don't show this again**: it goes at once, and the choice is saved. */
    fun dontExplainAgain() {
        closeExplanation()
        scope.launch {
            savedOrReport("save that full window needs no explanation", reportProblem) { prefs.update { it.copy(explainFullWindow = false) } }
        }
    }

    /** A key other than the arrows, or a click anywhere: the notice goes, if there is one. */
    fun dismissNotice() {
        noticeState.value = null
    }

    private fun byKey(step: StepResult, atEnd: EndNotice) {
        closeExplanation()
        noticeState.value = when (step) {
            StepResult.STEPPED, StepResult.NOT_READY -> null
            StepResult.AT_END -> atEnd
            StepResult.ONLY_PHOTO -> EndNotice.ONLY
        }
    }

    private fun byClick(step: StepResult) {
        if (step == StepResult.STEPPED) clear()
    }

    private fun clear() {
        closeExplanation()
        dismissNotice()
    }
}
