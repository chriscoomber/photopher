package photopher.ui.kit

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import photopher.ui.theme.Theme

/** One image of the review list: its [name] (the user's own), whether it is the one [shown], and its button. */
class ReviewRow(val id: Long, val name: String, val shown: Boolean, val buttonText: String, val onShow: () -> Unit)

/** A folder of the review list: its [heading] and [place] (the user's own) over a card of [rows]. */
class ReviewGroup(val id: Long, val heading: String, val place: String, val rows: List<ReviewRow>)

/** What the picture area's image box holds. */
sealed interface ReviewPicture {
    /** The image, as large as fits. */
    class Image(val bitmap: ImageBitmap) : ReviewPicture

    /** A line in place of the image, muted: still loading, or nothing shown yet. */
    class Note(val text: AnnotatedString) : ReviewPicture

    /** Why there is no image: [heading] in heading type, [body] under it. */
    class Message(val heading: String, val body: String) : ReviewPicture
}

/** The image being shown: what is in the box, its file [name] under it, and the [press] of **Show** that asked for it. */
class ReviewShown(val picture: ReviewPicture, val name: String, val press: Int)

/** The test tag of the picture area's image box. */
const val REVIEW_PICTURE_TAG = "reviewPicture"

/** The test tag of the review page, which scrolls. */
const val REVIEW_PAGE_TAG = "reviewPage"

/** The test tag of the row of image [id]. */
fun reviewRowTag(id: Long): String = "reviewRow-$id"

/** The review page while it has no list to show: the [title] alone, or with [emptyText] in a tinted block under it. */
@Composable
fun ReviewPageWithoutList(title: String, emptyText: String?) {
    val spacing = Theme.spacing
    KitVerticalScroll {
        Column(Modifier.padding(spacing.s5)) {
            KitText(title, TextKind.TITLE)
            if (emptyText != null) {
                Box(Modifier.padding(top = spacing.s4)) { GlowBlock { KitText(emptyText, TextKind.BODY, align = TextAlign.Center) } }
            }
        }
    }
}

/**
 * The review page: the [title], the [explanation], the [count] line, then the [groups] of rows, all scrolling together,
 * and the picture area with the image [shown] (null: none yet, and [startLine] says how to show one).
 *
 * Two layouts, chosen from the page's width only. Wide: the list on the left, and on the right a picture card level
 * with the first group, which stays in view while the list scrolls. Narrow: the list takes the width, and the picture
 * opens under its row, tall enough that both fit in view together; each press of **Show** brings the row to the top.
 *
 * [barHeight] is the message bar's height while one shows: the picture and the end of the list stay clear of it. Only
 * the rows in view are made.
 */
@Composable
fun ReviewPage(
    title: String,
    explanation: String,
    count: String,
    startLine: AnnotatedString,
    groups: List<ReviewGroup>,
    shown: ReviewShown?,
    barHeight: Dp?,
) {
    val sizes = Theme.sizes
    val spacing = Theme.spacing
    val density = LocalDensity.current
    val list = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize().testTag(REVIEW_PAGE_TAG)) {
        val narrow = maxWidth < sizes.leftOutSwitchContentWidth
        val barRoom = gridMessageRoom(barHeight)
        val viewport = maxHeight
        var headerHeight by remember { mutableStateOf<Int?>(null) }

        if (narrow && shown != null) {
            val index = indexOfShown(groups)
            val gap = with(density) { spacing.s4.roundToPx() }
            LaunchedEffect(shown.press) { if (index != null) list.scrollToItem(index, -gap) }
        }
        LazyColumn(
            state = list,
            // The scroll bar's room is always kept, so the list never changes width.
            contentPadding = PaddingValues(start = spacing.s5, end = spacing.s5 + sizes.scrollBarWidth, bottom = spacing.s5 + barRoom),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                Column(Modifier.fillMaxWidth().onSizeChanged { headerHeight = it.height }.padding(top = spacing.s5, bottom = spacing.s4)) {
                    KitText(title, TextKind.TITLE)
                    KitText(explanation, TextKind.BODY, modifier = Modifier.padding(top = spacing.s3).widthIn(max = 780.dp))
                    KitText(count, TextKind.BODY_SEMIBOLD, tabularDigits = true, modifier = Modifier.padding(top = spacing.s3))
                    if (narrow && shown == null) {
                        KitText(startLine, TextKind.BODY, TextTone.MUTED, modifier = Modifier.padding(top = spacing.s2))
                    }
                }
            }
            val column = if (narrow) Modifier.fillMaxWidth() else Modifier.width(sizes.leftOutListWidth)
            groups.forEachIndexed { groupIndex, group ->
                item(key = "group-${group.id}") { GroupHeading(group, first = groupIndex == 0, column) }
                itemsIndexed(group.rows, key = { _, row -> row.id }) { index, row ->
                    ReviewRowItem(
                        row, first = index == 0, last = index == group.rows.lastIndex,
                        shown = shown.takeIf { narrow && row.shown }, visibleHeight = viewport - barRoom, modifier = column,
                    )
                }
            }
        }
        // The card is drawn over the scrolling page's empty right side. It takes no input, so the wheel over it
        // still scrolls the page.
        headerHeight?.takeIf { !narrow }?.let { header ->
            val left = spacing.s5 + sizes.leftOutListWidth + spacing.s5
            val below = if (barHeight == null) spacing.s4 else barRoom + spacing.s3
            val height = (viewport - with(density) { header.toDp() } - below).coerceAtLeast(MIN_PICTURE_HEIGHT)
            PictureCard(
                shown, startLine,
                Modifier
                    .offset { IntOffset(left.roundToPx(), cardTop(list, header, spacing.s4.roundToPx())) }
                    .width(this@BoxWithConstraints.maxWidth - left - spacing.s5 - sizes.scrollBarWidth)
                    .height(height),
            )
        }
        if (list.canScrollForward || list.canScrollBackward) KitScrollbar(rememberScrollbarAdapter(list))
    }
}

