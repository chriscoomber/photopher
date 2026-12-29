package photopher.ui.kit

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import photopher.core.grouping.GroupTile
import photopher.core.photo.PhotoId
import photopher.ui.theme.Theme
import photopher.ui.theme.tabular

/**
 * One group tile of My photos: a 2 by 2 collage of up to four photos, the group's name (which wraps, never cut off)
 * and a count line. [countText] is the finished words, for example "12 photos so far", and [longestCountText] the
 * longest it can become: the tile keeps room for it, so it never changes height under the user. [cell] draws one collage
 * position for a photo (a position with no photo draws nothing, so it shows the plain tile). [hoverText] (the
 * folder's full place) shows about half a second after the pointer stops over the tile; null shows none.
 *
 * The whole tile is one button that calls [onOpen]: hovered, its edge darkens and its shadow grows; pressed, it
 * takes the hover fill; focused by the keyboard, it gets the focus ring, and Enter or Space opens it. During a lock
 * ([LocalInputLocked]) it has no hover look, no hover text and ignores clicks. It fills the height it is given, so a
 * row of tiles lines up. [modifier] is for the tile itself.
 */
@Composable
fun GroupTileView(
    tile: GroupTile, countText: String, longestCountText: String, hoverText: String?, onOpen: () -> Unit, modifier: Modifier = Modifier,
    cell: @Composable (PhotoId) -> Unit,
) {
    val colors = Theme.colors
    val shapes = Theme.shapes
    val sizes = Theme.sizes
    val spacing = Theme.spacing
    val active = !LocalInputLocked.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val fill by fadedTo(if (active && pressed) colors.hover else colors.surface)
    val edge by fadedTo(if (active && (hovered || pressed)) colors.hoverEdge else colors.edge)
    val shadow = if (active && hovered) Theme.elevation.level2 else Theme.elevation.level1

    HoverText(hoverText, enabled = active) {
        Column(
            modifier
                .fillMaxSize()
                .pointerHoverIcon(if (active) PointerIcon.Hand else PointerIcon.Default)
                .focusRing(focused, shapes.card)
                .elevated(shadow, shapes.card)
                .edged(shapes.card, fill, edge, shapes.controlEdge)
                .hoverable(interaction, enabled = active)
                .clickable(interaction, indication = null, enabled = active, role = Role.Button, onClick = onOpen)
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
            Box(Modifier.padding(top = spacing.s1)) {
                // Only takes up its room: neither seen nor read out.
                KitText(longestCountText, TextKind.SMALL, tabularDigits = true, modifier = Modifier.alpha(0f).clearAndSetSemantics {})
                KitText(countText, TextKind.SMALL, TextTone.MUTED, tabularDigits = true)
            }
        }
    }
}

/** The start of every photo tile's test tag. */
const val PHOTO_TILE_TAG_PREFIX = "photo-"

/** The test tag of the photo tile of photo [id], for the UI tests that open a photo. */
fun photoTileTag(id: PhotoId): String = "$PHOTO_TILE_TAG_PREFIX${id.value}"

/**
 * One photo tile: the square [bitmap] preview, cropped to fill the photo tile size with rounded corners, or the
 * "preview not ready yet" grey block while it is null. The whole tile is a button that calls [onPress], or [onLongPress] when
 * it is held down (the mouse button, or Enter or Space): hovered, a ring in the border colour shows round it; focused by the
 * keyboard, the focus ring replaces that ring, and Enter or Space presses it. While selecting, [ticked] says whether the photo is
 * selected: a tick box shows in its corner, and a selected one has a thick frame too. Null: not selecting, and it has neither. During
 * a lock ([LocalInputLocked]) it has no hover look and ignores clicks, and keeps its tick. [modifier] lets a test find it.
 */
@Composable
fun PhotoTile(bitmap: ImageBitmap?, ticked: Boolean?, onPress: () -> Unit, onLongPress: () -> Unit, modifier: Modifier = Modifier) {
    val active = !LocalInputLocked.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    val radius = Theme.shapes.small
    val ring = when {
        focused && LocalFocusVisible.current -> Modifier.focusRing(true, radius)
        active && hovered -> Modifier.focusRing(true, radius, Theme.colors.border, always = true)
        else -> Modifier
    }
    Box(
        modifier
            .size(Theme.sizes.photoTile)
            .pointerHoverIcon(if (active) PointerIcon.Hand else PointerIcon.Default)
            .then(ring)
            .hoverable(interaction, enabled = active)
            .combinedClickable(
                interaction, indication = null, enabled = active, role = if (ticked == null) Role.Button else Role.Checkbox,
                onLongClick = onLongPress, onClick = onPress,
            )
            .semantics { if (ticked != null) toggleableState = ToggleableState(ticked) }
            .clip(RoundedCornerShape(radius)),
    ) {
        CollageCell(bitmap)
        if (ticked != null) PhotoTick(ticked)
    }
}

/** What selecting draws over a photo: its tick box, and a frame when it is [ticked], which shows on light and dark photos alike. */
@Composable
private fun BoxScope.PhotoTick(ticked: Boolean) {
    val colors = Theme.colors
    if (ticked) {
        Box(
            Modifier.fillMaxSize().border(SELECTION_FRAME, colors.selection, RoundedCornerShape(Theme.shapes.small))
                .padding(SELECTION_FRAME).border(SELECTION_INNER_LINE, colors.selectionInner),
        )
    }
    Box(Modifier.align(Alignment.TopEnd).padding(TICK_BOX_INSET)) {
        TickBox(ticked, tickedFill = colors.selection, tickedEdge = colors.selectionInner)
    }
}

private val SELECTION_FRAME = 4.dp
private val SELECTION_INNER_LINE = 2.dp
private val TICK_BOX_INSET = 6.dp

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

/** The words that decide how tall a [GroupTileView] is: the group's [name], and every count line it must have room for. */
data class GroupTileWords(val name: String, val counts: List<String>)

/**
 * The height, in pixels, of a [TileFlow] of [GroupTileView]s with these [words], [width] pixels wide. It is worked out from the
 * words alone, so a grid knows it for tiles that were never drawn. It follows the layout of the two: change them together.
 */
@Composable
internal fun tileFlowHeight(words: List<GroupTileWords>, width: Int): Int {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val nameStyle = styleOf(TextKind.TILE_NAME)
    val countStyle = tabular(styleOf(TextKind.SMALL))
    val sizes = Theme.sizes
    val spacing = Theme.spacing
    return remember(words, width, density, measurer, nameStyle, countStyle, sizes, spacing) {
        with(density) {
            val gap = spacing.s4.roundToPx()
            val tileWidth = sizes.groupTileWidth.roundToPx()
            val inset = spacing.s2.roundToPx()
            val textWidth = Constraints(maxWidth = tileWidth - 2 * inset)
            fun height(text: String, style: TextStyle) = measurer.measure(text, style, constraints = textWidth, density = density).size.height
            // Many tiles have the same count line, so each is measured once.
            val counts = words.flatMap { it.counts }.distinct().associateWith { height(it, countStyle) }
            val aroundTexts = 2 * inset + sizes.collage.roundToPx() + spacing.s2.roundToPx() + spacing.s1.roundToPx()
            val perRow = ((width + gap) / (tileWidth + gap)).coerceAtLeast(1)
            val rows = words.chunked(perRow) { row -> row.maxOf { tile -> aroundTexts + height(tile.name, nameStyle) + tile.counts.maxOf(counts::getValue) } }
            rows.sum() + gap * (rows.size - 1).coerceAtLeast(0)
        }
    }
}
