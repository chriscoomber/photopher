package photopher.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import photopher.ui.theme.Theme

/**
 * The yellow box in a dialog around something the user can't get back: the warning triangle and [text], across the whole width. It has
 * no button.
 */
@Composable
fun YellowNote(text: AnnotatedString, modifier: Modifier = Modifier) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val spacing = Theme.spacing
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(shapes.control))
            .edged(shapes.control, colors.warningFill, colors.warningEdge, NOTE_EDGE),
    ) {
        Box(Modifier.width(shapes.leftBar).fillMaxHeight().background(colors.warningEdge))
        Row(Modifier.padding(vertical = spacing.s3, horizontal = spacing.s4), horizontalArrangement = Arrangement.spacedBy(spacing.s3)) {
            WarningIcon(colors.yellowNoteIcon)
            KitText(text, TextKind.BODY, TextTone.ON_WARNING, modifier = Modifier.weight(1f))
        }
    }
}

private val NOTE_EDGE = 1.dp
