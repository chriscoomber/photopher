package photopher.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import photopher.core.grouping.GroupKey
import photopher.core.grouping.GroupLevel
import photopher.core.grouping.GroupTile
import photopher.core.grouping.ShowBy
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.CollageCell
import photopher.ui.kit.EmptyStateBlock
import photopher.ui.kit.GridPart
import photopher.ui.kit.GroupTileView
import photopher.ui.kit.GroupTileWords
import photopher.ui.kit.HeadingWords
import photopher.ui.kit.KitButton
import photopher.ui.kit.KitHeadedGrid
import photopher.ui.kit.KitIcon
import photopher.ui.kit.KitPartsGrid
import photopher.ui.kit.PhotoTile
import photopher.ui.kit.SectionHeading
import photopher.ui.kit.TileFlow
import photopher.ui.kit.headingHeights
import photopher.ui.kit.photoTileTag
import photopher.ui.kit.tileFlowHeight
import photopher.ui.nav.NavState
import photopher.ui.nav.ScrollSpot
import photopher.ui.select.SelectedPerGroup
import photopher.ui.select.SelectionState
import photopher.ui.select.selectingNow
import photopher.ui.select.tickedNow
import photopher.ui.shell.PressedTile
import photopher.ui.shell.SameSpotGuard
import photopher.ui.shell.ignoresSecondOn
import photopher.ui.strings.Emphasis
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.add_a_folder
import photopher.ui.strings.add_another_folder
import photopher.ui.strings.camera_not_known
import photopher.ui.strings.camera_not_known_reason
import photopher.ui.strings.check_them
import photopher.ui.strings.date_not_known
import photopher.ui.strings.date_not_known_reason
import photopher.ui.strings.empty_no_folders_body
import photopher.ui.strings.empty_no_folders_heading
import photopher.ui.strings.empty_nothing_found_body
import photopher.ui.strings.empty_nothing_found_heading
import photopher.ui.strings.empty_nothing_found_left_out
import photopher.ui.strings.empty_nothing_found_look_again
import photopher.ui.strings.look_for_new_photos
import photopher.ui.strings.model_not_known
import photopher.ui.strings.month_heading
import photopher.ui.strings.model_not_known_reason_a
import photopher.ui.strings.model_not_known_reason_an
import photopher.ui.strings.photos_in_this_folder
import photopher.ui.strings.photos_taken_in
import photopher.ui.strings.photos_taken_with_a
import photopher.ui.strings.photos_taken_with_an
import photopher.ui.strings.tile_photo_count
import photopher.ui.strings.tile_photo_count_so_far
import photopher.ui.strings.tile_selected_count
import photopher.ui.theme.Theme
import java.time.YearMonth

/**
 * What the content area of My photos shows for [state]: an empty state, nothing (while the scan is still looking), or
 * the level on screen: its group tiles, then a heading and its photos (its own, or loose ones with the reason). Tiles open their group
 * through [nav], which also keeps each level's scroll position; a photo tile opens the photo view, or is ticked while [selecting]. [spots] keeps the second click of
 * a double-click from the tiles then. Previews come from [cache]. [bottomRoom] is extra space under the last row, so a message bar never hides it. The two empty states
 * carry **+ Add a folder** and **+ Add another folder**, which call [onAddFolder] and are hidden while selecting; with images left
 * out, the second also has **Check them**, which calls [onCheckLeftOut] and is greyed out then, as the images left out have no selecting.
 * While selecting, a group tile says how many of its photos are selected ([selectedPerGroup]).
 */
