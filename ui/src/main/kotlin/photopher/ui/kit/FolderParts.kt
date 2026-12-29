package photopher.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import photopher.ui.theme.Theme

/** The test tag of the Folders page, with or without folders. */
const val FOLDERS_PAGE_TAG = "foldersPage"

/**
 * The Folders page: its [title], the [intro] lines, the button that adds a folder ([add]) and the [rows], scrolling when they don't
 * fit over [bottomRoom], the message bar's.
 */
@Composable
fun FoldersPage(title: String, intro: List<String>, bottomRoom: Dp, add: @Composable () -> Unit, rows: @Composable ColumnScope.() -> Unit) {
    val spacing = Theme.spacing
    KitVerticalScroll {
        Column(Modifier.testTag(FOLDERS_PAGE_TAG).padding(spacing.s5).padding(bottom = bottomRoom).widthIn(max = PAGE_MAX_WIDTH)) {
            KitText(title, TextKind.TITLE)
            for (line in intro) KitText(line, TextKind.BODY, modifier = Modifier.padding(top = spacing.s2))
            Box(Modifier.padding(vertical = spacing.s4)) { add() }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.s3), content = rows)
        }
    }
}

/** The Folders page without folders: its [title], and the empty-state block with [sentence] and the button that adds one ([add]). */
@Composable
fun FoldersEmptyPage(title: String, sentence: String, bottomRoom: Dp, add: @Composable () -> Unit) {
    val spacing = Theme.spacing
    Column(Modifier.testTag(FOLDERS_PAGE_TAG).fillMaxSize().padding(bottom = bottomRoom)) {
        KitText(title, TextKind.TITLE, modifier = Modifier.padding(start = spacing.s5, top = spacing.s5, end = spacing.s5))
        Box(Modifier.weight(1f)) { EmptyStateBlock(sentence, action = add) }
    }
}

/**
 * One folder's row card: its [name], the user's own words, its [place], its [status] and perhaps a [note] under it, with its
 * [button] on the right. Long words wrap beside the button.
 */
@Composable
fun FolderRowCard(name: String, place: String, status: String, note: AnnotatedString?, modifier: Modifier = Modifier, button: @Composable () -> Unit) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val spacing = Theme.spacing
    Row(
        modifier.fillMaxWidth().edged(shapes.card, colors.surface, colors.edge, ROW_EDGE).padding(vertical = spacing.s3, horizontal = spacing.s4),
        horizontalArrangement = Arrangement.spacedBy(spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.s1)) {
            KitText(name, TextKind.HEADING, userData = true)
            PlaceText(place)
            KitText(status, TextKind.BODY, tabularDigits = true)
            if (note != null) KitText(note, TextKind.BODY)
        }
        button()
    }
}

private val PAGE_MAX_WIDTH = 980.dp
private val ROW_EDGE = 2.dp
