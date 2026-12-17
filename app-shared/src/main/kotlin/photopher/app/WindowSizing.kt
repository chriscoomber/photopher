package photopher.app

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import photopher.ui.theme.WindowSizes
import photopher.core.ports.TargetSize
import java.awt.Dimension
import kotlin.math.ceil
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

    /**
     * The size the photo view decodes pictures to: big enough to fill the largest of [screens] in real pixels
     * (logical size times display scale), so a picture is never decoded again when the window is resized or
     * moved, and never shown blurred on a scaled display. Bigger pictures are scaled down when drawn. With no
     * screen known (no display), an ordinary full HD screen.
     */
    fun pictureTarget(screens: List<ScreenSize>): TargetSize.FitWithin {
        val pixels = screens.map { ceil(it.width * it.scale).toInt() to ceil(it.height * it.scale).toInt() }
        val largest = pixels.maxByOrNull { (width, height) -> width.toLong() * height } ?: (FULL_HD_WIDTH to FULL_HD_HEIGHT)
        return TargetSize.FitWithin(largest.first, largest.second)
    }

    private const val FULL_HD_WIDTH = 1920
    private const val FULL_HD_HEIGHT = 1080
}

/** One screen's size in logical pixels and its display scale (1.5 at 150 %). */
data class ScreenSize(val width: Int, val height: Int, val scale: Double)

