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
import photopher.ui.browse.BrowseState
import photopher.ui.browse.ThumbCache
import photopher.ui.kit.BusySign
import photopher.ui.kit.PathRow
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
import photopher.ui.strings.progress_count
import photopher.ui.theme.Theme

/**
 * My photos: the side bar, the path row and the content, with the scan lock over them. While locked a veil covers
 * the side bar and the main column; the busy sign sits in the content area and the progress panel at the top
 * of the main column, above the veil.
 */
@Composable
fun MyPhotosScreen(shell: ShellState, browse: BrowseState, cache: ThumbCache) {
    val locked by shell.locked.collectAsState()
    val overlay by shell.overlay.collectAsState()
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
                        PathRow(title)
                        if (locked) Veil(Modifier.matchParentSize())
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        BrowseContent(browse, cache)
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
