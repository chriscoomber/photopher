package photopher.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import photopher.ui.theme.Theme

/** A button on a message bar row: its words, whether it is the row's main button (**OK**), whether it works now, and what it does. */
class MessageButton(val text: String, val main: Boolean, val enabled: Boolean = true, val onClick: () -> Unit)

/**
 * One row of the message bar: its finished words (names already in Semibold) and its buttons, left to right, the
 * main one (**OK**) last.
 */
class MessageRow(val text: AnnotatedString, val buttons: List<MessageButton>) {
    /** A row with plain words and one **OK** button. */
    constructor(text: String, okText: String, onOk: () -> Unit) : this(AnnotatedString(text), listOf(MessageButton(okText, main = true, onClick = onOk)))
}

/** The test tag of the message bar. */
const val MESSAGE_BAR_TAG = "messageBar"

/**
 * Shows [rows] in the [MessageBar] at the bottom of the content area, 16 from its left, right and bottom edges (so it
 * never covers the side bar), and reports the bar's height through [onBarHeight] (null while no message shows), so
 * the content can keep room for it. [onPressed] is called after any of its buttons: that button, which has the focus,
 * usually goes with its row, so the caller moves the focus to where keys still arrive. Put it in a box over the content area.
 */
@Composable
fun BoxScope.MessageBarHost(rows: List<MessageRow>, onPressed: () -> Unit, onBarHeight: (Dp?) -> Unit) {
    val density = LocalDensity.current
    if (rows.isEmpty()) {
        LaunchedEffect(Unit) { onBarHeight(null) }
        return
    }
    MessageBar(
        rows.map { row -> MessageRow(row.text, row.buttons.map { MessageButton(it.text, it.main, it.enabled) { it.onClick(); onPressed() } }) },
        Modifier
            .align(Alignment.BottomCenter)
            .padding(Theme.spacing.s4)
            .onSizeChanged { onBarHeight(with(density) { it.height.toDp() }) }
            .testTag(MESSAGE_BAR_TAG),
    )
}

/** The room the photo view keeps under its buttons for a bar [barHeight] tall: one bar row, or more while a taller bar shows. */
@Composable
fun photoViewMessageRoom(barHeight: Dp?): Dp = maxOf(Theme.sizes.messageRoom, barHeight ?: 0.dp)

/** The extra room at the bottom of a scrolling grid while a bar [barHeight] tall shows, so its last row can be seen. */
@Composable
fun gridMessageRoom(barHeight: Dp?): Dp = barHeight?.let { it + Theme.spacing.s4 } ?: 0.dp

/**
 * The message bar: the Ink bar with one row per message, in the order given (text in white Body, the buttons on the
 * right: **OK** On Ink main, the others On Ink), each row at least one bar row tall, rows divided by a line in Ink
 * line. In high contrast it is white with black words and dividers, a 3 px white edge and a 3 px black outline round
 * it. Where it sits, and the room kept for it, is the caller's.
 */
@Composable
fun MessageBar(rows: List<MessageRow>, modifier: Modifier = Modifier) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val spacing = Theme.spacing
    val radius = shapes.card
    // High contrast: a 3 px outline drawn inside the bar's own size, so the bar is as tall as in the other
    // appearances and nothing moves when it shows. On the white bar the white edge inside it is just more white.
    val outlined = colors.messageBarOutline != Color.Transparent
    Column(
        modifier
            .fillMaxWidth()
            .elevated(Theme.elevation.level2, radius)
            .edged(radius, colors.ink, if (outlined) colors.messageBarOutline else colors.messageBarEdge, if (outlined) 3.dp else 0.dp),
    ) {
        rows.forEachIndexed { index, row ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(Theme.shapes.dividerWidth).background(colors.inkLine))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.s3),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Theme.sizes.messageRoom)
                    .padding(vertical = spacing.s3, horizontal = spacing.s4),
            ) {
                Box(Modifier.weight(1f)) { ThemedText(row.text, Theme.type.body, colors.onInk) }
                for (button in row.buttons) {
                    KitButton(button.text, if (button.main) ButtonKind.ON_INK_MAIN else ButtonKind.ON_INK, enabled = button.enabled, onClick = button.onClick)
                }
            }
        }
    }
}
