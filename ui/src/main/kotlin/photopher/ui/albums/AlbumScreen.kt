package photopher.ui.albums

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import photopher.core.album.AlbumId
import photopher.ui.browse.PhotoCell
import photopher.ui.browse.ThumbCache
import photopher.ui.browse.rememberGridAt
import photopher.ui.kit.AlbumHeading
import photopher.ui.kit.EmptyStateBlock
import photopher.ui.kit.KitScrollingGrid
import photopher.ui.nav.NavState
import photopher.ui.select.SelectionState
import photopher.ui.shell.SameSpotGuard
import photopher.ui.strings.Emphasis
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.add_to_album
import photopher.ui.strings.album_empty_body
import photopher.ui.strings.album_empty_heading
import photopher.ui.strings.album_title
import photopher.ui.strings.my_photos
import photopher.ui.strings.select
import photopher.ui.strings.tile_photo_count
import photopher.ui.theme.Theme

/**
 * The album [id] as [state] has it: its name and count, then its photos, which open the photo view through [nav], or are ticked while [selecting], once by a double-click, as [spots] knows it; or, with
 * no photos, how to add some. The heading scrolls with the photos, and [nav] keeps the scroll position while a photo is
 * open. Previews come from [cache]. [bottomRoom] is extra space under the last row, so a message bar never hides it.
 * Nothing is drawn for the moment until the album is worked out.
 */
@Composable
fun AlbumScreen(id: AlbumId, state: AlbumsState, nav: NavState, selecting: SelectionState, spots: SameSpotGuard, cache: ThumbCache, bottomRoom: Dp) {
    val open by state.open.collectAsState()
    // For a moment after going from one album to another it is still the old one.
    val album = open?.takeIf { it.id == id } ?: return
    if (album.photos.isEmpty()) EmptyAlbum(album) else key(id) { AlbumGrid(album, nav, selecting, spots, cache, bottomRoom) }
}

@Composable
private fun AlbumGrid(album: AlbumView, nav: NavState, selecting: SelectionState, spots: SameSpotGuard, cache: ThumbCache, bottomRoom: Dp) {
    val spacing = Theme.spacing
    val ticked = selecting.photos.collectAsState()
    val grid = rememberGridAt(nav.albumScroll) { nav.albumScrolled(album.id, it) }
    KitScrollingGrid(
        state = grid,
        cellSize = Theme.sizes.photoTile,
        gap = spacing.s2,
        padding = PaddingValues(start = spacing.s4, end = spacing.s4, top = spacing.s5, bottom = spacing.s4 + bottomRoom),
    ) {
        item(key = HEADING_ITEM, span = { GridItemSpan(maxLineSpan) }) { Heading(album, Modifier.padding(bottom = spacing.s2)) }
        items(album.photos, key = { it.value }) { photo ->
            PhotoCell(photo, cache, selecting, spots, ticked, onOpen = { nav.openAlbumPhoto(photo) })
        }
    }
}

@Composable
private fun EmptyAlbum(album: AlbumView) {
    val spacing = Theme.spacing
    Column {
        Heading(album, Modifier.padding(start = spacing.s4, end = spacing.s4, top = spacing.s5))
        EmptyStateBlock(
            stringResource(Res.string.album_empty_heading),
            Emphasis.fill(
                stringResource(Res.string.album_empty_body),
                Emphasis.name(stringResource(Res.string.my_photos)), Emphasis.name(stringResource(Res.string.select)),
                Emphasis.name(stringResource(Res.string.add_to_album)), Emphasis.name(stringResource(Res.string.add_to_album)),
            ),
        )
    }
}

@Composable
private fun Heading(album: AlbumView, modifier: Modifier) = AlbumHeading(
    Emphasis.fill(stringResource(Res.string.album_title), Emphasis.name(album.name)),
    pluralStringResource(Res.plurals.tile_photo_count, album.photos.size, Formats.count(album.photos.size)),
    modifier,
)

private const val HEADING_ITEM = "heading"
