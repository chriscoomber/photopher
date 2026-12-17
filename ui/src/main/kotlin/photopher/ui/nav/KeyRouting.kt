package photopher.ui.nav

/** The inputs that mean "go back out": the Escape key and the mouse's back button. */
enum class BackInput { ESCAPE, MOUSE_BACK }

/** What a routed input does. Later screens (dialogs, selecting, the photo view) add their own actions. */
sealed interface RoutedAction {
    /** Go up one level in My photos. */
    data object Up : RoutedAction
}

/**
 * What Escape and the mouse's back button mean where the user is. In My photos both go up one level; at the top
 * level, and during a lock, they do nothing. Later features put dialogs, selecting and the photo view in front of
 * this, in the order the design gives for Escape. Pure.
 */
object KeyRouting {
    /** The action for [input], or null when it does nothing. */
    fun route(input: BackInput, atTopLevel: Boolean, locked: Boolean): RoutedAction? = when {
        locked -> null
        atTopLevel -> null
        else -> when (input) {
            BackInput.ESCAPE, BackInput.MOUSE_BACK -> RoutedAction.Up
        }
    }
}
