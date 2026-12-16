package photopher.ui.kit

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import photopher.core.grouping.GroupTile
import photopher.core.photo.PhotoId
import photopher.ui.theme.Theme

/**
 * One tile of My photos: a 2 by 2 collage of up to four photos, the folder's name (which wraps, never cut off)
 * and a count line. [countText] is the finished words, for example "12 photos so far"; [cell] draws one
 * collage position for a photo (a position with no photo draws nothing). A tile has no hover, press or
 * focus look: it cannot be opened yet. It fills the height it is given, so a row of tiles lines up.
 */
@Composable
fun GroupTileView(tile: GroupTile, countText: String, cell: @Composable (PhotoId) -> Unit) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val sizes = Theme.sizes
    val spacing = Theme.spacing
    Column(
        Modifier
            .fillMaxSize()
            .elevated(Theme.elevation.level1, shapes.card)
            .edged(shapes.card, colors.surface, colors.edge, shapes.controlEdge)
            .padding(spacing.s2),
    ) {
        Column(
            Modifier.size(sizes.collage).clip(RoundedCornerShape(shapes.small)),
            verticalArrangement = Arrangement.spacedBy(sizes.collageGap),
        ) {
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(sizes.collageGap)) {
                    for (column in 0 until 2) {
                        Box(Modifier.size(sizes.collageCell)) {
                            tile.collage.getOrNull(row * 2 + column)?.let { cell(it) }
                        }
                    }
                }
            }
        }
        KitText(tile.name, TextKind.TILE_NAME, userData = true, modifier = Modifier.padding(top = spacing.s2))
        KitText(
            countText, TextKind.SMALL, TextTone.MUTED, tabularDigits = true,
            modifier = Modifier.padding(top = spacing.s1),
        )
    }
}

/**
 * One collage position: the [bitmap] cropped to fill it, or the "preview not ready yet" look when it is
 * null (a grey cell; in high contrast black with a dashed edge).
 */
@Composable
fun CollageCell(bitmap: ImageBitmap?) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    if (bitmap == null) {
        Box(Modifier.fillMaxSize().edged(0.dp, colors.previewNotReadyFill, colors.previewNotReadyEdge, shapes.controlEdge, dashed = true))
    } else {
        Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/**
 * Lays [tiles] out in rows that wrap, [tile] drawing each in a column as wide as a group tile, with the page
 * spacing between them. Every tile takes the height of the tallest in its row. Not lazy: there is at most one
 * tile per tracked folder, and a lazy grid cannot give a row its tallest item's height.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> TileFlow(tiles: List<T>, tile: @Composable (T) -> Unit) {
    val gap = Theme.spacing.s4
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (item in tiles) {
            Box(Modifier.width(Theme.sizes.groupTileWidth).fillMaxRowHeight()) { tile(item) }
        }
    }
}
