package photopher.ui.kit

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import photopher.ui.strings.Res
import photopher.ui.strings.busy_please_wait
import photopher.ui.theme.Theme
import photopher.ui.theme.tabular

/** The veil over everything while the app is locked: the page colour, see-through. Draws only; input is stopped elsewhere. */
@Composable
fun Veil(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier.background(Theme.colors.veil))
}

/**
 * The empty-state block: a [heading] and perhaps a [body] in a tinted card, centred, [Theme.spacing] from the top of
 * the area it is in, with its [action] (its buttons, if any) under them. [more] are more lines under the body. It scrolls
 * when the area is too short for it. In high contrast the card is black with a
 * white edge.
 */
@Composable
fun EmptyStateBlock(heading: String, body: AnnotatedString? = null, more: List<AnnotatedString> = emptyList(), action: (@Composable () -> Unit)? = null) {
    val spacing = Theme.spacing
    KitVerticalScroll {
        Box(
            Modifier.fillMaxWidth().padding(top = spacing.s7, start = spacing.s4, end = spacing.s4, bottom = spacing.s4),
            contentAlignment = Alignment.TopCenter,
        ) {
            GlowBlock {
                KitText(heading, TextKind.TITLE, align = TextAlign.Center)
                if (body != null) KitText(body, TextKind.BODY, align = TextAlign.Center, modifier = Modifier.padding(top = spacing.s2))
                for (line in more) KitText(line, TextKind.BODY, align = TextAlign.Center, tabularDigits = true, modifier = Modifier.padding(top = spacing.s2))
                if (action != null) Box(Modifier.padding(top = spacing.s5)) { action() }
            }
        }
    }
}

/** The tinted card of an empty state, with [content] in a centred column. */
@Composable
internal fun GlowBlock(content: @Composable ColumnScope.() -> Unit) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    Column(
        Modifier
            .widthIn(max = Theme.sizes.emptyStateMaxWidth)
            .fillMaxWidth()
            .background(colors.glow.toBrush(), RoundedCornerShape(shapes.dialog))
            .edged(shapes.dialog, Color.Transparent, colors.text, shapes.emptyStateEdge)
            .padding(vertical = Theme.spacing.s6, horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/**
 * The busy sign: a card with the spinner and "Please wait", centred across the area it fills, its centre at 45%
 * of that area's height.
 */
@Composable
fun BusySign(modifier: Modifier = Modifier.fillMaxSize()) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val spacing = Theme.spacing
    Layout(
        modifier = modifier,
        content = {
            Column(
                Modifier
                    .elevated(Theme.elevation.level3, shapes.dialog)
                    .edged(shapes.dialog, colors.surface, colors.edge, shapes.controlEdge)
                    .padding(vertical = 20.dp, horizontal = spacing.s6),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spinner()
                KitText(
                    stringResource(Res.string.busy_please_wait), TextKind.HEADING, align = TextAlign.Center,
                    modifier = Modifier.padding(top = spacing.s2),
                )
            }
        },
    ) { measurables, constraints ->
        val card = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(constraints.maxWidth, constraints.maxHeight) {
            card.place((constraints.maxWidth - card.width) / 2, (constraints.maxHeight * CENTRE_HEIGHT).toInt() - card.height / 2)
        }
    }
}

private const val CENTRE_HEIGHT = 0.45f

/** The test tag of the progress panel. */
const val PROGRESS_PANEL_TAG = "progressPanel"

/**
 * The progress panel: [heading], a [secondLine], a bar filled to [fraction] (0 to 1) and a last line. The last
 * line is [note], with [countText] in front of it in semibold when it is not null. With neither, the last line
 * stays as an empty line, so the panel does not grow when the count first appears. The bar glides to each new
 * fraction (at once with fewer animations).
 */
@Composable
fun ProgressPanel(
    heading: String,
    secondLine: String,
    fraction: Float,
    countText: String?,
    note: String = "",
    modifier: Modifier = Modifier,
) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val spacing = Theme.spacing
    val shown = fraction.coerceIn(0f, 1f)
    Column(
        modifier
            .testTag(PROGRESS_PANEL_TAG)
            .fillMaxWidth()
            .elevated(Theme.elevation.level2, shapes.card)
            .edged(shapes.card, colors.surface, colors.accent, shapes.controlEdge)
            .padding(vertical = spacing.s4, horizontal = 20.dp),
    ) {
        KitText(heading, TextKind.HEADING)
        KitText(secondLine, TextKind.BODY, modifier = Modifier.padding(top = spacing.s1))
        ProgressBar(shown, Modifier.padding(top = spacing.s3, bottom = spacing.s2))
        val last = lastLine(countText, note)
        // An empty last line keeps its height but is no text: there is nothing to read or translate in it.
        KitText(last, TextKind.BODY, modifier = if (last.isEmpty()) Modifier.clearAndSetSemantics {} else Modifier)
    }
}

@Composable
private fun lastLine(countText: String?, note: String): AnnotatedString {
    if (countText == null) return AnnotatedString(note)
    val count = tabular(Theme.type.bodySemibold).toSpanStyle()
    return buildAnnotatedString {
        withStyle(count) { append(countText) }
        if (note.isNotEmpty()) {
            append(" ")
            append(note)
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float, modifier: Modifier) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val animated by animateFloatAsState(fraction, tween(Theme.motion.progressBarMillis, easing = LinearEasing), label = "bar")
    Box(
        modifier
            .fillMaxWidth()
            .height(Theme.sizes.progressBarHeight)
            .edged(shapes.small, colors.surface, colors.border, shapes.controlEdge)
            .padding(shapes.controlEdge)
            .clip(RoundedCornerShape(shapes.small))
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) },
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(animated).background(colors.accent))
    }
}
