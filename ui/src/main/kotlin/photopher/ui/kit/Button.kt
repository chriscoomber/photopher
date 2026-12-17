package photopher.ui.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import photopher.ui.theme.Theme

/**
 * The kinds of button: the one main action of a screen, every other action, and an earlier part of the "where am I"
 * path (a secondary button with heading-size words and less padding).
 */
enum class ButtonKind { PRIMARY, SECONDARY, PATH_PART }

/** The three colours of a control in one state. */
internal data class ControlColors(val fill: Color, val edge: Color, val text: Color)

/** Cross-fades to [target] over the theme's hover time (instant with fewer animations). */
@Composable
internal fun fadedTo(target: Color): State<Color> =
    animateColorAsState(target, tween(Theme.motion.hoverMillis), label = "controlColour")

/**
 * A button with a visible edge in every state: resting, hovered, pressed, focused (ring) and greyed out.
 * It reads [LocalInputLocked]: during a lock it is greyed out and ignores clicks. [tall] makes the main
 * action of a screen bigger; [onTint] uses the edge that stays visible on a tinted background. [icon] sits before
 * the words, in their colour. [userData] marks words that are the user's own (a folder name on a path part).
 * Long words wrap inside the button rather than being cut off.
 *
 * Shows the hand pointer while it can be clicked.
 */
@Composable
fun KitButton(
    text: String,
    kind: ButtonKind,
    enabled: Boolean = true,
    tall: Boolean = false,
    onTint: Boolean = false,
    icon: KitIcon? = null,
    userData: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val sizes = Theme.sizes
    val active = enabled && !LocalInputLocked.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()

    val look = when {
        !active -> ControlColors(colors.disabledFill, colors.disabledEdge, colors.disabledText)
        kind == ButtonKind.PRIMARY -> when {
            pressed -> ControlColors(colors.primaryPressedFill, colors.primaryPressedEdge, colors.primaryPressedText)
            hovered -> ControlColors(colors.primaryHoverFill, colors.primaryHoverEdge, colors.primaryHoverText)
            else -> ControlColors(colors.primaryFill, colors.primaryEdge, colors.primaryText)
        }
        else -> {
            val resting = if (onTint) colors.borderOnTint else colors.border
            when {
                pressed -> ControlColors(colors.pressed, colors.pressedEdge, colors.pressedText)
                hovered -> ControlColors(colors.hover, colors.hoverEdge, colors.hoverText)
                else -> ControlColors(colors.surface, resting, colors.text)
            }
        }
    }
    val fill by fadedTo(look.fill)
    val edge by fadedTo(look.edge)
    val textColor by fadedTo(look.text)
    val style = when {
        kind == ButtonKind.PATH_PART -> if (active) Theme.type.heading else Theme.type.headingDisabled
        else -> if (active) Theme.type.label else Theme.type.labelDisabled
    }
    val padding = if (kind == ButtonKind.PATH_PART) Theme.spacing.s3 else sizes.buttonPaddingH

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = if (tall) sizes.primaryTallHeight else sizes.minTarget)
            .pointerHoverIcon(if (active) PointerIcon.Hand else PointerIcon.Default)
            .focusRing(focused, shapes.control)
            .edged(shapes.control, fill, edge, shapes.controlEdge, dashed = !active && shapes.disabledEdgeDashed)
            .hoverable(interaction, enabled = active)
            .clickable(interaction, indication = null, enabled = active, role = Role.Button, onClick = onClick)
            .padding(horizontal = padding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Theme.spacing.s2)) {
            icon?.let { KitIconView(it, textColor) }
            ThemedText(AnnotatedString(text), style, textColor, TextAlign.Center, userData)
        }
    }
}
