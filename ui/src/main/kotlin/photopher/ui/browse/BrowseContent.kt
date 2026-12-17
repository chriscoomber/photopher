package photopher.ui.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import photopher.core.photo.PhotoId
import photopher.ui.kit.CollageCell
import photopher.ui.kit.EmptyStateBlock
import photopher.ui.kit.GroupTileView
import photopher.ui.kit.KitVerticalScroll
import photopher.ui.kit.TileFlow
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.empty_no_folders_body
import photopher.ui.strings.empty_no_folders_heading
import photopher.ui.strings.empty_nothing_found_body
import photopher.ui.strings.empty_nothing_found_heading
import photopher.ui.strings.tile_photo_count
import photopher.ui.strings.tile_photo_count_so_far
import photopher.ui.theme.Theme

/**
 * What the content area of My photos shows for [state]: an empty state, nothing (while the scan is still
 * looking), or one tile per folder that fills in as photos are found. Previews come from [cache].
 */
@Composable
fun BrowseContent(state: BrowseState, cache: ThumbCache) {
    val view by state.view.collectAsState()
    when (val current = view) {
        BrowseView.Loading, BrowseView.StillLooking -> Unit
        BrowseView.NoFolders -> EmptyStateBlock(
            stringResource(Res.string.empty_no_folders_heading), stringResource(Res.string.empty_no_folders_body),
        )
        BrowseView.NothingFound -> EmptyStateBlock(
            stringResource(Res.string.empty_nothing_found_heading), stringResource(Res.string.empty_nothing_found_body),
        )
        is BrowseView.Tiles -> {
            val spacing = Theme.spacing
            KitVerticalScroll {
                TileFlowPage(current, cache, Modifier.fillMaxWidth().padding(start = spacing.s4, end = spacing.s4, top = spacing.s2, bottom = spacing.s4))
            }
        }
    }
}

@Composable
private fun TileFlowPage(view: BrowseView.Tiles, cache: ThumbCache, modifier: Modifier) {
    Box(modifier) {
        TileFlow(view.tiles) { tile ->
            val count = tile.photoCount
            val countText = pluralStringResource(
                if (view.soFar) Res.plurals.tile_photo_count_so_far else Res.plurals.tile_photo_count, count, Formats.count(count),
            )
            GroupTileView(tile, countText) { id -> PhotoCell(id, cache) }
        }
    }
}

/** One collage position: draws the preview of [id] once it has loaded; leaving composition cancels the load. */
@Composable
private fun PhotoCell(id: PhotoId, cache: ThumbCache) {
    var bitmap by remember(id) { mutableStateOf(cache.cached(id)) }
    LaunchedEffect(id) { if (bitmap == null) bitmap = cache.preview(id) }
    CollageCell(bitmap)
}
