package photopher.ui.kit

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import photopher.ui.theme.Theme

/** The tick of a ticked row: 2.5 px strokes with round ends, drawn on a 24 grid scaled to the icon size. */
@Composable
internal fun TickIcon(color: Color) {
    Canvas(Modifier.size(Theme.sizes.icon)) {
        val unit = size.width / 24f
        val path = Path().apply {
            moveTo(5f * unit, 12.5f * unit)
            lineTo(10f * unit, 17.5f * unit)
            lineTo(19f * unit, 7f * unit)
        }
        drawPath(path, color, style = Stroke(2.5f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The icons that sit beside or above a button's words. */
enum class KitIcon { CHEVRON_LEFT, CHEVRON_RIGHT, PLUS, LOOK_AGAIN }

/** [icon] at the icon size, in [color] (the colour of the words beside it). */
@Composable
internal fun KitIconView(icon: KitIcon, color: Color) {
    when (icon) {
        KitIcon.CHEVRON_LEFT -> ChevronIcon(color, pointsLeft = true)
        KitIcon.CHEVRON_RIGHT -> ChevronIcon(color, pointsLeft = false)
        KitIcon.PLUS -> PlusIcon(color)
        KitIcon.LOOK_AGAIN -> LookAgainIcon(color)
    }
}

/** A plus (**+ Add a folder**): 2 px strokes with round ends, drawn on a 24 grid scaled to the icon size. */
@Composable
private fun PlusIcon(color: Color) {
    Canvas(Modifier.size(Theme.sizes.icon)) {
        val unit = size.width / 24f
        val stroke = 2f * unit
        drawLine(color, Offset(12f * unit, 5f * unit), Offset(12f * unit, 19f * unit), stroke, StrokeCap.Round)
        drawLine(color, Offset(5f * unit, 12f * unit), Offset(19f * unit, 12f * unit), stroke, StrokeCap.Round)
    }
}

/**
 * Look again: most of a circle going round clockwise to an arrow head at the top right, 2 px strokes with round ends, drawn on a 24 grid
 * scaled to the icon size.
 */
@Composable
private fun LookAgainIcon(color: Color) {
    Canvas(Modifier.size(Theme.sizes.icon)) {
        val unit = size.width / 24f
        val stroke = Stroke(2f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // From three o'clock round by the bottom to where the head's corner meets the circle.
        drawArc(color, 0f, 315f, useCenter = false, topLeft = Offset(4.5f * unit, 4.5f * unit), size = Size(15f * unit, 15f * unit), style = stroke)
        val head = Path().apply {
            moveTo(19.5f * unit, 4f * unit)
            lineTo(19.5f * unit, 8.5f * unit)
            lineTo(15f * unit, 8.5f * unit)
        }
        drawPath(head, color, style = stroke)
    }
}

/**
 * The alert circle, beside a name that can't be used: a ring with an upright stroke and a dot, 2 px strokes with
 * round ends, drawn on a 24 grid scaled to the icon size.
 */
@Composable
internal fun AlertIcon(color: Color) {
    Canvas(Modifier.size(Theme.sizes.icon)) {
        val unit = size.width / 24f
        val stroke = 2f * unit
        drawCircle(color, radius = 9f * unit, center = Offset(12f * unit, 12f * unit), style = Stroke(stroke))
        drawLine(color, Offset(12f * unit, 7.5f * unit), Offset(12f * unit, 13f * unit), stroke, StrokeCap.Round)
        drawCircle(color, radius = 1.25f * unit, center = Offset(12f * unit, 16.5f * unit))
    }
}

/**
 * The warning triangle ("have a look at this"): a triangle with an upright stroke and a dot, 2 px strokes with round
 * ends, drawn on a 24 grid scaled to the icon size.
 */
@Composable
internal fun WarningIcon(color: Color) {
    Canvas(Modifier.size(Theme.sizes.icon)) {
        val unit = size.width / 24f
        val stroke = 2f * unit
        val outline = Path().apply {
            moveTo(12f * unit, 3.5f * unit)
            lineTo(22f * unit, 20.5f * unit)
            lineTo(2f * unit, 20.5f * unit)
            close()
        }
        drawPath(outline, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(12f * unit, 9.5f * unit), Offset(12f * unit, 14f * unit), stroke, StrokeCap.Round)
        drawCircle(color, radius = 1.25f * unit, center = Offset(12f * unit, 17.25f * unit))
    }
}

/**
 * A chevron (Up, Back, Previous pointing left; Next pointing right): 2.5 px strokes with round ends, drawn on a 24
 * grid scaled to the icon size.
 */
@Composable
private fun ChevronIcon(color: Color, pointsLeft: Boolean) {
    Canvas(Modifier.size(Theme.sizes.icon)) {
        val unit = size.width / 24f
        val (outer, tip) = if (pointsLeft) 15f to 8f else 9f to 16f
        val path = Path().apply {
            moveTo(outer * unit, 5f * unit)
            lineTo(tip * unit, 12f * unit)
            lineTo(outer * unit, 19f * unit)
        }
        drawPath(path, color, style = Stroke(2.5f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * The busy spinner: a ring in the edge colour with a quarter-turn arc in the accent colour going round, one
 * turn per the theme's spinner time. It turns continuously, also with fewer animations: it is the one sign that
 * something is still running.
 */
@Composable
internal fun Spinner() {
    val colors = Theme.colors
    val ring = Theme.sizes.spinnerRing
    val turn = rememberInfiniteTransition(label = "spinner").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(Theme.motion.spinnerTurnMillis, easing = LinearEasing), RepeatMode.Restart),
        label = "spinnerTurn",
    )
    val angle by turn
    Canvas(Modifier.size(Theme.sizes.spinner)) {
        val stroke = ring.toPx()
        val inset = stroke / 2
        val box = Size(size.width - stroke, size.height - stroke)
        drawArc(colors.edge, 0f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = box, style = Stroke(stroke))
        drawArc(colors.accent, angle - 90f, 90f, useCenter = false, topLeft = Offset(inset, inset), size = box, style = Stroke(stroke))
    }
}
