package photopher.ui.kit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import photopher.ui.theme.Theme
import photopher.ui.theme.tabular

/** The end of an album's row in a dialog. */
sealed interface AlbumRowEnd {
    /** How many photos the album holds, in finished words. */
    class Count(val text: String) : AlbumRowEnd

    /** The album can't be chosen: a tick and [text] say why, and the row is greyed out. */
    class Held(val text: String) : AlbumRowEnd
}

/**
 * A row of a dialog's list of albums: a full-width button with [name] on the left (which wraps, never cut off) and [end]
 * on the right. [icon] sits before the name. [userData] marks the name as the user's own. Greyed out it ignores
 * clicks, as it does during a lock.
 */
@Composable
fun AlbumRow(
    name: String,
    end: AlbumRowEnd?,
    modifier: Modifier = Modifier,
    icon: KitIcon? = null,
    userData: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val spacing = Theme.spacing
    val active = end !is AlbumRowEnd.Held && !LocalInputLocked.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val look = when {
        !active -> ControlColors(colors.disabledFill, colors.disabledEdge, colors.disabledText)
        pressed -> ControlColors(colors.pressed, colors.pressedEdge, colors.pressedText)
        hovered -> ControlColors(colors.hover, colors.hoverEdge, colors.hoverText)
        else -> ControlColors(colors.surface, colors.border, colors.text)
    }
    val fill by fadedTo(look.fill)
    val edge by fadedTo(look.edge)
    val textColor by fadedTo(look.text)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s2),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Theme.sizes.albumRowMinHeight)
            .pointerHoverIcon(if (active) PointerIcon.Hand else PointerIcon.Default)
            .focusRing(focused, shapes.control)
            .edged(shapes.control, fill, edge, shapes.controlEdge, dashed = !active && shapes.disabledEdgeDashed)
            .hoverable(interaction, enabled = active)
            .clickable(interaction, indication = null, enabled = active, role = Role.Button, onClick = onClick)
            .padding(vertical = spacing.s2, horizontal = spacing.s4),
    ) {
        icon?.let { KitIconView(it, textColor) }
        ThemedText(AnnotatedString(name), Theme.type.tileName, textColor, userData = userData, modifier = Modifier.weight(1f))
        when (end) {
            null -> Unit
            is AlbumRowEnd.Count -> ThemedText(AnnotatedString(end.text), tabular(Theme.type.small), textColor)
            is AlbumRowEnd.Held -> {
                TickIcon(textColor)
                ThemedText(AnnotatedString(end.text), Theme.type.small, textColor)
            }
        }
    }
}

/** The test tag of the album screen's heading. */
const val ALBUM_HEADING_TAG = "albumHeading"

/** An album's heading: its [title], with [count] in muted text beside it, or under it when the title is too long. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlbumHeading(title: AnnotatedString, count: String, modifier: Modifier = Modifier) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.s3),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = modifier.testTag(ALBUM_HEADING_TAG),
    ) {
        KitText(title, TextKind.TITLE)
        KitText(count, TextKind.BODY, TextTone.MUTED, tabularDigits = true)
    }
}
