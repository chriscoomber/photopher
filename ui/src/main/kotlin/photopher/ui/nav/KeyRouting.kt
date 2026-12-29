package photopher.ui.nav

/** The inputs that mean "go back out": the Escape key and the mouse's back button. */
enum class BackInput { ESCAPE, MOUSE_BACK }

/** The keys the photo view uses besides Escape. */
enum class PhotoKey { LEFT_ARROW, RIGHT_ARROW, CTRL_C }

/** The inputs an open dialog answers itself; every other key is left to the control with the focus. */
enum class DialogInput { ESCAPE, MOUSE_BACK, ENTER, LEFT_ARROW, RIGHT_ARROW }

/** Where the user is, as far as keys and the mouse's back button are concerned. */
enum class Where { TOP_LEVEL, INSIDE_A_GROUP, PHOTO_VIEW, FULL_WINDOW, LEFT_OUT_IMAGES, ALBUM, FOLDERS, SETTINGS }

/** What a routed input does. */
sealed interface RoutedAction {
    /** Go up one level in My photos. */
    data object Up : RoutedAction

    /** Leave the photo view for the group or album it was opened from. */
    data object Back : RoutedAction

    /** Leave full window mode for the photo view, at the photo shown. */
    data object LeaveFullWindow : RoutedAction

    /** Step to the previous photo. At the first, only full window mode says anything. */
    data object Previous : RoutedAction

    /** Step to the next photo. At the last, only full window mode says anything. */
    data object Next : RoutedAction

    /** Copy the photo on screen. */
    data object Copy : RoutedAction

    /** End selecting. */
    data object StopSelecting : RoutedAction

    /** Press the open dialog's safe button (Cancel, or OK in a dialog with one button). */
    data object DialogSafe : RoutedAction

    /** Press the open dialog's main button. */
    data object DialogMain : RoutedAction
}

/**
 * What Escape, the mouse's back button, the arrows and Ctrl+C mean where the user is. In My photos Escape and the
 * back button go up one level, and do nothing at the top level. In the photo view they go back, the arrows step and
 * Ctrl+C copies. In full window mode they leave it, the arrows step and Ctrl+C does nothing. In the left-out images, an
 * album and Settings none of them does anything: there is nothing to go up or back to. During a lock nothing does anything.
 * An open dialog comes first, before all of these: the caller routes keys and the back button with [routeInDialog] while
 * one is open and no other key acts behind it. Then, while selecting, Escape stops selecting; the mouse's back button only
 * ever moves. Pure.
 */
object KeyRouting {
    /** The action for [input] at [where], or null when it does nothing. [selecting]: she is selecting photos there. */
    fun route(input: BackInput, where: Where, locked: Boolean, selecting: Boolean = false): RoutedAction? = when {
        locked -> null
        selecting && input == BackInput.ESCAPE -> RoutedAction.StopSelecting
        else -> when (where) {
            Where.TOP_LEVEL, Where.LEFT_OUT_IMAGES, Where.ALBUM, Where.FOLDERS, Where.SETTINGS -> null
            Where.INSIDE_A_GROUP -> RoutedAction.Up
            Where.PHOTO_VIEW -> RoutedAction.Back
            Where.FULL_WINDOW -> RoutedAction.LeaveFullWindow
        }
    }

    /** The action for [key] at [where], or null when it does nothing (anywhere but on a photo). */
    fun route(key: PhotoKey, where: Where, locked: Boolean): RoutedAction? = when {
        locked || (where != Where.PHOTO_VIEW && where != Where.FULL_WINDOW) -> null
        else -> when (key) {
            PhotoKey.LEFT_ARROW -> RoutedAction.Previous
            PhotoKey.RIGHT_ARROW -> RoutedAction.Next
            PhotoKey.CTRL_C -> RoutedAction.Copy.takeIf { where == Where.PHOTO_VIEW }
        }
    }

    /**
     * The action for [input] while a dialog is open: Escape and the mouse's back button are its safe button; Enter, in its
     * name box, its main button, only while that is not greyed out ([mainEnabled]). The left and right arrows are the
     * dialog's own, except where they step ([arrowsStep]): the explanation of full window mode tells her to try them.
     * During a lock nothing does anything.
     */
    fun routeInDialog(input: DialogInput, mainEnabled: Boolean, locked: Boolean, arrowsStep: Boolean = false): RoutedAction? = when {
        locked -> null
        else -> when (input) {
            DialogInput.ESCAPE, DialogInput.MOUSE_BACK -> RoutedAction.DialogSafe
            DialogInput.ENTER -> RoutedAction.DialogMain.takeIf { mainEnabled }
            DialogInput.LEFT_ARROW -> RoutedAction.Previous.takeIf { arrowsStep }
            DialogInput.RIGHT_ARROW -> RoutedAction.Next.takeIf { arrowsStep }
        }
    }
}
