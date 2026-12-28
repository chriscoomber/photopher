package photopher.ui.kit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import photopher.ui.theme.tabular
import photopher.ui.theme.Theme

/**
 * The Welcome row: a tick box, a folder's [name] and its [place]. The whole row is the click target, and
 * Space or Enter on the focused row toggles it. A ticked row has a tick as well as colour. [name] and [place]
 * are the user's own data. During a lock it ignores input.
 */
@Composable
fun TickRow(name: String, place: String, ticked: Boolean, onToggle: () -> Unit) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val sizes = Theme.sizes
    val spacing = Theme.spacing
    val active = !LocalInputLocked.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()

    val fill = when {
        ticked -> colors.chosen
        hovered && active -> colors.hover
        else -> colors.surface
    }
    val edge = when {
        ticked -> colors.chosenEdge
        hovered && active -> colors.hoverEdge
        else -> colors.borderOnTint
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s4),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = sizes.welcomeRowMinHeight)
            .pointerHoverIcon(if (active) PointerIcon.Hand else PointerIcon.Default)
            .focusRing(focused, shapes.card)
            .edged(shapes.card, fill, edge, shapes.controlEdge)
            .hoverable(interaction, enabled = active)
            .toggleable(
                value = ticked, interactionSource = interaction, indication = null, enabled = active,
                role = Role.Checkbox, onValueChange = { onToggle() },
            )
            .padding(vertical = spacing.s3, horizontal = spacing.s4),
    ) {
        TickBox(ticked, tickedFill = colors.tickedFill, tickedEdge = colors.tickedEdge)
        Column(Modifier.weight(1f)) {
            KitText(name, TextKind.TILE_NAME, userData = true)
            KitText(place, TextKind.SMALL, if (ticked) TextTone.ON_CHOSEN else TextTone.MUTED, userData = true)
        }
    }
}

/** The square tick box of a Welcome row or a photo: filled with [tickedFill], with a tick mark, when [ticked]. */
@Composable
internal fun TickBox(ticked: Boolean, tickedFill: Color, tickedEdge: Color) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val sizes = Theme.sizes
    val fill = if (ticked) tickedFill else colors.tickBoxFill
    val edge = if (ticked) tickedEdge else colors.tickBoxEdge
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(sizes.tickBox).edged(shapes.small, fill, edge, shapes.controlEdge),
    ) {
        if (ticked) TickIcon(colors.tickMark)
    }
}

/** The test tag of the warning triangle in a side bar item. */
const val WARNING_ICON_TAG = "warningIcon"

/**
 * An item of the side bar: [text] with its edge, filled in the Current look when [current]. Hovered and pressed
 * looks apply only to an item that is not current; one that is not [enabled], or locked, is greyed out, its words go regular and it can't be clicked.
 * Clicking the current item does nothing (the caller's [onClick] decides). [warning] puts the warning triangle before the
 * words, and [icon] another icon, in the words' colour. [userData] marks words that are the user's own (an album's name). Numbers in the words have equal-width digits, so a count that goes up doesn't make them jump.
 */
@Composable
fun PlaceItem(
    text: String,
    current: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    warning: Boolean = false,
    icon: KitIcon? = null,
    userData: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val sizes = Theme.sizes
    val spacing = Theme.spacing
    val active = enabled && !LocalInputLocked.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()

    val look = when {
        !active -> ControlColors(colors.disabledFill, colors.disabledEdge, colors.disabledText)
        current -> ControlColors(colors.chosen, colors.chosenEdge, colors.onChosen)
        pressed -> ControlColors(colors.pressed, colors.pressedEdge, colors.pressedText)
        hovered -> ControlColors(colors.hover, colors.hoverEdge, colors.hoverText)
        else -> ControlColors(colors.background, colors.borderOnTint, colors.text)
    }
    val fill by fadedTo(look.fill)
    val edge by fadedTo(look.edge)
    val textColor by fadedTo(look.text)
    val showBar = current && active
    val barColor = colors.accent
    val warningColor = when {
        !active -> colors.disabledText
        current || pressed -> colors.warningOnChosen
        else -> colors.warningEdge
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s2),
        modifier = modifier
            .canOpenDialog()
            .fillMaxWidth()
            .heightIn(min = sizes.minTarget)
            .pointerHoverIcon(if (active) PointerIcon.Hand else PointerIcon.Default)
            .focusRing(focused, shapes.control)
            .edged(shapes.control, fill, edge, shapes.controlEdge, dashed = !active && shapes.disabledEdgeDashed)
            .drawBehind {
                if (showBar) {
                    val inset = shapes.controlEdge.toPx()
                    drawRect(barColor, Offset(inset, inset), Size(shapes.leftBar.toPx(), size.height - 2 * inset))
                }
            }
            .hoverable(interaction, enabled = active)
            .clickable(interaction, indication = null, enabled = active, role = Role.Button, onClick = onClick)
            .padding(start = spacing.s4, top = spacing.s2, end = spacing.s3, bottom = spacing.s2),
    ) {
        val style = if (active) Theme.type.bodySemibold else Theme.type.body
        if (warning) Box(Modifier.testTag(WARNING_ICON_TAG)) { WarningIcon(warningColor) }
        icon?.let { KitIconView(it, textColor) }
        ThemedText(AnnotatedString(text), tabular(style), textColor, userData = userData)
    }
}
