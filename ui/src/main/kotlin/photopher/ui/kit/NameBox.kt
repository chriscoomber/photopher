package photopher.ui.kit

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import photopher.ui.theme.Theme

/** The test tag of a name box. */
const val NAME_BOX_TAG = "nameBox"

/** The test tag of the reason line under a name box. */
const val REASON_LINE_TAG = "reasonLine"

/**
 * A one-line name box, the full width it is given: Surface fill, Border edge, Body text. Focused, the edge is
 * Accent with the focus ring; with a [problem] (a name that can't be used) the edge is Error. During a lock it takes
 * the greyed-out look and ignores typing, and what was typed stays visible. [focusRequester] lets the dialog put the
 * cursor in it when it opens, and the dialog's [DialogFocus] is told while the cursor is in it.
 */
@Composable
fun NameBox(value: TextFieldValue, onValueChange: (TextFieldValue) -> Unit, problem: Boolean, focusRequester: FocusRequester) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val locked = LocalInputLocked.current
    val dialogFocus = LocalOpenDialogFocus.current
    DisposableEffect(dialogFocus) { onDispose { dialogFocus?.isInNameBox = false } }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val edge = when {
        locked -> colors.disabledEdge
        problem -> colors.error
        focused -> colors.accent
        else -> colors.border
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = !locked,
        singleLine = true,
        textStyle = Theme.type.body.copy(color = if (locked) colors.disabledText else colors.text),
        cursorBrush = SolidColor(colors.text),
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { dialogFocus?.isInNameBox = it.isFocused }
            .testTag(NAME_BOX_TAG),
        decorationBox = { inner ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Theme.sizes.textBoxHeight)
                    .focusRing(focused, shapes.control, always = true)
                    .edged(shapes.control, if (locked) colors.disabledFill else colors.surface, edge, shapes.controlEdge, dashed = locked && shapes.disabledEdgeDashed)
                    .padding(horizontal = Theme.spacing.s3),
            ) { inner() }
        },
    )
}

/**
 * The line under a name box saying why. Plain guidance (nothing wrong): Body Muted, no icon. A [problem] (the name
 * can't be used): Body Semibold in Error, after the alert icon.
 */
@Composable
fun ReasonLine(text: AnnotatedString, problem: Boolean, modifier: Modifier = Modifier) {
    if (!problem) {
        KitText(text, TextKind.BODY, TextTone.MUTED, modifier = modifier.testTag(REASON_LINE_TAG))
        return
    }
    val error = Theme.colors.error
    Row(modifier.testTag(REASON_LINE_TAG), horizontalArrangement = Arrangement.spacedBy(Theme.spacing.s2), verticalAlignment = Alignment.Top) {
        AlertIcon(error)
        ThemedText(text, Theme.type.bodySemibold, error)
    }
}