@Composable
fun BrowseContent(
    state: BrowseState,
    nav: NavState,
    selecting: SelectionState,
    selectedPerGroup: SelectedPerGroup,
    spots: SameSpotGuard,
    cache: ThumbCache,
    bottomRoom: Dp,
    onAddFolder: () -> Unit,
    onCheckLeftOut: () -> Unit,
) {
    val view by state.view.collectAsState()
    val isSelecting = selecting.selectingNow()
    when (val current = view) {
        BrowseView.Loading, BrowseView.StillLooking -> Unit
        BrowseView.NoFolders -> EmptyStateBlock(
            stringResource(Res.string.empty_no_folders_heading), AnnotatedString(stringResource(Res.string.empty_no_folders_body)),
            action = if (isSelecting) null else ({ AddFolderButton(stringResource(Res.string.add_a_folder), onAddFolder) }),
        )
        is BrowseView.NothingFound -> NothingFound(current.leftOut, isSelecting, onAddFolder, onCheckLeftOut)
        is BrowseView.Level -> LevelGrid(current, nav, selecting, selectedPerGroup, spots, cache, bottomRoom)
    }
}

/** The main button of an empty state, which adds a folder. */
@Composable
private fun AddFolderButton(words: String, onAddFolder: () -> Unit) = KitButton(words, ButtonKind.PRIMARY, icon = KitIcon.PLUS, onClick = onAddFolder)

/**
 * Folders are tracked but hold no photos. With [leftOut] images left out it says so and offers to check them. While [isSelecting]
 * that is greyed out, and adding a folder is hidden.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NothingFound(leftOut: Int, isSelecting: Boolean, onAddFolder: () -> Unit, onCheckLeftOut: () -> Unit) {
    EmptyStateBlock(
        stringResource(Res.string.empty_nothing_found_heading),
        AnnotatedString(stringResource(Res.string.empty_nothing_found_body)),
        more = listOfNotNull(
            Emphasis.fill(stringResource(Res.string.empty_nothing_found_look_again), Emphasis.strong(stringResource(Res.string.look_for_new_photos))),
            if (leftOut > 0) AnnotatedString(pluralStringResource(Res.plurals.empty_nothing_found_left_out, leftOut, Formats.count(leftOut))) else null,
        ),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.s3, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.s2),
        ) {
            if (!isSelecting) AddFolderButton(stringResource(Res.string.add_another_folder), onAddFolder)
            if (leftOut > 0) KitButton(stringResource(Res.string.check_them), ButtonKind.SECONDARY, enabled = !isSelecting, onTint = true, onClick = onCheckLeftOut)
        }
    }
}

/**
 * One level in one lazy grid: the group tiles as a single full-width item (they wrap in rows, each row as tall as its
 * tallest tile), then the heading, then one cell per photo. The grid is made afresh for each level, starting where
 * [nav] says, and tells [nav] where it is scrolled to. The list of all photos is a grid with its own headings instead. Cells scrolled out of the grid leave composition, which
 * cancels their preview loads.
 */
@Composable
private fun LevelGrid(
    view: BrowseView.Level, nav: NavState, selecting: SelectionState, selectedPerGroup: SelectedPerGroup, spots: SameSpotGuard, cache: ThumbCache, bottomRoom: Dp,
) {
    val level = view.level
    val levelKey = level.key
    val spacing = Theme.spacing
    val ticked = selecting.photos.collectAsState()
    val selectedCounts = selectedPerGroup.counts.collectAsState()
    val padding = PaddingValues(start = spacing.s4, end = spacing.s4, top = spacing.s2, bottom = spacing.s4 + bottomRoom)
    val photoCell: @Composable (PhotoId) -> Unit = { id -> PhotoCell(id, cache, selecting, spots, ticked, onOpen = { nav.openPhoto(id) }) }
    key(levelKey) {
        val grid = rememberGridAt(nav.scrollFor(levelKey)) { nav.scrolled(levelKey, it) }
        if (level.headings.isNotEmpty()) {
            MonthsGrid(grid, level, padding, photoCell)
        } else {
            TilesAndPhotosGrid(grid, level, view.soFar, padding, photoCell) { tile ->
                GroupCell(tile, view.soFar, selectedCounts, spots, cache, onOpen = { nav.open(tile.key) })
            }
        }
    }
}

/**
 * The group tiles of [level], each drawn by [groupCell], as one block with no photos under it; then its photos, each drawn by
 * [photoCell], under their heading. Either may be missing. [soFar] is as for [GroupCell].
 */