/** Never less than this for the image, however short the window. */
private val MIN_PICTURE_HEIGHT = 200.dp

/** The page's item index of the shown row: the header, then each group's heading and rows. */
private fun indexOfShown(groups: List<ReviewGroup>): Int? {
    var index = 1
    for (group in groups) {
        val row = group.rows.indexOfFirst { it.shown }
        if (row >= 0) return index + 1 + row
        index += 1 + group.rows.size
    }
    return null
}

/** The picture card's top: level with the first group until that would go above [gap] from the page's top. */
private fun cardTop(list: LazyListState, header: Int, gap: Int): Int =
    if (list.firstVisibleItemIndex > 0) gap else maxOf(gap, header - list.firstVisibleItemScrollOffset)

@Composable
private fun GroupHeading(group: ReviewGroup, first: Boolean, modifier: Modifier) {
    val spacing = Theme.spacing
    Column(modifier.padding(top = if (first) 0.dp else spacing.s5, bottom = spacing.s2)) {
        KitText(group.heading, TextKind.TILE_NAME, userData = true)
        PlaceText(group.place)
    }
}

/**
 * One row of a group's card, with the picture under it when it is the one [shown] in the narrow layout. The row's
 * parts are the same whether it is shown or not, so its button keeps the keyboard's focus when it is pressed.
 */
@Composable
private fun ReviewRowItem(row: ReviewRow, first: Boolean, last: Boolean, shown: ReviewShown?, visibleHeight: Dp, modifier: Modifier) {
    val spacing = Theme.spacing
    val colors = Theme.colors
    val lineWidth = Theme.shapes.dividerWidth
    Layout(
        contents = listOf(
            { RowLine(row) },
            { if (shown != null) Box(Modifier.fillMaxWidth().height(lineWidth).background(colors.edge)) },
            { if (shown != null) KitText(shown.name, TextKind.BODY_SEMIBOLD, userData = true) },
            { if (shown != null) PictureBox(shown.picture) },
        ),
        modifier = modifier
            .testTag(reviewRowTag(row.id))
            .cardPart(first, last),
    ) { (rowPart, linePart, namePart, picturePart), constraints ->
        val line = rowPart.single().measure(Constraints.fixedWidth(constraints.maxWidth))
        val padding = spacing.s3.roundToPx()
        val inner = Constraints.fixedWidth((constraints.maxWidth - 2 * padding).coerceAtLeast(0))
        val name = namePart.singleOrNull()?.measure(inner)
        if (name == null) {
            layout(constraints.maxWidth, line.height) { line.place(0, 0) }
        } else {
            val nameGap = spacing.s2.roundToPx()
            val around = 2 * spacing.s4.roundToPx()
            // The row, 16 above it, its picture and 16 below fit in view together.
            val pictureHeight = (visibleHeight.roundToPx() - around - line.height - 2 * padding - nameGap - name.height)
                .coerceAtLeast(MIN_PICTURE_HEIGHT.roundToPx())
            val picture = picturePart.single().measure(inner.copy(minHeight = pictureHeight, maxHeight = pictureHeight))
            // Drawn over the picture's padding, so it takes no height of its own.
            val divider = linePart.single().measure(Constraints(maxWidth = constraints.maxWidth))
            layout(constraints.maxWidth, line.height + 2 * padding + pictureHeight + nameGap + name.height) {
                line.place(0, 0)
                divider.place(0, line.height)
                picture.place(padding, line.height + padding)
                name.place(padding, line.height + padding + pictureHeight + nameGap)
            }
        }
    }
}

