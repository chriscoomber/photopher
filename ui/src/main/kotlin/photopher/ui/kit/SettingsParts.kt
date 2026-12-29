package photopher.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import photopher.ui.theme.Theme

/** The test tag of the Settings page. */
const val SETTINGS_PAGE_TAG = "settingsPage"

/** The Settings page: its [title] and its [sections], one under another, scrolling when they don't fit over [bottomRoom], the message bar's. */
@Composable
fun SettingsPage(title: String, bottomRoom: Dp, sections: @Composable ColumnScope.() -> Unit) {
    val spacing = Theme.spacing
    KitVerticalScroll {
        Column(
            Modifier.testTag(SETTINGS_PAGE_TAG).padding(spacing.s5).padding(bottom = bottomRoom).widthIn(max = PAGE_MAX_WIDTH),
            verticalArrangement = Arrangement.spacedBy(spacing.s5),
        ) {
            KitText(title, TextKind.TITLE)
            sections()
        }
    }
}

/** One section of the Settings page: its [name] with its [content] close under it. */
@Composable
fun SettingsSection(name: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.s1)) {
        KitText(name, TextKind.HEADING)
        content()
    }
}

private val PAGE_MAX_WIDTH = 860.dp
