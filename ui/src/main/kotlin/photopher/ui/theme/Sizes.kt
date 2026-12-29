package photopher.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/** The sizes of the visual style guide (section 5.2), in dp. Larger text makes the controls and panels bigger. */
@Suppress("LongParameterList")
data class PhotopherSizes(
    val minTarget: Dp, val buttonPaddingH: Dp, val icon: Dp, val tickBox: Dp, val primaryTallHeight: Dp,
    val welcomeRowMinHeight: Dp, val welcomeColumnWidth: Dp, val emptyStateMaxWidth: Dp,
    val groupTileWidth: Dp, val collage: Dp, val collageCell: Dp, val collageGap: Dp, val photoTile: Dp,
    val sideBarWidth: Dp, val topBarMinHeight: Dp, val pathRowMinHeight: Dp, val textBoxHeight: Dp, val searchBoxWidth: Dp,
    val progressBarHeight: Dp, val spinner: Dp, val spinnerRing: Dp,
    val dialogWidth: Dp, val dialogMinWidth: Dp, val scrollBarWidth: Dp, val photoViewSwitchContentWidth: Dp,
    val bigStepWidth: Dp, val bigStepMinHeight: Dp, val narrowStepWidth: Dp, val narrowStepHeight: Dp,
    val detailsPanelWidth: Dp, val reasonLineHeight: Dp, val messageRoom: Dp,
    val photoMessageBoxMaxWidth: Dp, val detailsColumnMinWidth: Dp, val photoAreaMinHeight: Dp, val photoMessageBoxRoomyArea: Dp,
    val fullWindowStripWidth: Dp, val fullWindowStripTop: Dp, val fullWindowStepWidth: Dp, val fullWindowStepHeight: Dp,
    val leftOutSwitchContentWidth: Dp, val leftOutListWidth: Dp, val leftOutPictureMinWidth: Dp,
    val settingsCardMinWidth: Dp, val settingsCardMaxWidth: Dp, val settingsCardMinHeight: Dp,
    val progressPanelMaxWidthFullWindow: Dp, val albumRowMinHeight: Dp,
)

internal fun photopherSizes(larger: Boolean): PhotopherSizes {
    fun size(normal: Int, largerValue: Int = normal): Dp = (if (larger) largerValue else normal).dp
    return PhotopherSizes(
        minTarget = size(44, 52), buttonPaddingH = size(16, 20), icon = size(20, 24), tickBox = size(28, 32),
        primaryTallHeight = size(56, 64), welcomeRowMinHeight = size(64), welcomeColumnWidth = size(720),
        emptyStateMaxWidth = size(560), groupTileWidth = size(180), collage = size(160), collageCell = size(79),
        collageGap = size(2), photoTile = size(120), sideBarWidth = size(232, 272), topBarMinHeight = size(64, 76),
        pathRowMinHeight = size(56), textBoxHeight = size(44, 52), searchBoxWidth = size(360, 440),
        progressBarHeight = size(24, 28), spinner = size(40), spinnerRing = size(5),
        dialogWidth = size(560, 680), dialogMinWidth = size(360), scrollBarWidth = size(12, 14),
        photoViewSwitchContentWidth = size(1048, 1192), bigStepWidth = size(88, 104), bigStepMinHeight = size(160),
        narrowStepWidth = size(128, 160), narrowStepHeight = size(44, 52), detailsPanelWidth = size(280, 320),
        reasonLineHeight = size(24, 30), messageRoom = size(68, 76),
        photoMessageBoxMaxWidth = size(560), detailsColumnMinWidth = size(240, 300), photoAreaMinHeight = size(112), photoMessageBoxRoomyArea = size(160),
        fullWindowStripWidth = size(120, 136),
        fullWindowStripTop = size(76, 84), fullWindowStepWidth = size(88, 104), fullWindowStepHeight = size(160, 184),
        leftOutSwitchContentWidth = size(1028, 1186), leftOutListWidth = size(624, 740),
        leftOutPictureMinWidth = size(320, 360), settingsCardMinWidth = size(200), settingsCardMaxWidth = size(280),
        settingsCardMinHeight = size(64), progressPanelMaxWidthFullWindow = size(720), albumRowMinHeight = size(56),
    )
}

/** The spacing scale (style guide 5.1). The same in every combination. */
data class PhotopherSpacing(val s1: Dp, val s2: Dp, val s3: Dp, val s4: Dp, val s5: Dp, val s6: Dp, val s7: Dp) {
    companion object {
        internal val STANDARD = PhotopherSpacing(4.dp, 8.dp, 12.dp, 16.dp, 24.dp, 32.dp, 48.dp)
    }
}

/**
 * Corner radii and edge widths (style guide 5.3 and 7). High contrast makes the dividers and the empty-state
 * block's edge thicker and draws greyed-out edges dashed.
 */
data class PhotopherShapes(
    val dialog: Dp, val card: Dp, val control: Dp, val small: Dp,
    val controlEdge: Dp, val dividerWidth: Dp, val leftBar: Dp, val focusRing: Dp, val focusGap: Dp,
    val cautionActiveEdge: Dp, val emptyStateEdge: Dp,
    val disabledEdgeDashed: Boolean,
)

internal fun photopherShapes(highContrast: Boolean) = PhotopherShapes(
    dialog = 12.dp, card = 8.dp, control = 6.dp, small = 4.dp,
    controlEdge = 2.dp, dividerWidth = if (highContrast) 2.dp else 1.dp, leftBar = 6.dp,
    focusRing = 3.dp, focusGap = 2.dp, cautionActiveEdge = 3.dp,
    emptyStateEdge = if (highContrast) 2.dp else 0.dp,
    disabledEdgeDashed = highContrast,
)

/**
 * The window sizes. They are written here because literal sizes may live only in the theme and the kit.
 * [opening] is the outer size the window opens at; [smallestContent] is the smallest content area the layout
 * is designed and checked for, and so the smallest the window may be made.
 */
object WindowSizes {
    val opening = DpSize(1280.dp, 800.dp)
    val smallestContent = DpSize(1024.dp, 640.dp)
}
