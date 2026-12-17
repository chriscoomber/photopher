package photopher.app

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import photopher.ui.theme.WindowSizes
import java.awt.Dimension
import kotlin.math.min

/**
 * Works out the window's opening size and hard minimum from the screen's usable area (the screen less the
 * taskbar). Pure. Sizes are in AWT's logical pixels, which are dp.
 */
object WindowSizing {
    /**
     * The opening size: [WindowSizes.opening], but in a direction where [usable] is smaller, the usable size.
     */
    fun opening(usable: DpSize): DpSize = DpSize(
        min(WindowSizes.opening.width.value, usable.width.value).dp,
        min(WindowSizes.opening.height.value, usable.height.value).dp,
    )

    /**
     * The smallest outer size of the window: the smallest content area ([WindowSizes.smallestContent]) plus the
     * frame's insets (the frame's own width and height, which are known only once the window is showing),
     * clamped to [usable] so the window always fits.
     */
    fun minimum(frameWidth: Int, frameHeight: Int, usable: Dimension): Dimension = Dimension(
        min(WindowSizes.smallestContent.width.value.toInt() + frameWidth, usable.width),
        min(WindowSizes.smallestContent.height.value.toInt() + frameHeight, usable.height),
    )
}
