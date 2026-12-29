package photopher.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import photopher.ui.theme.Theme
import photopher.ui.theme.tabular

/** The test tag of the top bar. */
const val TOP_BAR_TAG = "topBar"

/**
 * The top bar over a browsing view: Surface fill, an Edge line below, at least the theme's height. It has two groups:
 * [leading] (Show by) at the left of the first row, and [tools] (search, Select, **+ Add a folder**),
 * always right-aligned. The tools move to a row of their own when they don't fit beside [leading], and wrap inside
 * themselves last item first. Items are 12 apart.
 */
@Composable
fun TopBar(leading: @Composable () -> Unit, tools: @Composable () -> Unit) {
    val colors = Theme.colors
    Column(Modifier.fillMaxWidth().background(colors.surface).testTag(TOP_BAR_TAG)) {
        BarGroups(
            Modifier.heightIn(min = Theme.sizes.topBarMinHeight - Theme.shapes.dividerWidth)
                .padding(vertical = TOP_BAR_PADDING_V, horizontal = Theme.spacing.s4),
            leading, tools,
        )
        Box(Modifier.fillMaxWidth().height(Theme.shapes.dividerWidth).background(colors.edge))
    }
}

/** The test tag of the selection bar. */
const val SELECTION_BAR_TAG = "selectionBar"

/**
 * The bar in place of the [TopBar] while selecting, dark so the mode can't be missed: [title] with [count] in a white chip,
 * which always stay together at the left of the first row, the [tools] at the right, wrapping as the top bar's do, and [help]
 * on a line of its own under them. It has the same look during a lock, when the tools grey out by themselves.
 */
@Composable
fun SelectionBar(title: String, count: String, help: String, tools: @Composable () -> Unit) {
    val spacing = Theme.spacing
    val colors = Theme.colors
    val heading = Theme.type.heading
    Column(
        Modifier.fillMaxWidth().background(colors.ink).testTag(SELECTION_BAR_TAG).padding(vertical = spacing.s3, horizontal = spacing.s4),
        verticalArrangement = Arrangement.spacedBy(spacing.s3),
    ) {
        BarGroups(
            Modifier,
            leading = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.s3)) {
                    ThemedText(AnnotatedString(title), heading, colors.onInk)
                    Box(Modifier.edged(Theme.shapes.control, colors.countChipFill, Color.Transparent, 0.dp).padding(vertical = spacing.s1, horizontal = spacing.s3)) {
                        ThemedText(AnnotatedString(count), tabular(heading), colors.countChipText)
                    }
                }
            },
            tools,
        )
        ThemedText(AnnotatedString(help), Theme.type.small, colors.inkMuted)
    }
}

/** A bar's two groups: [leading] at the left of the first row, and [tools] at the right of it, or as a whole on rows of their own. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BarGroups(modifier: Modifier, leading: @Composable () -> Unit, tools: @Composable () -> Unit) {
    val gap = Theme.spacing.s3
    Box(Modifier.fillMaxWidth().then(modifier), contentAlignment = Alignment.Center) {
        StartEndRow(gap, rowGap = gap, leading) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(gap, Alignment.End), verticalArrangement = Arrangement.spacedBy(gap)) { tools() }
        }
    }
}

/** The top bar's padding above and below its items. */
private val TOP_BAR_PADDING_V = 10.dp
