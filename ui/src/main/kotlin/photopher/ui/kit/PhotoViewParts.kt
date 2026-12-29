package photopher.ui.kit

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import photopher.ui.theme.Theme

/** One part of the photo view's path: its words, and whether they are the user's own (a folder name). */
class PhotoPathPart(val text: String, val userData: Boolean)

/**
 * The photo view's path row: **‹ Back to …** ([back]), then the path as plain heading text (not buttons) with muted
 * [separator]s, then [position] ("photo 2 of 212") in muted body text, 12 apart; the row wraps. The position's room
 * is kept for [longestPosition] (the count's own "photo N of N"), so the row never wraps differently from one photo
 * to the next. [edgeBelow] draws the narrow layout's line along the bottom, which shows where scrolling starts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoPathRow(
    back: PathRowUp,
    parts: List<PhotoPathPart>,
    separator: String,
    position: String,
    longestPosition: String,
    edgeBelow: Boolean,
) {
    val spacing = Theme.spacing
    val lineColor = Theme.colors.edge
    val lineWidth = Theme.shapes.dividerWidth
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.s2),
        verticalArrangement = Arrangement.spacedBy(spacing.s2),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Theme.sizes.pathRowMinHeight)
            .background(Theme.colors.background)
            .then(
                if (edgeBelow) {
                    Modifier.drawBehind {
                        val y = size.height - lineWidth.toPx() / 2
                        drawLine(lineColor, Offset(0f, y), Offset(size.width, y), lineWidth.toPx())
                    }
                } else {
                    Modifier
                },
            )
            .padding(vertical = spacing.s3, horizontal = spacing.s4),
    ) {
        Box(Modifier.padding(end = spacing.s1)) { KitButton(back.text, ButtonKind.SECONDARY, icon = KitIcon.CHEVRON_LEFT, onClick = back.onClick) }
        parts.forEachIndexed { index, part ->
            if (index > 0) KitText(separator, TextKind.HEADING, TextTone.MUTED)
            KitText(part.text, TextKind.HEADING, userData = part.userData)
        }
        Box(Modifier.padding(start = spacing.s1)) {
            // Invisible, so the row is laid out for the longest count; the real position sits on top of it.
            KitText(longestPosition, TextKind.BODY, TextTone.MUTED, tabularDigits = true, modifier = Modifier.alpha(0f))
            KitText(position, TextKind.BODY, TextTone.MUTED, tabularDigits = true)
        }
    }
}

/** What the photo area shows: the picture, a message box (heading and body) or the "Loading…" box. */
sealed interface PhotoAreaContent {
    /** The picture, fitted inside the area. */
    class Picture(val bitmap: ImageBitmap) : PhotoAreaContent

    /** A message in place of the picture: [heading] in heading type, [body] under it. */
    class Message(val heading: String, val body: String) : PhotoAreaContent

    /** The picture is still loading: [text] alone, muted. */
    class Loading(val text: String) : PhotoAreaContent
}

/**
 * The photo area's contents, centred across the area and at its bottom edge, so the button row is always just under
 * the photo whatever its shape, or where [alignment] says: a photo that fills the window sits in the middle. The
 * picture keeps its shape, with no edge, rounding or shadow, and is drawn with high-quality filtering (it was decoded
 * for the screen, so resizing the window only scales it). A message box is up to 560 wide, dashed, with 32 padding; in an
 * area less than 160 tall it has 16 above and below its words, so they are never cut off.
 */
@Composable
fun PhotoArea(content: PhotoAreaContent, alignment: Alignment = Alignment.BottomCenter) {
    BoxWithConstraints(Modifier.fillMaxSize().testTag(PHOTO_AREA_TAG), contentAlignment = alignment) {
        val paddingV = if (maxHeight < Theme.sizes.photoMessageBoxRoomyArea) Theme.spacing.s4 else Theme.spacing.s6
        when (content) {
            is PhotoAreaContent.Picture -> Image(
                content.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = alignment,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize(),
            )
            is PhotoAreaContent.Message -> PhotoMessageBox(paddingV) {
                KitText(content.heading, TextKind.HEADING, align = TextAlign.Center)
                KitText(content.body, TextKind.BODY, align = TextAlign.Center)
            }
            is PhotoAreaContent.Loading -> PhotoMessageBox(paddingV) {
                KitText(content.text, TextKind.BODY, TextTone.MUTED, align = TextAlign.Center)
            }
        }
    }
}

