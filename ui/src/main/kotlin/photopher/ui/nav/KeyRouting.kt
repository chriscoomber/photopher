package photopher.ui.nav

/** The inputs that mean "go back out": the Escape key and the mouse's back button. */
enum class BackInput { ESCAPE, MOUSE_BACK }

/** The keys the photo view uses besides Escape. */
enum class PhotoKey { LEFT_ARROW, RIGHT_ARROW, CTRL_C }

/** The keys an open dialog answers. */
enum class DialogKey { ESCAPE, ENTER }

/** Where the user is, as far as keys and the mouse's back button are concerned. */
enum class Where { TOP_LEVEL, INSIDE_A_GROUP, PHOTO_VIEW, LEFT_OUT_IMAGES, ALBUM }

/** What a routed input does. Later screens (full window mode) add their own actions. */
sealed interface RoutedAction {
    /** Go up one level in My photos. */
    data object Up : RoutedAction

    /** Leave the photo view for the group or album it was opened from. */
    data object Back : RoutedAction

    /** Step to the previous photo (nothing happens at the first). */
    data object Previous : RoutedAction

    /** Step to the next photo (nothing happens at the last). */
    data object Next : RoutedAction

    /** Copy the photo on screen. */
    data object Copy : RoutedAction

    /** End selecting; the photos ticked can be brought back. */
    data object StopSelecting : RoutedAction

    /** Press the open dialog's safe button (Cancel, or OK in a dialog with one button). */
    data object DialogSafe : RoutedAction

    /** Press the open dialog's main button. */
    data object DialogMain : RoutedAction
}

/**
 * What Escape, the mouse's back button, the arrows and Ctrl+C mean where the user is. In My photos Escape and the
 * back button go up one level, and do nothing at the top level. In the photo view they go back, the arrows step and
 * Ctrl+C copies. In the left-out images and in an album none of them does anything: there is nothing to go up or back
 * to. During a lock nothing does anything. An open dialog comes first, before all of these: the caller routes keys
 * with [routeInDialog] while one is open and no other key acts behind it. Then, while selecting, Escape stops selecting; the
 * mouse's back button only ever moves. A later feature puts full window mode after selecting, in the order the design gives
 * for Escape. Pure.
 */
object KeyRouting {
    /** The action for [input] at [where], or null when it does nothing. [selecting]: she is selecting photos there. */
    fun route(input: BackInput, where: Where, locked: Boolean, selecting: Boolean = false): RoutedAction? = when {
        locked -> null
        selecting && input == BackInput.ESCAPE -> RoutedAction.StopSelecting
        else -> when (where) {
            Where.TOP_LEVEL, Where.LEFT_OUT_IMAGES, Where.ALBUM -> null
            Where.INSIDE_A_GROUP -> RoutedAction.Up
            Where.PHOTO_VIEW -> RoutedAction.Back
        }
    }

    /** The action for [key] at [where], or null when it does nothing (anywhere but the photo view). */
    fun route(key: PhotoKey, where: Where, locked: Boolean): RoutedAction? = when {
        locked || where != Where.PHOTO_VIEW -> null
        else -> when (key) {
            PhotoKey.LEFT_ARROW -> RoutedAction.Previous
            PhotoKey.RIGHT_ARROW -> RoutedAction.Next
            PhotoKey.CTRL_C -> RoutedAction.Copy
        }
    }

    /**
     * The action for [key] while a dialog is open: Escape is its safe button; Enter, in its name box, its main button,
     * only while that is not greyed out ([mainEnabled]). During a lock neither does anything.
     */
    fun routeInDialog(key: DialogKey, mainEnabled: Boolean, locked: Boolean): RoutedAction? = when {
        locked -> null
        key == DialogKey.ESCAPE -> RoutedAction.DialogSafe
        mainEnabled -> RoutedAction.DialogMain
        else -> null
    }
}