@Composable
private fun TilesAndPhotosGrid(
    grid: LazyGridState, level: GroupLevel, soFar: Boolean, padding: PaddingValues,
    photoCell: @Composable (PhotoId) -> Unit, groupCell: @Composable (GroupTile) -> Unit,
) {
    val heading = photosHeading(level.key)
    val parts = remember(level) {
        listOfNotNull(
            GridPart(TILES_PART, cells = 0).takeIf { level.tiles.isNotEmpty() },
            GridPart(PHOTOS_PART, level.photos.size).takeIf { level.photos.isNotEmpty() },
        )
    }
    KitPartsGrid(
        state = grid,
        parts = parts,
        cells = level.photos,
        cellKey = { it.value },
        headHeights = { width ->
            parts.map { part ->
                when {
                    part.key == TILES_PART -> tileFlowHeight(level.tiles.map { GroupTileWords(it.name, listOf(countWords(it, soFar), allSelectedWords(it))) }, width)
                    heading != null -> headingHeights(listOf(heading), width).single()
                    else -> 0
                }
            }
        },
        head = { part ->
            if (part.key == TILES_PART) TileFlow(level.tiles, groupCell) else if (heading != null) SectionHeading(heading.text, heading.reason)
        },
        cellSize = Theme.sizes.photoTile,
        gap = Theme.spacing.s2,
        padding = padding,
        cell = photoCell,
    )
}

/** The list of all photos: those of each month under its heading, then those with no date and why. Each is drawn by [photoCell]. */
@Composable
private fun MonthsGrid(grid: LazyGridState, level: GroupLevel, padding: PaddingValues, photoCell: @Composable (PhotoId) -> Unit) {
    val undated = HeadingWords(stringResource(Res.string.date_not_known), stringResource(Res.string.date_not_known_reason))
    val parts = remember(level) {
        level.headings.mapIndexed { index, heading ->
            val end = level.headings.getOrNull(index + 1)?.at ?: level.photos.size
            GridPart(heading.month ?: NO_MONTH, end - heading.at)
        }
    }
    KitHeadedGrid(
        state = grid,
        parts = parts,
        cells = level.photos,
        cellKey = { it.value },
        reasonOf = { if (it.key == NO_MONTH) undated.reason else null },
        headingOf = { part ->
            val month = part.key as? YearMonth
            if (month == null) undated else HeadingWords(stringResource(Res.string.month_heading, Formats.month(month.month), month.year.toString()))
        },
        cellSize = Theme.sizes.photoTile,
        gap = Theme.spacing.s2,
        padding = padding,
        cell = photoCell,
    )
}

/**
 * The tile of a group in a grid, which a press opens. It says how many photos the group holds ([soFar] while a lock is still filling it
 * in), or how many of them are selected when some are. [selectedCounts] is the state of [SelectedPerGroup.counts], collected once by
 * the grid. Its own part of the drawing, so a tick draws only the tiles of the groups that hold the photo again.
 */
@Composable
internal fun GroupCell(
    tile: GroupTile, soFar: Boolean, selectedCounts: State<Map<GroupKey, Int>>, spots: SameSpotGuard, cache: ThumbCache, onOpen: () -> Unit,
) {
    val selected by remember(tile.key, selectedCounts) { derivedStateOf { selectedCounts.value[tile.key] ?: 0 } }
    val countText = if (selected > 0) {
        stringResource(Res.string.tile_selected_count, Formats.count(selected), Formats.count(tile.photoCount))
    } else {
        countWords(tile, soFar)
    }
    GroupTileView(
        tile, countText, longestCountText = allSelectedWords(tile), hoverText = tile.place, onOpen,
        Modifier.ignoresSecondOn(PressedTile.Group, spots),
    ) { id -> CollageCell(rememberPreview(id, cache)) }
}

/** How many photos the group of [tile] holds, [soFar] while a lock is still filling it in. */
@Composable
private fun countWords(tile: GroupTile, soFar: Boolean): String =
    pluralStringResource(if (soFar) Res.plurals.tile_photo_count_so_far else Res.plurals.tile_photo_count, tile.photoCount, Formats.count(tile.photoCount))

