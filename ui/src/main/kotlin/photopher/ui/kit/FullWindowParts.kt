package photopher.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import photopher.ui.theme.Theme
import kotlin.math.roundToInt

/** The test tag of the whole of full window mode. */
const val FULL_WINDOW_TAG = "fullWindow"

/** The test tag of **Leave full window**. */
const val LEAVE_FULL_WINDOW_TAG = "leaveFullWindow"

/** The test tag of the notice at the first or last photo. */
const val END_NOTICE_TAG = "endNotice"

/** The test tag of **Previous** or **Next** at the window's edge. */
fun edgeControlTag(side: EdgeSide): String = "edgeControl-$side"

/**
 * Full window mode: the [photo] on the dark stage, edge to edge, and over it, from the bottom up, **Previous** and
 * **Next** at the window's edges ([edges] are those that are in), what is laid [over] the photo, and **Leave full window**
 * ([leave], calling [onLeave]), which nothing ever covers.
 *
 * [onPointerAt] is told the edge the pointer is at, or null, for every move and when it leaves the window; [onClick] that
 * a mouse button was let go, wherever that was, just before what is under the pointer acts on it.
 *
 * None of its controls takes the keyboard's focus: here the arrow keys step and Escape leaves.
 */
@Composable
fun FullWindowFrame(
    leave: String,
    onLeave: () -> Unit,
    previous: StepButton,
    next: StepButton,
    edges: Set<EdgeSide>,
    onPointerAt: (EdgeSide?) -> Unit,
    onClick: () -> Unit,
    photo: @Composable () -> Unit,
    over: @Composable BoxScope.() -> Unit,
) {
    val sizes = Theme.sizes
    val pointerAt by rememberUpdatedState(onPointerAt)
    val clicked by rememberUpdatedState(onClick)
    Box(
        Modifier
            .fillMaxSize()
            .background(Theme.colors.stage)
            // A control slid out past the edge must not be drawn outside.
            .clipToBounds()
            .testTag(FULL_WINDOW_TAG)
            .pointerInput(sizes) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        // A lock has used it up.
                        if (event.changes.any { it.isConsumed }) continue
                        when (event.type) {
                            PointerEventType.Release -> clicked()
                            PointerEventType.Exit -> pointerAt(null)
                            else -> pointerAt(sideOf(event, size.width, sizes.fullWindowStripWidth.toPx(), sizes.fullWindowStripTop.toPx()))
                        }
                    }
                }
            },
    ) {
        photo()
        EdgeControl(EdgeSide.LEFT, isIn = EdgeSide.LEFT in edges, previous)
        EdgeControl(EdgeSide.RIGHT, isIn = EdgeSide.RIGHT in edges, next)
        over()
        KitButton(
            leave, ButtonKind.OVER_PHOTO,
            modifier = Modifier.align(Alignment.TopEnd).padding(Theme.spacing.s4).noFocus().testTag(LEAVE_FULL_WINDOW_TAG),
            onClick = onLeave,
        )
    }
}

private fun sideOf(event: PointerEvent, windowWidth: Int, stripWidth: Float, stripTop: Float): EdgeSide? {
    val at = event.changes.first().position
    return EdgeStrips.sideAt(at.x, at.y, windowWidth.toFloat(), stripWidth, stripTop)
}

private fun Modifier.noFocus() = focusProperties { canFocus = false }

/** **Previous** or **Next**, which slides between its place at the window's edge and just outside it, and is not there at all when it is out. */
@Composable
private fun BoxScope.EdgeControl(side: EdgeSide, isIn: Boolean, button: StepButton) {
    val motion = Theme.motion
    val sizes = Theme.sizes
    val margin = Theme.spacing.s4
    // 0 in its place, 1 outside. One that turns round goes on from where it is.
    val out by animateFloatAsState(
        if (isIn) 0f else 1f,
        if (isIn) tween(motion.slideInMillis, easing = motion.slideInEasing) else tween(motion.slideOutMillis, easing = motion.slideOutEasing),
        label = "edgeControl",
    )
    if (!isIn && out == 1f) return
    val left = side == EdgeSide.LEFT
    KitButton(
        button.text, ButtonKind.OVER_PHOTO, enabled = button.enabled,
        icon = if (left) KitIcon.CHEVRON_LEFT else KitIcon.CHEVRON_RIGHT, iconPlacement = IconPlacement.ABOVE,
        modifier = Modifier
            .align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
            .offset {
                // The margin twice: as far outside as it is inside, so its shadow is out of sight too.
                val distance = (sizes.fullWindowStepWidth + margin * 2).toPx() * out
                IntOffset((if (left) -distance else distance).roundToInt(), 0)
            }
            .padding(horizontal = margin)
            .size(sizes.fullWindowStepWidth, sizes.fullWindowStepHeight)
            .noFocus()
            .testTag(edgeControlTag(side)),
        onClick = button.onClick,
    )
}

