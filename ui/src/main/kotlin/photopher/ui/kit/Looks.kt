package photopher.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import photopher.ui.theme.ShadowSpec
import photopher.ui.theme.Theme
import photopher.ui.theme.TintDirection
import photopher.ui.theme.TintGradient

/** The brush for a tint: a flat colour is a gradient with the same colour at both ends. */
internal fun TintGradient.toBrush(): Brush = when (direction) {
    TintDirection.TOP_TO_BOTTOM -> Brush.verticalGradient(listOf(start, end))
    TintDirection.TOP_LEFT_TO_BOTTOM_RIGHT ->
        Brush.linearGradient(listOf(start, end), start = Offset.Zero, end = Offset.Infinite)
}

/**
 * [fill] with an edge of [width] in [edge], on rounded corners of [radius]. A transparent edge or a zero
 * width draws no edge. A dashed edge is how high contrast shows a greyed-out control.
 */
internal fun Modifier.edged(radius: Dp, fill: Color, edge: Color, width: Dp, dashed: Boolean = false): Modifier =
    edged(RoundedCornerShape(radius), fill, edge, width, dashed)

/** As the one-radius form, for a [shape] whose corners differ (a choice at the end of a joined row). */
internal fun Modifier.edged(shape: RoundedCornerShape, fill: Color, edge: Color, width: Dp, dashed: Boolean = false): Modifier {
    val filled = this.background(fill, shape)
    if (edge == Color.Transparent || width == 0.dp) return filled
    if (!dashed) return filled.border(width, edge, shape)
    return filled.drawBehind {
        val stroke = width.toPx()
        drawPath(
            outlineOf(shape, outset = -stroke / 2),
            color = edge,
            style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke * 3, stroke * 2))),
        )
    }
}

/** A line of [width] in [color] round the outside of a shape with corners of [radius]; none for a transparent colour. */
internal fun Modifier.outlined(radius: Dp, color: Color, width: Dp): Modifier =
    if (color == Color.Transparent) this
    else drawBehind { drawPath(outlineOf(RoundedCornerShape(radius), outset = width.toPx() / 2), color, style = Stroke(width.toPx())) }

/** A shadow drawn outside the shape; none for [ShadowSpec.None] (high contrast has no shadows). */
@OptIn(ExperimentalComposeUiApi::class)
internal fun Modifier.elevated(spec: ShadowSpec, radius: Dp): Modifier = when (spec) {
    ShadowSpec.None -> this
    is ShadowSpec.Drop -> dropShadow(
        RoundedCornerShape(radius),
        Shadow(radius = spec.blur, color = spec.color, offset = DpOffset(0.dp, spec.offsetY)),
    )
}

/**
 * The focus ring: drawn round the control, outside it, only while the control has focus and the keyboard has
 * been used. [color] is the ring's colour (a different one on the dark bars). [always] draws it whether or not the
 * keyboard has been used: a photo tile's hover ring is the same ring in the border colour.
 */
@Composable
internal fun Modifier.focusRing(focused: Boolean, radius: Dp, color: Color = Theme.colors.focusRing, always: Boolean = false): Modifier =
    focusRing(focused, RoundedCornerShape(radius), color, always)

/** As the one-radius form, for a [shape] whose corners differ. */
@Composable
internal fun Modifier.focusRing(focused: Boolean, shape: RoundedCornerShape, color: Color = Theme.colors.focusRing, always: Boolean = false): Modifier {
    if (!(focused && (always || LocalFocusVisible.current))) return this
    val ring = Theme.shapes.focusRing
    val gap = Theme.shapes.focusGap
    return drawBehind {
        val stroke = ring.toPx()
        val outset = gap.toPx() + stroke / 2
        drawPath(outlineOf(shape, outset), color, style = Stroke(stroke))
    }
}

/**
 * The outline of [shape] around what is being drawn, moved out by [outset] on every side (in, when negative). Moved
 * out, its corners grow by as much, so the gap to the shape is the same all round.
 */
private fun DrawScope.outlineOf(shape: RoundedCornerShape, outset: Float): Path {
    fun corner(size: CornerSize) = CornerRadius(size.toPx(this.size, this) + outset.coerceAtLeast(0f))
    val rect = Rect(-outset, -outset, size.width + outset, size.height + outset)
    return Path().apply {
        addRoundRect(RoundRect(rect, corner(shape.topStart), corner(shape.topEnd), corner(shape.bottomEnd), corner(shape.bottomStart)))
    }
}
