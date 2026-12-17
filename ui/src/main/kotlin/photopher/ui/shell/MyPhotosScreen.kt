package photopher.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import photopher.core.work.LockKind
import photopher.ui.browse.BrowseContent
import photopher.core.grouping.GroupLevel
import photopher.ui.browse.BrowseState
import photopher.ui.browse.BrowseView
import photopher.ui.browse.ThumbCache
import photopher.ui.kit.BusySign
import photopher.ui.kit.PathRow
import photopher.ui.kit.PathRowPart
import photopher.ui.kit.PathRowUp
import photopher.ui.nav.NavState
import photopher.ui.kit.PlaceItem
import photopher.ui.kit.PlainBackground
import photopher.ui.kit.ProgressPanel
import photopher.ui.kit.SideBarFrame
import photopher.ui.kit.Veil
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.first_scan_heading
import photopher.ui.strings.first_scan_note_after_count
import photopher.ui.strings.first_scan_note_alone
import photopher.ui.strings.first_scan_second_line
import photopher.ui.strings.my_photos
import photopher.ui.strings.path_separator
import photopher.ui.strings.up_to
import photopher.ui.strings.progress_count
import photopher.ui.theme.Theme

/**
 * My photos: the side bar, the path row and the content, with the scan lock over them. While locked a veil covers
 * the side bar and the main column; the busy sign sits in the content area and the progress panel at the top
 * of the main column, above the veil. [nav] is where the user is; the path row and the tiles move it.
 */
@Composable
fun MyPhotosScreen(shell: ShellState, browse: BrowseState, nav: NavState, cache: ThumbCache) {
    val locked by shell.locked.collectAsState()
    val overlay by shell.overlay.collectAsState()
    val view by browse.view.collectAsState()
    val title = stringResource(Res.string.my_photos)
    PlainBackground {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxHeight()) {
                SideBarFrame { PlaceItem(title, current = true) { } }
                if (locked) Veil(Modifier.matchParentSize())
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth()) {
                        MyPhotosPathRow((view as? BrowseView.Level)?.level, nav)
                        if (locked) Veil(Modifier.matchParentSize())
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        BrowseContent(browse, nav, cache)
                        if (locked) Veil(Modifier.matchParentSize())
                        if (overlay == LockOverlay.BusySign) BusySign()
                    }
                }
                (overlay as? LockOverlay.Panel)?.let { panel ->
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(Theme.spacing.s4)) { LockPanel(panel) }
                }
            }
        }
    }
}

/**
 * The path row for [level] (null while nothing is shown, which is the top level): "My photos" alone at the top; inside
 * a group, **Up to** the level above, every earlier part as a button and the folder's full place under the path.
 */
@Composable
private fun MyPhotosPathRow(level: GroupLevel?, nav: NavState) {
    val myPhotos = stringResource(Res.string.my_photos)
    val separator = stringResource(Res.string.path_separator)
    val path = level?.path.orEmpty()
    if (path.isEmpty()) {
        PathRow(up = null, parts = emptyList(), separator = separator, current = myPhotos, currentIsUserData = false, place = null)
        return
    }
    val parentName = if (path.size == 1) myPhotos else path[path.size - 2].name
    val earlier = listOf(PathRowPart(myPhotos, userData = false) { nav.goTo(null) }) +
        path.dropLast(1).map { part -> PathRowPart(part.name, userData = true) { nav.goTo(part.key) } }
    PathRow(
        up = PathRowUp(stringResource(Res.string.up_to, parentName), nav::up),
        parts = earlier,
        separator = separator,
        current = path.last().name,
        currentIsUserData = true,
        place = level?.place,
    )
}

@Composable
private fun LockPanel(panel: LockOverlay.Panel) {
    when (panel.kind) {
        LockKind.FIRST_SCAN -> {
            val count = panel.count
            ProgressPanel(
                heading = stringResource(Res.string.first_scan_heading),
                secondLine = stringResource(Res.string.first_scan_second_line),
                fraction = panel.fraction,
                countText = count?.let { stringResource(Res.string.progress_count, Formats.count(it.done), Formats.count(it.aboutTotal)) },
                note = stringResource(if (count == null) Res.string.first_scan_note_alone else Res.string.first_scan_note_after_count),
            )
        }
    }
}