/** The dashed box that stands where a picture would be: "there is no picture here". Its words have [paddingV] above and below. */
@Composable
internal fun PhotoMessageBox(paddingV: Dp = Theme.spacing.s6, content: @Composable () -> Unit) {
    val spacing = Theme.spacing
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.s2),
        modifier = Modifier
            .testTag(PHOTO_MESSAGE_BOX_TAG)
            .widthIn(max = Theme.sizes.photoMessageBoxMaxWidth)
            .edged(Theme.shapes.card, Theme.colors.surface, Theme.colors.messageBoxEdge, Theme.shapes.controlEdge, dashed = true)
            .padding(horizontal = spacing.s6, vertical = paddingV),
    ) { content() }
}

/**
 * One field of the details panel: its name and its value ([userData]: the value is the user's own, a name), with
 * an optional [place] on the computer in small muted text under the value.
 */
class DetailsField(val name: String, val value: String, val userData: Boolean, val place: String? = null)

/**
 * The details panel: a card (Surface, 2 px Edge, radius 8, 16 padding) with each field's name in small semibold
 * muted type over its value in body type. The fields go in two columns, filling each row left to right, when each
 * column can be at least the theme's column width, otherwise in one; 16 between columns, 12 between fields. A
 * field's place on the computer may break after any "\".
 */
@Composable
fun DetailsPanel(fields: List<DetailsField>, modifier: Modifier = Modifier) {
    val spacing = Theme.spacing
    BoxWithConstraints(
        modifier
            .edged(Theme.shapes.card, Theme.colors.surface, Theme.colors.edge, Theme.shapes.controlEdge)
            .padding(spacing.s4),
    ) {
        val columns = PhotoViewLayoutRule.detailsColumns(maxWidth, Theme.sizes.detailsColumnMinWidth, spacing.s4)
        Column(verticalArrangement = Arrangement.spacedBy(spacing.s3)) {
            for (row in fields.chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.s4)) {
                    for (field in row) Box(Modifier.weight(1f)) { DetailsFieldView(field) }
                    // A last row with one field keeps it in the left column.
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun DetailsFieldView(field: DetailsField) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.s1)) {
        KitText(field.name, TextKind.SMALL_SEMIBOLD, TextTone.MUTED)
        KitText(field.value, TextKind.BODY, userData = field.userData)
        // A zero-width space after each "\" lets a long place break between its folders rather than anywhere.
        field.place?.let { KitText(it.replace("\\", "\\\u200B"), TextKind.SMALL, TextTone.MUTED, userData = true) }
    }
}

/** A step button's words, whether it can be used now, and what it does. */
class StepButton(val text: String, val enabled: Boolean, val onClick: () -> Unit)

/**
 * The photo view's row of [buttons], 12 apart, and then the [last] one, 24 from them: it changes the view and does nothing to
 * the photo. They wrap when they don't fit beside each other, each new line starting at the row's left edge.
 */
@Composable
fun PhotoButtons(last: @Composable () -> Unit, buttons: @Composable () -> Unit) {
    val spacing = Theme.spacing
    // Not a FlowRow: the wider gap would then also be before a last button that starts a line.
    Layout(contents = listOf(buttons, last)) { (buttonParts, lastPart), constraints ->
        val gap = spacing.s3.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        var x = 0
        var top = 0
        var lineHeight = 0
        var width = 0
        val placed = (buttonParts + lastPart).mapIndexed { index, part ->
            val button = part.measure(loose)
            if (x > 0) {
                x += if (index == buttonParts.size) spacing.s5.roundToPx() else gap
                if (x + button.width > constraints.maxWidth) {
                    x = 0
                    top += lineHeight + gap
                    lineHeight = 0
                }
            }
            val at = IntOffset(x, top)
            x += button.width
            lineHeight = maxOf(lineHeight, button.height)
            width = maxOf(width, x)
            button to at
        }
        layout(width, top + lineHeight) { for ((button, at) in placed) button.place(at) }
    }
}

/**
 * The photo view below the path row, in its normal or narrow layout ([narrow]; the caller decides it with
 * [PhotoViewLayoutRule.isNarrow]). The same parts in both: the [photoArea], [previous] and [next], the [details]
 * panel, the [buttons] row and the [reason] line (kept, empty, when there is no reason).
 *
 * Normal: Previous (big step, as tall as the photo area) | photo area | Next | details panel, 12 apart, with the
 * button row and reason line under the photo area. Narrow: the photo area full width, the button row and reason
 * line under it, then a row of ordinary-height Previous | details | Next; everything scrolls together and the scroll
 * bar's room is always kept, so the photo's width never changes.
 *
 * In both, the photo area's height gives way so the buttons and the reason line stay in view with [messageRoom]
 * below them for the message bar (see [PhotoViewLayoutRule.photoAreaHeight]); if the window is too short even for
 * the smallest photo area, the area scrolls. In the narrow layout, while [barShowing], the scrolling area ends 12
 * above the bar so nothing sits behind it.
 */
