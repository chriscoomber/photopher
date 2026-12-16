package photopher.ui.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The two screens of the window. */
sealed interface WindowScreen {
    /** The first-run Welcome screen. */
    data object Welcome : WindowScreen

    /** My photos, with its side bar. */
    data object MyPhotos : WindowScreen
}

/** Which screen the window shows. Main thread only. */
class WindowScreenState(startOnWelcome: Boolean) {
    private val state = MutableStateFlow<WindowScreen>(if (startOnWelcome) WindowScreen.Welcome else WindowScreen.MyPhotos)

    /** The screen now showing. */
    val screen: StateFlow<WindowScreen> get() = state

    /** Moves Welcome to My photos once. It is never undone and does nothing on My photos. */
    fun leaveWelcome() {
        if (state.value == WindowScreen.Welcome) state.value = WindowScreen.MyPhotos
    }
}
