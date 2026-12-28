package photopher.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/**
 * The keyboard's focus as dialogs open and close: whether it is in the open dialog, and which button of the window had it
 * last, which is the one that opened the dialog. One per window; main thread only.
 */
class DialogFocus {
    /** The open dialog's controls, as a group. */
    internal val controls = FocusRequester()

    /** The button outside any dialog that had the focus last, while it is on screen. */
    internal var opener: FocusRequester? = null

    /** True while a control of the open dialog has the focus. */
    var isInDialog: Boolean = false
        internal set

    /** True while the open dialog's name box has the focus, where Enter means the dialog's main button. */
    var isInNameBox: Boolean = false
        internal set

    /** Puts the focus on the open dialog's first control: for when the one that had it was greyed out, as a lock does. */
    fun enterDialog() {
        controls.requestFocus()
    }

    /** Once no dialog is open, gives the focus back to the button that opened it. False when it has gone or is greyed out. */
    fun returnToOpener(): Boolean = opener?.requestFocus() ?: false
}

/** The window's [DialogFocus], for its buttons to report to; null inside a dialog, whose buttons open nothing to return from. */
val LocalDialogFocus: ProvidableCompositionLocal<DialogFocus?> = staticCompositionLocalOf { null }

/** The window's [DialogFocus] for the name box of the open dialog to report to; null outside a dialog. */
internal val LocalOpenDialogFocus: ProvidableCompositionLocal<DialogFocus?> = staticCompositionLocalOf { null }

/** Makes a control one the focus can go back to when the dialog it opened closes. Put it before what makes it focusable. */
@Composable
internal fun Modifier.canOpenDialog(): Modifier {
    val focus = LocalDialogFocus.current ?: return this
    val here = remember { FocusRequester() }
    DisposableEffect(focus, here) { onDispose { if (focus.opener === here) focus.opener = null } }
    return focusRequester(here).onFocusChanged { if (it.isFocused) focus.opener = here }
}

/** Puts the focus on the control this is given to as [dialog] opens, so the keyboard is in the dialog from the start. */
@Composable
fun Modifier.focusOnOpen(dialog: Any): Modifier {
    val focus = remember(dialog) { FocusRequester() }
    LaunchedEffect(dialog) { focus.requestFocus() }
    return focusRequester(focus)
}
