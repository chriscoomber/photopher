package photopher.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import photopher.ui.theme.Theme

/** The test tag of the top bar. */
const val TOP_BAR_TAG = "topBar"

/**
 * The top bar over a browsing view: Surface fill, an Edge line below, at least the theme's height. It has two groups:
 * [leading] (Show by, when it exists) at the left of the first row, and [tools] (search, Select, **+ Add a folder**),
 * always right-aligned. The tools move to a row of their own when they don't fit beside [leading], and wrap inside
 * themselves last item first. Items are 12 apart.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopBar(leading: @Composable () -> Unit = {}, tools: @Composable () -> Unit) {
    val spacing = Theme.spacing
    val colors = Theme.colors
    Column(Modifier.fillMaxWidth().background(colors.surface).testTag(TOP_BAR_TAG)) {
        FlowRow(
            Modifier.fillMaxWidth().heightIn(min = Theme.sizes.topBarMinHeight - Theme.shapes.dividerWidth)
                .padding(vertical = TOP_BAR_PADDING_V, horizontal = spacing.s4),
            horizontalArrangement = Arrangement.spacedBy(spacing.s3),
            verticalArrangement = Arrangement.spacedBy(spacing.s3, Alignment.CenterVertically),
        ) {
            Box(Modifier.align(Alignment.CenterVertically)) { leading() }
            // The tools fill what is left of their row, so they sit at its right; alone on a row they fill it.
            FlowRow(
                Modifier.weight(1f).align(Alignment.CenterVertically),
                horizontalArrangement = Arrangement.spacedBy(spacing.s3, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(spacing.s3),
            ) { tools() }
        }
        Box(Modifier.fillMaxWidth().height(Theme.shapes.dividerWidth).background(colors.edge))
    }
}

/** The top bar's padding above and below its items. */
private val TOP_BAR_PADDING_V = 10.dp