@Composable
fun PhotoViewFrame(
    narrow: Boolean,
    messageRoom: Dp,
    barShowing: Boolean,
    previous: StepButton,
    next: StepButton,
    reason: String?,
    photoArea: @Composable () -> Unit,
    details: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
) {
    val sizes = Theme.sizes
    val spacing = Theme.spacing
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewport = maxHeight
        val scroll = rememberScrollState()
        // Narrow, with a bar showing: the area ends 12 above the bar (the room below the buttons is the bar's).
        val shownHeight = if (narrow && barShowing) viewport - messageRoom - PhotoViewLayoutRule.bottomPadding else viewport
        Box(Modifier.fillMaxWidth().height(shownHeight)) {
            val stepKind = if (narrow) IconPlacement.BEFORE else IconPlacement.ABOVE
            val reasonLine = @Composable {
                Box(Modifier.testTag(PHOTO_REASON_TAG).heightIn(min = sizes.reasonLineHeight)) { if (reason != null) KitText(reason, TextKind.BODY, TextTone.MUTED) }
            }
            val previousButton = @Composable {
                KitButton(
                    previous.text, ButtonKind.SECONDARY, enabled = previous.enabled, icon = KitIcon.CHEVRON_LEFT,
                    iconPlacement = stepKind, modifier = Modifier.fillMaxSize(), onClick = previous.onClick,
                )
            }
            val nextButton = @Composable {
                KitButton(
                    next.text, ButtonKind.SECONDARY, enabled = next.enabled, icon = KitIcon.CHEVRON_RIGHT,
                    iconPlacement = if (narrow) IconPlacement.AFTER else IconPlacement.ABOVE,
                    modifier = Modifier.fillMaxSize(), onClick = next.onClick,
                )
            }
            Layout(
                contents = listOf(photoArea, previousButton, nextButton, details, buttons, reasonLine),
                modifier = Modifier.fillMaxWidth().verticalScroll(scroll),
            ) { measurables, constraints ->
                val spec = FrameSpec(
                    narrow = narrow,
                    width = constraints.maxWidth,
                    viewport = viewport.roundToPx(),
                    gap = spacing.s3.roundToPx(),
                    reasonGap = PhotoViewLayoutRule.reasonGap.roundToPx(),
                    side = spacing.s4.roundToPx(),
                    bottom = PhotoViewLayoutRule.bottomPadding.roundToPx(),
                    messageRoom = messageRoom.roundToPx(),
                    minPhoto = sizes.photoAreaMinHeight.roundToPx(),
                    bigStep = sizes.bigStepWidth.roundToPx(),
                    details = sizes.detailsPanelWidth.roundToPx(),
                    narrowStepWidth = sizes.narrowStepWidth.roundToPx(),
                    narrowStepHeight = sizes.narrowStepHeight.roundToPx(),
                    scrollBar = sizes.scrollBarWidth.roundToPx(),
                )
                frameLayout(spec, measurables.map { it.single() })
            }
            if (narrow && (scroll.canScrollForward || scroll.canScrollBackward)) KitScrollbar(rememberScrollbarAdapter(scroll))
        }
    }
}

/** The pixel sizes the frame lays out with. */
private class FrameSpec(
    val narrow: Boolean,
    val width: Int,
    val viewport: Int,
    val gap: Int,
    val reasonGap: Int,
    val side: Int,
    val bottom: Int,
    val messageRoom: Int,
    val minPhoto: Int,
    val bigStep: Int,
    val details: Int,
    val narrowStepWidth: Int,
    val narrowStepHeight: Int,
    val scrollBar: Int,
)

