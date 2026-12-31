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
import androidx.compose.foundation.layout.Column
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
 * The kinds of button: the one main action of a screen, every other action, an earlier part of the "where am I"
 * path (a secondary button with heading-size words and less padding), the action of a risky dialog, whose safe button
 * is the primary one, the side bar's own action (a secondary button with less padding, for the narrow bar), the main and other buttons on the
 * dark message bar, and a button over a photo that fills the window,
 * whose edge and shadow set it off from a photo of any colour.
 */
enum class ButtonKind { PRIMARY, SECONDARY, PATH_PART, CAUTION, SIDE_BAR_ACTION, ON_INK_MAIN, ON_INK, OVER_PHOTO }

/** Where a button's icon sits: before the words, after them, or above them (the photo view's big Previous and Next). */
enum class IconPlacement { BEFORE, AFTER, ABOVE }

/** The three colours of a control in one state. */
internal data class ControlColors(val fill: Color, val edge: Color, val text: Color)

/** Cross-fades to [target] over the theme's hover time (instant with fewer animations). */
@Composable
internal fun fadedTo(target: Color): State<Color> =
    animateColorAsState(target, tween(Theme.motion.hoverMillis), label = "controlColour")

/**
 * A button with a visible edge in every state: resting, hovered, pressed, focused (ring) and greyed out.
 * It reads [LocalInputLocked]: during a lock it is greyed out and ignores clicks. [tall] makes the main
 * action of a screen bigger; [onTint] uses the edge that stays visible on a tinted background. [icon] sits where
 * [iconPlacement] says, in the words' colour. [modifier] sizes the button (for example to fill a fixed size).
 * [userData] marks words that are the user's own (a folder name on a path part).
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
    iconPlacement: IconPlacement = IconPlacement.BEFORE,
    userData: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val sizes = Theme.sizes
    val active = enabled && !LocalInputLocked.current
    val onInk = kind == ButtonKind.ON_INK_MAIN || kind == ButtonKind.ON_INK
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()

    val look = when {
        !active && onInk -> ControlColors(Color.Transparent, colors.inkLine, colors.inkDisabledText)
        !active -> ControlColors(colors.disabledFill, colors.disabledEdge, colors.disabledText)
        kind == ButtonKind.ON_INK_MAIN -> when {
            pressed || hovered -> ControlColors(colors.onInkMainHoverFill, colors.inkHoverEdge, colors.onInkMainHoverText)
            else -> ControlColors(colors.onInkMainFill, colors.onInkMainEdge, colors.onInkMainText)
        }
        kind == ButtonKind.ON_INK -> when {
            pressed || hovered -> ControlColors(colors.inkHover, colors.onInk, colors.onInk)
            else -> ControlColors(Color.Transparent, colors.onInk, colors.onInk)
        }
        kind == ButtonKind.PRIMARY -> when {
            pressed -> ControlColors(colors.primaryPressedFill, colors.primaryPressedEdge, colors.primaryPressedText)
            hovered -> ControlColors(colors.primaryHoverFill, colors.primaryHoverEdge, colors.primaryHoverText)
            else -> ControlColors(colors.primaryFill, colors.primaryEdge, colors.primaryText)
        }
        kind == ButtonKind.CAUTION -> when {
            pressed -> ControlColors(colors.cautionPressedFill, colors.error, colors.cautionPressedText)
            hovered -> ControlColors(colors.cautionHoverFill, colors.error, colors.error)
            else -> ControlColors(colors.surface, colors.error, colors.error)
        }
        else -> {
            val resting = when {
                kind == ButtonKind.OVER_PHOTO -> colors.text
                onTint || kind == ButtonKind.SIDE_BAR_ACTION -> colors.borderOnTint
                else -> colors.border
            }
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
        // As far apart as in ordinary text, for words that wrap; one line of them sits in the middle of the button either way.
        else -> (if (active) Theme.type.label else Theme.type.labelDisabled).copy(lineHeight = Theme.type.body.lineHeight)
    }
    val padding = when {
        kind == ButtonKind.PATH_PART -> Theme.spacing.s3
        // The big step buttons have a fixed width, in which "Previous" needs the room.
        iconPlacement == IconPlacement.ABOVE || kind == ButtonKind.SIDE_BAR_ACTION -> Theme.spacing.s2
        else -> sizes.buttonPaddingH
    }

    // In high contrast the fill stays black under the pointer, so the thicker edge is what shows it.
    val edgeWidth = if (kind == ButtonKind.CAUTION && active && (hovered || pressed)) shapes.cautionActiveEdge else shapes.controlEdge

    val ringColor = if (onInk) colors.focusRingOnInk else colors.focusRing
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .canOpenDialog()
            .heightIn(min = if (tall) sizes.primaryTallHeight else sizes.minTarget)
            .pointerHoverIcon(if (active) PointerIcon.Hand else PointerIcon.Default)
            .focusRing(focused, shapes.control, ringColor)
            .then(
                if (kind == ButtonKind.OVER_PHOTO) {
                    Modifier.elevated(Theme.elevation.level2, shapes.control).outlined(shapes.control, colors.overPhotoOutline, shapes.controlEdge)
                } else {
                    Modifier
                },
            )
            .edged(shapes.control, fill, edge, edgeWidth, dashed = !active && shapes.disabledEdgeDashed)
            .hoverable(interaction, enabled = active)
            .clickable(interaction, indication = null, enabled = active, role = Role.Button, onClick = onClick)
            // The height is for words that wrap: one line fits in the least height with it.
            .padding(horizontal = padding, vertical = Theme.spacing.s2),
    ) {
        val words = @Composable { ThemedText(AnnotatedString(text), style, textColor, TextAlign.Center, userData) }
        if (iconPlacement == IconPlacement.ABOVE) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Theme.spacing.s2)) {
                icon?.let { KitIconView(it, textColor) }
                words()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Theme.spacing.s2)) {
                if (iconPlacement == IconPlacement.BEFORE) icon?.let { KitIconView(it, textColor) }
                words()
                if (iconPlacement == IconPlacement.AFTER) icon?.let { KitIconView(it, textColor) }
            }
        }
    }
}