/** The row itself: the file name and its button, the button under the name when they don't fit on one line. */
@Composable
private fun RowLine(row: ReviewRow) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val spacing = Theme.spacing
    val shownRow = row.shown
    Layout(
        contents = listOf(
            { KitText(row.name, TextKind.BODY, if (shownRow) TextTone.ON_CHOSEN else TextTone.NORMAL, userData = true) },
            { KitButton(row.buttonText, ButtonKind.SECONDARY, onClick = row.onShow) },
        ),
        modifier = Modifier
            .drawBehind {
                if (shownRow) {
                    drawRect(colors.chosen)
                    drawRect(colors.accent, Offset(shapes.controlEdge.toPx(), 0f), Size(shapes.leftBar.toPx(), size.height))
                }
            }
            .heightIn(min = Theme.sizes.minTarget + 12.dp)
            .padding(vertical = 6.dp, horizontal = spacing.s3 + shapes.controlEdge),
    ) { (namePart, buttonPart), constraints ->
        val gap = spacing.s3.roundToPx()
        val width = constraints.maxWidth
        val button = buttonPart.single().measure(Constraints(maxWidth = width))
        val name = namePart.single()
        val beside = name.maxIntrinsicWidth(Constraints.Infinity) + gap + button.width <= width
        val words = name.measure(Constraints(maxWidth = if (beside) width - gap - button.width else width))
        if (beside) {
            val height = maxOf(words.height, button.height, constraints.minHeight)
            layout(width, height) {
                words.place(0, (height - words.height) / 2)
                button.place(width - button.width, (height - button.height) / 2)
            }
        } else {
            val under = words.height + spacing.s2.roundToPx()
            layout(width, under + button.height) {
                words.place(0, 0)
                button.place(0, under)
            }
        }
    }
}

/**
 * A slice of a card that is made of several items under each other: the card's fill, its edge on both sides and round
 * the [first] and [last] slices' outer corners, and a dividing line over every slice but the first.
 */
@Composable
private fun Modifier.cardPart(first: Boolean, last: Boolean): Modifier {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val top = if (first) shapes.card else 0.dp
    val bottom = if (last) shapes.card else 0.dp
    return clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
        .background(colors.surface)
        .drawWithContent {
            drawContent()
            val edge = shapes.controlEdge.toPx()
            val radius = shapes.card.toPx()
            // The whole card's outline, going on past the slice where the card does, so only its own piece is seen.
            val above = if (first) 0f else 2 * radius
            val below = if (last) 0f else 2 * radius
            clipRect {
                drawRoundRect(
                    colors.edge,
                    topLeft = Offset(edge / 2, edge / 2 - above),
                    size = Size(size.width - edge, size.height - edge + above + below),
                    cornerRadius = CornerRadius(radius - edge / 2),
                    style = Stroke(edge),
                )
            }
            if (!first) drawRect(colors.edge, size = Size(size.width, shapes.dividerWidth.toPx()))
        }
}

/** The wide layout's picture area: the image box, and the file name under it once an image is shown. */
@Composable
private fun PictureCard(shown: ReviewShown?, startLine: AnnotatedString, modifier: Modifier) {
    val spacing = Theme.spacing
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.s2),
        modifier = modifier
            .edged(Theme.shapes.card, Theme.colors.surface, Theme.colors.edge, Theme.shapes.controlEdge)
            .padding(spacing.s4),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) { PictureBox(shown?.picture ?: ReviewPicture.Note(startLine)) }
        if (shown != null) KitText(shown.name, TextKind.BODY_SEMIBOLD, userData = true)
    }
}

/** The image box: the image fitted in it, or a dashed message box, centred. */
@Composable
private fun PictureBox(picture: ReviewPicture) {
    Box(
        Modifier.fillMaxSize().background(Theme.colors.background, RoundedCornerShape(Theme.shapes.small)).testTag(REVIEW_PICTURE_TAG),
        contentAlignment = Alignment.Center,
    ) {
        when (picture) {
            is ReviewPicture.Image -> Image(
                picture.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize(),
            )
            is ReviewPicture.Note -> PhotoMessageBox { KitText(picture.text, TextKind.BODY, TextTone.MUTED, align = TextAlign.Center) }
            is ReviewPicture.Message -> PhotoMessageBox {
                KitText(picture.heading, TextKind.HEADING, align = TextAlign.Center)
                KitText(picture.body, TextKind.BODY, align = TextAlign.Center)
            }
        }
    }
}
