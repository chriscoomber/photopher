package photopher.ui

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import org.junit.jupiter.api.Tag
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.util.Locale
import javax.imageio.ImageIO
import kotlin.math.roundToInt
import kotlin.test.Test

/**
 * Draws screen states for someone to look at: one PNG per state, with the four appearance combinations side by side
 * (normal and larger text above, high contrast and both below), each from a 1024 x 640 window. It checks nothing, so
 * `check` leaves it out. Run it with
 *
 *     ./gradlew :ui:screenSheets -Pstates="empty album,adding a photo"
 *
 * which draws every state whose name has one of these parts in it, whatever the capitals; without `-Pstates` it draws them
 * all. The pictures go to `ui/build/screen-sheets`, emptied first.
 *
 * To add a state, add it to [fitCases]: its layout is then checked too. Previews are placeholders here, not photos.
 */
@Tag("screen-sheets")
@OptIn(ExperimentalTestApi::class)
class ScreenSheets {
    @Test
    fun `draws the states asked for`() {
        val folder = File(checkNotNull(System.getProperty("photopher.sheets")) { "run this with the screenSheets task" })
        val cases = chosen(System.getProperty("photopher.states").orEmpty())
        folder.deleteRecursively()
        folder.mkdirs()
        val locale = Locale.getDefault()
        Locale.setDefault(Locale.UK)
        try {
            for (case in cases) {
                val fileName = case.toString().replace(Regex("[^A-Za-z0-9]+"), "-") + ".png"
                ImageIO.write(sheetOf(case), "png", folder.resolve(fileName))
            }
        } finally {
            Locale.setDefault(locale)
        }
    }

    /** The states with one of the comma-separated [parts] in their name, or all when there are none. A part nothing has is a mistake. */
    private fun chosen(parts: String): List<FitCase> {
        val wanted = parts.split(',').map(String::trim).filter(String::isNotEmpty)
        val unknown = wanted.filter { part -> fitCases.none { it.toString().contains(part, ignoreCase = true) } }
        require(unknown.isEmpty()) { "no state is called $unknown. The states are:\n${fitCases.joinToString("\n")}" }
        return fitCases.filter { case -> wanted.isEmpty() || wanted.any { case.toString().contains(it, ignoreCase = true) } }
    }

    private fun sheetOf(case: FitCase): BufferedImage {
        val width = (FIT_WIDTH * SCALE).roundToInt()
        val height = (FIT_HEIGHT * SCALE).roundToInt()
        val sheet = BufferedImage(2 * width + GAP, 2 * height + GAP, BufferedImage.TYPE_INT_RGB)
        val canvas = sheet.createGraphics()
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        canvas.color = Color.MAGENTA
        canvas.fillRect(0, 0, sheet.width, sheet.height)
        appearanceCombinations.forEachIndexed { index, (_, appearance) ->
            runDesktopComposeUiTest(FIT_WIDTH, FIT_HEIGHT) {
                putOnScreen(case, appearance)
                val picture = onRoot().captureToImage().toAwtImage()
                canvas.drawImage(picture, (index % 2) * (width + GAP), (index / 2) * (height + GAP), width, height, null)
            }
        }
        canvas.dispose()
        return sheet
    }

    private companion object {
        /** Small enough for a whole sheet to be looked at in one go, and still easy to read. */
        const val SCALE = 0.75
        const val GAP = 10
    }
}
