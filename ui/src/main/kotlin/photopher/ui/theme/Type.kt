@file:OptIn(ExperimentalTextApi::class)

package photopher.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle

/**
 * The type steps of the visual style guide (section 4). Segoe UI Variable Text where the computer has it,
 * otherwise Segoe UI, in two weights only: regular (400) and semibold (600). Each step has a fixed line height.
 */
data class PhotopherType(
    val display: TextStyle,
    val title: TextStyle,
    val heading: TextStyle,
    val headingDisabled: TextStyle,
    val tileName: TextStyle,
    val body: TextStyle,
    val bodySemibold: TextStyle,
    val label: TextStyle,
    val labelDisabled: TextStyle,
    val small: TextStyle,
    val smallSemibold: TextStyle,
)

/** [style] with equal-width digits, so a changing count does not jiggle the text around it. */
fun tabular(style: TextStyle): TextStyle = style.copy(fontFeatureSettings = "tnum")

private const val PREFERRED_FAMILY = "Segoe UI Variable Text"
private const val FALLBACK_FAMILY = "Segoe UI"

/**
 * Compose's named font family has no fallback list (an unknown name draws in an unrelated default face), so
 * the family is chosen once, by asking the system whether the preferred one exists.
 */
private val photopherFontFamily: FontFamily by lazy {
    val preferredExists = FontMgr.default.matchFamilyStyle(PREFERRED_FAMILY, FontStyle.NORMAL) != null
    FontFamily(if (preferredExists) PREFERRED_FAMILY else FALLBACK_FAMILY)
}

private const val REGULAR = 400
private const val SEMIBOLD = 600

internal fun photopherType(larger: Boolean): PhotopherType {
    fun step(normalSize: Int, normalLine: Int, largerSize: Int, largerLine: Int, weight: Int) = TextStyle(
        fontFamily = photopherFontFamily,
        fontSize = (if (larger) largerSize else normalSize).sp,
        lineHeight = (if (larger) largerLine else normalLine).sp,
        fontWeight = FontWeight(weight),
        // Keep the whole fixed line height: no trimming of the space above the first or below the last line.
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
    return PhotopherType(
        display = step(32, 40, 40, 50, SEMIBOLD),
        title = step(24, 32, 30, 40, SEMIBOLD),
        heading = step(20, 28, 25, 34, SEMIBOLD),
        headingDisabled = step(20, 28, 25, 34, REGULAR),
        tileName = step(18, 24, 22, 30, SEMIBOLD),
        body = step(16, 24, 20, 30, REGULAR),
        bodySemibold = step(16, 24, 20, 30, SEMIBOLD),
        label = step(16, 20, 20, 26, SEMIBOLD),
        labelDisabled = step(16, 20, 20, 26, REGULAR),
        small = step(14, 20, 18, 26, REGULAR),
        smallSemibold = step(14, 20, 18, 26, SEMIBOLD),
    )
}
