package photopher.ui.kit

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import photopher.ui.theme.Theme

/** One choice of a joined row: its words, whether it is the one in force, and what pressing it does. */
data class JoinedChoice(val text: String, val chosen: Boolean, val onChoose: () -> Unit)

/**
 * A question with its few answers always in view: [label], then the [choices] joined in one row, sharing their edges
 * with only the outer corners rounded. The one in force has the chosen look and a tick, so it doesn't rely on colour.
 * Where the two don't fit beside each other (long words in larger text), the choices go under the label as a whole.
 *
 * Every choice calls its action when pressed, the one in force too: the caller decides that nothing happens then.
 *
 * During a lock ([LocalInputLocked]) every choice is greyed out and ignores clicks; the one in force keeps its tick.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JoinedChoices(label: String, choices: List<JoinedChoice>) {
    val radius = Theme.shapes.control
    FlowRow(
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.s3),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.s2),
    ) {
        KitText(label, TextKind.BODY_SEMIBOLD)
        // Overlapping by one edge's width makes neighbours share it.
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(-Theme.shapes.controlEdge)) {
            choices.forEachIndexed { index, choice ->
                val start = if (index == 0) radius else 0.dp
                val end = if (index == choices.lastIndex) radius else 0.dp
                Choice(choice, RoundedCornerShape(topStart = start, topEnd = end, bottomEnd = end, bottomStart = start))
            }
        }
    }
}

@Composable
private fun Choice(choice: JoinedChoice, shape: RoundedCornerShape) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val sizes = Theme.sizes
    val active = !LocalInputLocked.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()

    val look = when {
        !active -> ControlColors(colors.disabledFill, colors.disabledEdge, colors.disabledText)
        choice.chosen -> ControlColors(colors.chosen, colors.chosenEdge, colors.onChosen)
        pressed -> ControlColors(colors.pressed, colors.pressedEdge, colors.pressedText)
        hovered -> ControlColors(colors.hover, colors.hoverEdge, colors.hoverText)
        else -> ControlColors(colors.surface, colors.border, colors.text)
    }
    // Hovering fades like every control, but a change of choice is instant: a new key starts at its own colours.
    val shown = key(choice.chosen) {
        ControlColors(fadedTo(look.fill).value, fadedTo(look.edge).value, fadedTo(look.text).value)
    }
    // The edge a choice shares is drawn by the one on top: the choice in force, or the one under the pointer.
    val layer = when {
        focused -> 3f
        choice.chosen -> 2f
        hovered -> 1f
        else -> 0f
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.s2, Alignment.CenterHorizontally),
        modifier = Modifier
            .zIndex(layer)
            .heightIn(min = sizes.minTarget)
            .pointerHoverIcon(if (active) PointerIcon.Hand else PointerIcon.Default)
            .focusRing(focused, shape)
            .edged(shape, shown.fill, shown.edge, shapes.controlEdge, dashed = !active && shapes.disabledEdgeDashed)
            .hoverable(interaction, enabled = active)
            .selectable(choice.chosen, interaction, indication = null, enabled = active, role = Role.RadioButton, onClick = choice.onChoose)
            .padding(horizontal = sizes.buttonPaddingH),
    ) {
        if (choice.chosen) TickIcon(shown.text)
        ThemedText(AnnotatedString(choice.text), if (active) Theme.type.label else Theme.type.labelDisabled, shown.text)
    }
}
