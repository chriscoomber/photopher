package photopher.ui.kit

import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import photopher.ui.theme.Theme

/** A plain background in the page colour filling its space. */
@Composable
fun PlainBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Theme.colors.background), content = content)
}

/** The tinted background of Welcome filling its space. */
@Composable
fun GlowBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Theme.colors.glow.toBrush()), content = content)
}

/**
 * The side bar: full height, tinted, with an edge on its right, holding the places [content] puts in a
 * column.
 */
@Composable
fun SideBarFrame(content: @Composable ColumnScope.() -> Unit) {
    val spacing = Theme.spacing
    Box(Modifier.width(Theme.sizes.sideBarWidth).fillMaxHeight().background(Theme.colors.sideBarTint.toBrush())) {
        Column(Modifier.fillMaxSize().padding(vertical = spacing.s4, horizontal = spacing.s3), content = content)
        Box(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(Theme.shapes.dividerWidth)
                .background(Theme.colors.edge),
        )
    }
}

/**
 * The part of the side bar that scrolls by itself when it is too tall for the height [modifier] gives it, with the
 * scroll bar beside its [content], which is laid out in a column with the side bar's gaps, one of them above it.
 */
@Composable
fun SideBarScroll(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val spacing = Theme.spacing
    val scroll = rememberScrollState()
    val scrolls = scroll.canScrollForward || scroll.canScrollBackward
    Box(modifier.padding(top = spacing.s2)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                // Room for the scroll bar only while it shows. Narrower items are never shorter, so this can't flip back and forth.
                .padding(end = if (scrolls) Theme.sizes.scrollBarWidth + spacing.s2 else 0.dp)
                // Room for the focus ring of the last item, which the scrolling area would cut off.
                .padding(bottom = spacing.s2),
            verticalArrangement = Arrangement.spacedBy(spacing.s2),
            content = content,
        )
        if (scrolls) KitScrollbar(rememberScrollbarAdapter(scroll))
    }
}

/** An earlier part of the "where am I" path: a button with [text] that goes to its level. [userData] for a folder's own name. */
class PathRowPart(val text: String, val userData: Boolean, val onClick: () -> Unit)

/** The Up button of the path row: its finished words ("Up to Pictures") and what it does. */
class PathRowUp(val text: String, val onClick: () -> Unit)

/**
 * The path row above the content: the [up] button when there is one, then the earlier [parts] of the path as buttons
 * with [separator] between them, then the [current] part as plain heading text (not a button), and under them the
 * full [place] on the computer in small muted text, on a line of its own. The row wraps when it is too narrow.
 * [currentIsUserData] marks the current part as the user's own name. [end], if any, sits at the right end of the row, or
 * under the path and its place when it doesn't fit beside the path.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PathRow(
    up: PathRowUp?,
    parts: List<PathRowPart>,
    separator: String,
    current: String,
    currentIsUserData: Boolean,
    place: String?,
    end: (@Composable () -> Unit)? = null,
) {
    val spacing = Theme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Theme.sizes.pathRowMinHeight)
            .background(Theme.colors.background)
            .padding(vertical = spacing.s3, horizontal = spacing.s4),
    ) {
        val path = @Composable {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.s2),
                verticalArrangement = Arrangement.spacedBy(spacing.s2),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (up != null) {
                    Box(Modifier.padding(end = spacing.s1)) { KitButton(up.text, ButtonKind.SECONDARY, icon = KitIcon.CHEVRON_LEFT, onClick = up.onClick) }
                }
                for (part in parts) {
                    KitButton(part.text, ButtonKind.PATH_PART, userData = part.userData, onClick = part.onClick)
                    KitText(separator, TextKind.HEADING, TextTone.MUTED)
                }
                KitText(current, TextKind.HEADING, userData = currentIsUserData, modifier = Modifier.padding(horizontal = spacing.s1))
            }
        }
        val fullPlace = @Composable {
            if (place != null) KitText(place, TextKind.SMALL, TextTone.MUTED, userData = true, modifier = Modifier.padding(top = spacing.s1))
        }
        StartEndRow(gap = spacing.s3, rowGap = spacing.s2, start = path, underStart = fullPlace, end = end ?: {})
    }
}

/**
 * A vertical scroll area with the style guide's scroll bar, which shows only while there is something to scroll
 * to. [content] is laid out in a column.
 */
@Composable
fun KitVerticalScroll(modifier: Modifier = Modifier.fillMaxSize(), content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Box(modifier) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll), content = content)
        if (scroll.canScrollForward || scroll.canScrollBackward) KitScrollbar(rememberScrollbarAdapter(scroll))
    }
}

/**
 * A lazy grid that scrolls vertically, with the style guide's scroll bar while there is something to scroll to.
 * [state] holds and restores its position; [content] gives its cells, each [cellSize] square (as many columns as fit,
 * [gap] apart, starting at the left), inside [padding].
 */
@Composable
fun KitScrollingGrid(
    state: LazyGridState,
    cellSize: Dp,
    gap: Dp,
    padding: PaddingValues,
    modifier: Modifier = Modifier.fillMaxSize(),
    content: LazyGridScope.() -> Unit,
) {
    Box(modifier) {
        LazyVerticalGrid(
            columns = GridCells.FixedSize(cellSize),
            state = state,
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
        if (state.canScrollForward || state.canScrollBackward) KitScrollbar(rememberScrollbarAdapter(state))
    }
}

/** The scroll bar at the right edge of the box it is in: always shown, on the page colour, thumb darker on hover. */
@Composable
internal fun BoxScope.KitScrollbar(adapter: androidx.compose.foundation.v2.ScrollbarAdapter) {
    val colors = Theme.colors
    Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(Theme.sizes.scrollBarWidth).background(colors.background)) {
        VerticalScrollbar(
            adapter = adapter,
            modifier = Modifier.fillMaxHeight(),
            style = ScrollbarStyle(
                minimalHeight = 16.dp,
                thickness = Theme.sizes.scrollBarWidth,
                shape = RoundedCornerShape(Theme.shapes.control),
                hoverDurationMillis = Theme.motion.hoverMillis,
                unhoverColor = colors.border,
                hoverColor = colors.text,
            ),
        )
    }
}

/**
 * Welcome's column: centred, as wide as the theme says or the window less its margins if narrower, starting
 * below a top margin and scrolling when taller than the window. [content] is laid out in a column.
 */
@Composable
fun WelcomeColumn(content: @Composable ColumnScope.() -> Unit) {
    val spacing = Theme.spacing
    KitVerticalScroll {
        Column(
            Modifier.fillMaxWidth().padding(top = spacing.s7, start = spacing.s4, end = spacing.s4, bottom = spacing.s5),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = Theme.sizes.welcomeColumnWidth).fillMaxWidth(), content = content)
        }
    }
}
