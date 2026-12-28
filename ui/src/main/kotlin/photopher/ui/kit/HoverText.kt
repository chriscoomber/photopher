package photopher.ui.kit

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import photopher.ui.theme.Theme

/** How long the pointer must rest on something before its hover text shows. */
private const val HOVER_TEXT_DELAY_MILLIS = 500

/**
 * Shows [text] in a small dark box about half a second after the pointer stops over [content], 8 below the pointer,
 * with no fade. A press hides it. Hover text only ever repeats something that is also on screen elsewhere, so it
 * is never the only way to learn it. A null [text] shows nothing. When not [enabled] (during a lock) [content] is shown without hover text,
 * because the hover handling would otherwise still see the pointer under the lock.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HoverText(text: String?, enabled: Boolean, content: @Composable () -> Unit) {
    if (!enabled || text == null) {
        content()
        return
    }
    TooltipArea(
        tooltip = { HoverTextBox(text) },
        delayMillis = HOVER_TEXT_DELAY_MILLIS,
        tooltipPlacement = TooltipPlacement.CursorPoint(offset = DpOffset(0.dp, Theme.spacing.s2)),
        content = content,
    )
}

/** The box of hover text: Ink with white small words (in high contrast white with black words and a black outline). */
@Composable
private fun HoverTextBox(text: String) {
    val colors = Theme.colors
    val outline = colors.hoverTextOutline
    Box(
        Modifier
            .edged(Theme.shapes.small, colors.hoverTextFill, outline, if (outline == Color.Transparent) 0.dp else Theme.shapes.controlEdge)
            .padding(vertical = Theme.spacing.s1, horizontal = Theme.spacing.s2),
    ) {
        ThemedText(AnnotatedString(text), Theme.type.small, colors.hoverTextText, userData = true)
    }
}