/** The count line of [tile] when all its photos are selected: the longest it can say while selecting. */
@Composable
private fun allSelectedWords(tile: GroupTile): String =
    Formats.count(tile.photoCount).let { all -> stringResource(Res.string.tile_selected_count, all, all) }

/**
 * The tile of photo [id] in a grid: a press opens it with [onOpen] or, while [selecting], ticks it, and holding it down starts
 * selecting with it. [spots] makes a double-click tick once. [ticked] is the state of [SelectionState.photos], collected once by the
 * grid. Its own part of the drawing, so a tick draws this tile again and no other.
 */
@Composable
internal fun PhotoCell(
    id: PhotoId, cache: ThumbCache, selecting: SelectionState, spots: SameSpotGuard, ticked: State<Set<PhotoId>?>, onOpen: () -> Unit,
) {
    PhotoTile(
        rememberPreview(id, cache), tickedNow(id, ticked),
        onPress = { selecting.pressed(id, onOpen) }, onLongPress = { selecting.longPressed(id) },
        Modifier.testTag(photoTileTag(id)).ignoresSecondOn(PressedTile.Photo(id), spots),
    )
}

/** What the photos of the level [key] are, for the heading over them: the group's own, or loose ones with the reason they are loose. Null: no heading. */
@Composable
private fun photosHeading(key: GroupKey): HeadingWords? = when (key) {
    is GroupKey.Folder -> HeadingWords(stringResource(Res.string.photos_in_this_folder))
    is GroupKey.Month ->
        HeadingWords(stringResource(Res.string.photos_taken_in, Formats.month(key.month), key.year.toString()))
    is GroupKey.CameraModel -> {
        val camera = Formats.camera(Camera(key.make, key.model)).orEmpty()
        val words = if (Formats.takesAn(camera)) Res.string.photos_taken_with_an else Res.string.photos_taken_with_a
        HeadingWords(stringResource(words, camera))
    }
    is GroupKey.CameraMake -> {
        val reason = if (Formats.takesAn(key.make)) Res.string.model_not_known_reason_an else Res.string.model_not_known_reason_a
        HeadingWords(stringResource(Res.string.model_not_known), stringResource(reason, key.make))
    }
    is GroupKey.Top -> when (key.showBy) {
        ShowBy.DATE_TAKEN -> HeadingWords(stringResource(Res.string.date_not_known), stringResource(Res.string.date_not_known_reason))
        ShowBy.CAMERA -> HeadingWords(stringResource(Res.string.camera_not_known), stringResource(Res.string.camera_not_known_reason))
        // By folder every photo is in a folder's group, so the top level has none to head.
        ShowBy.FOLDER -> null
        // The list of all photos has its own headings among the photos.
        ShowBy.ALL_PHOTOS -> null
    }
    // Every dated photo has a month, so a year has none of its own to head.
    is GroupKey.Year -> null
}

/** The state of a grid that starts at [start] (read once, as the grid is made) and tells [onScrolled] where it is from then on. */
@Composable
internal fun rememberGridAt(start: ScrollSpot, onScrolled: (ScrollSpot) -> Unit): LazyGridState {
    val spot = remember { start }
    val grid = rememberLazyGridState(spot.index, spot.offset)
    LaunchedEffect(grid) {
        snapshotFlow { ScrollSpot(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset) }.collect { onScrolled(it) }
    }
    return grid
}

/**
 * The preview of [id]: at once if it is in memory, else null until it has loaded, then each remade one.
 * Leaving composition cancels the load and the wait.
 */
@Composable
internal fun rememberPreview(id: PhotoId, cache: ThumbCache): ImageBitmap? {
    val previews = remember(id, cache) { cache.previews(id) }
    val bitmap by previews.collectAsState(initial = remember(id, cache) { cache.cached(id) })
    return bitmap
}

private const val TILES_PART = "tiles"
private const val PHOTOS_PART = "photos"

/** Stands for the month of the photos whose date is not known. */
private const val NO_MONTH = "no month"
