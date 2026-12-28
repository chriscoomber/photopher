package photopher.ui.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import photopher.core.photo.PhotoId
import photopher.ui.kit.CollageCell
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.EmptyStateBlock
import photopher.ui.kit.KitButton
import photopher.ui.kit.KitIcon
import photopher.ui.kit.GroupTileView
import photopher.ui.kit.KitScrollingGrid
import photopher.ui.kit.KitText
import photopher.ui.kit.PhotoTile
import photopher.ui.kit.TextKind
import photopher.ui.kit.TileFlow
import photopher.ui.kit.photoTileTag
import photopher.ui.nav.NavState
import photopher.ui.nav.ScrollSpot
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.add_a_folder
import photopher.ui.strings.add_another_folder
import photopher.ui.strings.empty_no_folders_body
import photopher.ui.strings.empty_no_folders_heading
import photopher.ui.strings.empty_nothing_found_body
import photopher.ui.strings.empty_nothing_found_heading
import photopher.ui.strings.photos_in_this_folder
import photopher.ui.strings.tile_photo_count
import photopher.ui.strings.tile_photo_count_so_far
import photopher.ui.theme.Theme

/**
 * What the content area of My photos shows for [state]: an empty state, nothing (while the scan is still looking), or
 * the level on screen: its group tiles, then "Photos in this folder" and its own photos. Tiles open their group
 * through [nav], which also keeps each level's scroll position; a photo tile opens the photo view. Previews come from
 * [cache]. [bottomRoom] is extra space under the last row, so a message bar never hides it. The two empty states
 * carry **+ Add a folder** and **+ Add another folder**, which call [onAddFolder].
 */
@Composable
fun BrowseContent(state: BrowseState, nav: NavState, cache: ThumbCache, bottomRoom: Dp, onAddFolder: () -> Unit) {
    val view by state.view.collectAsState()
    when (val current = view) {
        BrowseView.Loading, BrowseView.StillLooking -> Unit
        BrowseView.NoFolders -> EmptyStateBlock(
            stringResource(Res.string.empty_no_folders_heading), stringResource(Res.string.empty_no_folders_body),
        ) { KitButton(stringResource(Res.string.add_a_folder), ButtonKind.PRIMARY, icon = KitIcon.PLUS, onClick = onAddFolder) }
        BrowseView.NothingFound -> EmptyStateBlock(
            stringResource(Res.string.empty_nothing_found_heading), stringResource(Res.string.empty_nothing_found_body),
        ) { KitButton(stringResource(Res.string.add_another_folder), ButtonKind.PRIMARY, icon = KitIcon.PLUS, onClick = onAddFolder) }
        is BrowseView.Level -> LevelGrid(current, nav, cache, bottomRoom)
    }
}

/**
 * One level in one lazy grid: the group tiles as a single full-width item (they wrap in rows, each row as tall as its
 * tallest tile), then the heading, then one cell per photo. The grid is made afresh for each level, starting where
 * [nav] says, and tells [nav] where it is scrolled to. Cells scrolled out of the grid leave composition, which
 * cancels their preview loads.
 */
@Composable
private fun LevelGrid(view: BrowseView.Level, nav: NavState, cache: ThumbCache, bottomRoom: Dp) {
    val level = view.level
    val levelKey = level.key
    val spacing = Theme.spacing
    key(levelKey) {
        val start = remember { nav.scrollFor(levelKey) }
        val grid = rememberLazyGridState(start.index, start.offset)
        LaunchedEffect(grid) {
            snapshotFlow { ScrollSpot(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset) }
                .collect { nav.scrolled(levelKey, it) }
        }
        KitScrollingGrid(
            state = grid,
            cellSize = Theme.sizes.photoTile,
            gap = spacing.s2,
            padding = PaddingValues(start = spacing.s4, end = spacing.s4, top = spacing.s2, bottom = spacing.s4 + bottomRoom),
        ) {
            if (level.tiles.isNotEmpty()) {
                item(key = TILES_ITEM, span = { GridItemSpan(maxLineSpan) }) {
                    TileFlow(level.tiles) { tile ->
                        val count = tile.photoCount
                        val countText = pluralStringResource(
                            if (view.soFar) Res.plurals.tile_photo_count_so_far else Res.plurals.tile_photo_count,
                            count, Formats.count(count),
                        )
                        GroupTileView(tile, countText, hoverText = tile.place, onOpen = { nav.open(tile.key) }) { id ->
                            CollageCell(rememberPreview(id, cache))
                        }
                    }
                }
            }
            // The top level, shown by Folder, never has photos of its own; inside a group the photos get their heading.
            if (levelKey != null && level.photos.isNotEmpty()) {
                item(key = HEADING_ITEM, span = { GridItemSpan(maxLineSpan) }) {
                    // The grid's gap gives the 8 below and part of the 24 above.
                    KitText(stringResource(Res.string.photos_in_this_folder), TextKind.HEADING, modifier = Modifier.padding(top = spacing.s4))
                }
            }
            items(level.photos, key = { it.value }) { id -> PhotoTile(rememberPreview(id, cache), onOpen = { nav.openPhoto(id) }, Modifier.testTag(photoTileTag(id))) }
        }
    }
}

/**
 * The preview of [id]: at once if it is in memory, else null until it has loaded, then each remade one.
 * Leaving composition cancels the load and the wait.
 */
@Composable
private fun rememberPreview(id: PhotoId, cache: ThumbCache): ImageBitmap? {
    val previews = remember(id, cache) { cache.previews(id) }
    val bitmap by previews.collectAsState(initial = remember(id, cache) { cache.cached(id) })
    return bitmap
}

private const val TILES_ITEM = "tiles"
private const val HEADING_ITEM = "heading"