private fun androidx.compose.ui.layout.MeasureScope.frameLayout(
    spec: FrameSpec,
    parts: List<Measurable>,
): androidx.compose.ui.layout.MeasureResult {
    val (photoPart, previousPart, nextPart, detailsPart, buttonsPart, reasonPart) = FrameParts(parts)
    val gap = spec.gap
    fun exactly(width: Int, height: Int) = Constraints.fixed(width.coerceAtLeast(0), height.coerceAtLeast(0))
    fun upTo(width: Int) = Constraints(maxWidth = width.coerceAtLeast(0))

    // The buttons and the reason line go under the photo area, from its left edge; in the normal layout as far as
    // Next's right edge, as the details panel has the column to the right of that.
    val photoWidth = if (spec.narrow) {
        spec.width - 2 * spec.side - spec.scrollBar
    } else {
        spec.width - 2 * spec.side - 2 * (spec.bigStep + gap) - (spec.details + gap)
    }
    val buttonsLeft = if (spec.narrow) spec.side else spec.side + spec.bigStep + gap
    val buttonsWidth = if (spec.narrow) photoWidth else photoWidth + gap + spec.bigStep
    val buttons = buttonsPart.measure(upTo(buttonsWidth))
    val reason = reasonPart.measure(upTo(buttonsWidth))
    val photoHeight = PhotoViewLayoutRule.photoAreaHeight(
        viewport = spec.viewport.toDp(), buttonRow = buttons.height.toDp(), reasonLine = reason.height.toDp(),
        messageRoom = spec.messageRoom.toDp(), minimum = spec.minPhoto.toDp(),
    ).roundToPx()

    val placed = mutableListOf<Triple<Placeable, Int, Int>>()
    val height: Int
    if (!spec.narrow) {
        val photo = photoPart.measure(exactly(photoWidth, photoHeight))
        val previous = previousPart.measure(exactly(spec.bigStep, photoHeight))
        val next = nextPart.measure(exactly(spec.bigStep, photoHeight))
        val details = detailsPart.measure(upTo(spec.details).copy(minWidth = spec.details))
        val top = gap
        val photoLeft = spec.side + spec.bigStep + gap
        val nextLeft = photoLeft + photoWidth + gap
        placed += Triple(previous, spec.side, top)
        placed += Triple(photo, photoLeft, top)
        placed += Triple(next, nextLeft, top)
        placed += Triple(details, nextLeft + spec.bigStep + gap, top)
        val buttonsTop = top + photoHeight + gap
        placed += Triple(buttons, buttonsLeft, buttonsTop)
        val reasonTop = buttonsTop + buttons.height + spec.reasonGap
        placed += Triple(reason, buttonsLeft, reasonTop)
        // A details panel taller than the photo area runs on down its own column; if it is taller than the view,
        // the area scrolls to show the rest.
        height = maxOf(reasonTop + reason.height + gap + spec.messageRoom + spec.bottom, top + details.height + spec.bottom)
    } else {
        val photo = photoPart.measure(exactly(photoWidth, photoHeight))
        val top = gap
        placed += Triple(photo, spec.side, top)
        val buttonsTop = top + photoHeight + gap
        placed += Triple(buttons, spec.side, buttonsTop)
        val reasonTop = buttonsTop + buttons.height + spec.reasonGap
        placed += Triple(reason, spec.side, reasonTop)
        val stepTop = reasonTop + reason.height + spec.side
        // Taller, both of them, when the words of either wrap.
        val stepHeight = maxOf(spec.narrowStepHeight, previousPart.maxIntrinsicHeight(spec.narrowStepWidth), nextPart.maxIntrinsicHeight(spec.narrowStepWidth))
        val previous = previousPart.measure(exactly(spec.narrowStepWidth, stepHeight))
        val next = nextPart.measure(exactly(spec.narrowStepWidth, stepHeight))
        val detailsWidth = buttonsWidth - 2 * (spec.narrowStepWidth + gap)
        val details = detailsPart.measure(upTo(detailsWidth).copy(minWidth = detailsWidth.coerceAtLeast(0)))
        placed += Triple(previous, spec.side, stepTop)
        placed += Triple(details, spec.side + spec.narrowStepWidth + gap, stepTop)
        placed += Triple(next, spec.side + buttonsWidth - spec.narrowStepWidth, stepTop)
        height = stepTop + maxOf(stepHeight, details.height) + spec.bottom
    }
    return layout(spec.width, height) { for ((part, x, y) in placed) part.place(x, y) }
}

/** The frame's six parts, in the order they are passed to the layout. */
private class FrameParts(private val parts: List<Measurable>) {
    operator fun component1() = parts[0]
    operator fun component2() = parts[1]
    operator fun component3() = parts[2]
    operator fun component4() = parts[3]
    operator fun component5() = parts[4]
    operator fun component6() = parts[5]
}

/** The test tag of the photo area, for the UI tests that check its size and place. */
const val PHOTO_AREA_TAG = "photoArea"

/** The test tag of the box that stands where a picture would be. */
const val PHOTO_MESSAGE_BOX_TAG = "photoMessageBox"

/** The test tag of the line under the photo view's buttons that says why some are greyed out; there also while it is empty. */
const val PHOTO_REASON_TAG = "photoReason"
