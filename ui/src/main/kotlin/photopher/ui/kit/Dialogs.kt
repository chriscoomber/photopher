package photopher.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection.Companion.Next
import androidx.compose.ui.focus.FocusDirection.Companion.Previous
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import photopher.ui.theme.Theme

/** The test tag of the open dialog's frame. */
const val DIALOG_TAG = "dialog"

/** The test tag of the open dialog's main button. */
const val DIALOG_MAIN_TAG = "dialogMain"

/** The share of the window's height a dialog may take at most; taller content scrolls inside it. */
private const val DIALOG_MAX_HEIGHT_SHARE = 0.9f

/**
 * Puts [dialog] over the whole window, on the scrim, which is hit by every click so nothing behind the dialog can be
 * used. The dialog opens centred; after that its top stays where it is while [key] is the same, so when its content
 * grows or shrinks (a reason line comes or goes) only its bottom moves and the box being typed in never jumps. It
 * moves up only as far as needed to stay inside the window. It is at most 90% of the window's height and as wide as
 * the theme says, or the window less its margins if narrower.
 *
 * The keyboard stays in the dialog: Tab goes round its controls, Shift+Tab the other way, and the arrow keys stop at its
 * edge. A dialog puts the focus on its first control itself, with [focusOnOpen], and [focus] follows it. The window behind must not take the
 * focus while a dialog is open (its own code could ask for it): that is the caller's.
 */
@Composable
fun DialogHost(key: Any, focus: DialogFocus, dialog: @Composable () -> Unit) {
    val sizes = Theme.sizes
    val margin = Theme.spacing.s4
    // Not Compose state: the top is decided while placing, and remembering it must not ask for another layout.
    val openedTop = remember(key) { intArrayOf(UNSET) }
    // The control with the focus goes together with the dialog, without a word to the group round it.
    DisposableEffect(focus) { onDispose { focus.isInDialog = false } }
    Box(
        Modifier
            .fillMaxSize()
            .background(Theme.colors.scrim)
            // Being hit is enough: pointer events go to the topmost element hit, so nothing behind the scrim gets
            // them. Consuming them here as well would cancel the dialog's own clicks, which see consumption.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent()
                }
            },
    ) {
        Layout(
            content = { CompositionLocalProvider(LocalDialogFocus provides null, LocalOpenDialogFocus provides focus, content = dialog) },
            modifier = Modifier.fillMaxSize().keepsKeyboard(focus),
        ) { measurables, constraints ->
            val width = minOf(sizes.dialogWidth.roundToPx(), constraints.maxWidth - 2 * margin.roundToPx())
                .coerceAtLeast(minOf(sizes.dialogMinWidth.roundToPx(), constraints.maxWidth))
            val maxHeight = (constraints.maxHeight * DIALOG_MAX_HEIGHT_SHARE).toInt()
            val placeable = measurables.single().measure(Constraints(minWidth = width, maxWidth = width, maxHeight = maxHeight))
            if (openedTop[0] == UNSET) openedTop[0] = (constraints.maxHeight - placeable.height) / 2
            val top = minOf(openedTop[0], constraints.maxHeight - placeable.height).coerceAtLeast(0)
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place((constraints.maxWidth - width) / 2, top)
            }
        }
    }
}

private const val UNSET = -1

/** Keeps the keyboard in the dialog this is given to, as [DialogHost] says, and tells [focus] whether it is there. */
@Composable
internal fun Modifier.keepsKeyboard(focus: DialogFocus): Modifier {
    val focusManager = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        if (event.key != Key.Tab) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) {
            val (direction, opposite) = if (event.isShiftPressed) Previous to Next else Next to Previous
            // Refused at the last control: back to the one at the other end, the only way Compose has to go round.
            if (!focusManager.moveFocus(direction)) while (focusManager.moveFocus(opposite)) Unit
        }
        true
    }
        .onFocusChanged { focus.isInDialog = it.hasFocus }
        .focusRequester(focus.controls)
        .focusProperties { onExit = { cancelFocusChange() } }
        .focusGroup()
}

/**
 * A dialog's frame: Surface, rounded, with a shadow (a white edge and no shadow in high contrast). The [title] stays
 * at the top and the [buttons] row at the bottom (right-aligned, safe button first); the [body] between them scrolls
 * when the dialog would be taller than [DialogHost] allows, so the buttons are always in view. One [overPhoto], with no
 * scrim behind it, always has an edge, which shows where it ends on a white photo.
 */
@Composable
fun DialogFrame(title: String, buttons: @Composable RowScope.() -> Unit, overPhoto: Boolean = false, body: @Composable ColumnScope.() -> Unit) {
    val spacing = Theme.spacing
    val radius = Theme.shapes.dialog
    val colors = Theme.colors
    val ownEdge = overPhoto && colors.dialogEdge == Color.Transparent
    Column(
        Modifier
            .elevated(Theme.elevation.level3, radius)
            .edged(radius, colors.surface, if (ownEdge) colors.border else colors.dialogEdge, if (ownEdge) Theme.shapes.controlEdge else DIALOG_EDGE)
            .padding(spacing.s5)
            .testTag(DIALOG_TAG),
    ) {
        KitText(title, TextKind.TITLE)
        // Fill = false: the body takes only the height it needs, up to what the title and buttons leave.
        Box(Modifier.weight(1f, fill = false).padding(top = spacing.s3)) {
            val scroll = rememberScrollState()
            val scrolls = scroll.canScrollForward || scroll.canScrollBackward
            // Room for the scroll bar only while it shows. A narrower body is never shorter, so this can't flip back and forth.
            val barRoom = if (scrolls) Theme.sizes.scrollBarWidth + spacing.s2 else 0.dp
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(end = barRoom), content = body)
            if (scrolls) {
                Box(Modifier.matchParentSize()) { KitScrollbar(rememberScrollbarAdapter(scroll)) }
            }
        }
        Row(
            Modifier.align(Alignment.End).padding(top = spacing.s5),
            horizontalArrangement = Arrangement.spacedBy(spacing.s3),
            verticalAlignment = Alignment.CenterVertically,
            content = buttons,
        )
    }
}

/** The high-contrast dialog edge's width (the other appearances draw none). */
internal val DIALOG_EDGE = 3.dp