/**
 * Puts an explanation in the middle of the window over the photo, with no scrim: the photo stays as it is and
 * the controls round it can be clicked. It is as wide as a dialog, but never so wide as to reach the edge strips, and never
 * so tall as to come beside **Leave full window**: then its text scrolls. The keyboard stays in it as in any dialog, and
 * [focus] follows it.
 */
@Composable
fun ExplanationHost(focus: DialogFocus, explanation: @Composable () -> Unit) {
    val sizes = Theme.sizes
    val margin = Theme.spacing.s4
    DisposableEffect(focus) { onDispose { focus.isInDialog = false } }
    Layout(
        content = { CompositionLocalProvider(LocalDialogFocus provides null, LocalOpenDialogFocus provides focus, content = explanation) },
        modifier = Modifier.fillMaxSize().keepsKeyboard(focus),
    ) { measurables, constraints ->
        val clearTop = sizes.fullWindowStripTop.roundToPx()
        val width = minOf(sizes.dialogWidth.roundToPx(), constraints.maxWidth - 2 * sizes.fullWindowStripWidth.roundToPx()).coerceAtLeast(0)
        val height = (constraints.maxHeight - clearTop - margin.roundToPx()).coerceAtLeast(0)
        val box = measurables.single().measure(Constraints(minWidth = width, maxWidth = width, maxHeight = height))
        layout(constraints.maxWidth, constraints.maxHeight) {
            box.place((constraints.maxWidth - width) / 2, ((constraints.maxHeight - box.height) / 2).coerceAtLeast(clearTop))
        }
    }
}

/** A list with a dot before each of [items], which are indented under it. */
@Composable
fun BulletList(items: List<AnnotatedString>, modifier: Modifier = Modifier) {
    val spacing = Theme.spacing
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing.s2)) {
        for (item in items) {
            Row {
                // Only drawn: there is nothing in it to read or translate.
                KitText("•", TextKind.BODY, modifier = Modifier.width(spacing.s5).padding(start = spacing.s2).clearAndSetSemantics {})
                KitText(item, TextKind.BODY)
            }
        }
    }
}

/** The notice at an end of the photos: a small card near the bottom middle of the window with [text] and its [ok] button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoxScope.EndNoticeCard(text: String, ok: String, onOk: () -> Unit) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val spacing = Theme.spacing
    // High contrast has a thicker edge with a black outline, as the message bar.
    val outlined = colors.overPhotoOutline != Color.Transparent
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.s4),
        verticalArrangement = Arrangement.spacedBy(spacing.s3),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = spacing.s5)
            .widthIn(max = Theme.sizes.photoMessageBoxMaxWidth)
            .elevated(Theme.elevation.level2, shapes.card)
            .outlined(shapes.card, colors.overPhotoOutline, NOTICE_HIGH_CONTRAST_EDGE)
            .edged(shapes.card, colors.surface, colors.text, if (outlined) NOTICE_HIGH_CONTRAST_EDGE else shapes.controlEdge)
            .testTag(END_NOTICE_TAG)
            .padding(vertical = spacing.s3, horizontal = spacing.s4),
    ) {
        KitText(text, TextKind.BODY)
        KitButton(ok, ButtonKind.PRIMARY, modifier = Modifier.noFocus(), onClick = onOk)
    }
}

/** The width of the notice's edge, and of the outline round it, in high contrast. */
private val NOTICE_HIGH_CONTRAST_EDGE = DIALOG_EDGE
