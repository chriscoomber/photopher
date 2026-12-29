package photopher.ui.fullwindow

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import photopher.ui.kit.EdgeSide

/**
 * Which of **Previous** and **Next** are in at the window's edges in full window mode. One comes as soon as the pointer is
 * at its edge, and goes [hideAfterMillis] after the pointer has left it, so a pointer that wobbles over the strip's inner
 * side doesn't make it flicker. The sliding itself is the drawing's.
 *
 * Main thread only: [scope] runs on the main thread.
 */
class EdgeControlsState(private val scope: CoroutineScope, private val hideAfterMillis: Long = 300) {
    private val shownState = MutableStateFlow(emptySet<EdgeSide>())
    private val going = HashMap<EdgeSide, Job>()

    /** The controls that are in, or on their way in. */
    val shown: StateFlow<Set<EdgeSide>> get() = shownState

    /** The pointer is now at the edge [side], or at neither (null; also when it has left the window). Call it for every move. */
    fun pointerAt(side: EdgeSide?) {
        if (side != null) {
            going.remove(side)?.cancel()
            shownState.update { it + side }
        }
        for (left in shownState.value) if (left != side && left !in going) {
            going[left] = scope.launch {
                delay(hideAfterMillis)
                going.remove(left)
                shownState.update { it - left }
            }
        }
    }
}
