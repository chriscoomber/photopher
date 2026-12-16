package photopher.ui.kit

import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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

/** The path row above the content: the current part of the path ([text]) as plain text, not a button. */
@Composable
fun PathRow(text: String) {
    val spacing = Theme.spacing
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Theme.sizes.pathRowMinHeight)
            .background(Theme.colors.background)
            .padding(vertical = spacing.s3, horizontal = spacing.s4),
    ) {
        KitText(text, TextKind.HEADING)
    }
}

/**
 * A vertical scroll area with the style guide's scroll bar, which shows only while there is something to scroll
 * to. [content] is laid out in a column.
 */
@Composable
fun KitVerticalScroll(modifier: Modifier = Modifier.fillMaxSize(), content: @Composable ColumnScope.() -> Unit) {
    val colors = Theme.colors
    val scroll = rememberScrollState()
    Box(modifier) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll), content = content)
        if (scroll.canScrollForward || scroll.canScrollBackward) {
            Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(Theme.sizes.scrollBarWidth).background(colors.background)) {
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(scroll),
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
