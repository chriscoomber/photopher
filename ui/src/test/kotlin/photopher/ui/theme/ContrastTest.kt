package photopher.ui.theme

import androidx.compose.ui.graphics.Color
import photopher.core.appearance.Appearance
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Recomputes the WCAG contrast ratio of each colour pair from the theme's tokens and checks it against the
 * ratio the design states for that pair. A pair is written foreground first, then background.
 *
 * If a ratio is missed, the token or the stated figure is wrong. The figures here are not to be changed to
 * fit the tokens.
 */
class ContrastTest {
    private val normal = Appearance(highContrast = false, largerText = false, fewerAnimations = false)
    private val contrast = normal.copy(highContrast = true)

    /** How far a recomputed ratio may be from the stated one (the design states two decimals). */
    private val tolerance = 0.01

    private fun linear(channel: Float): Double =
        if (channel <= 0.03928f) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

    private fun luminance(c: Color): Double = 0.2126 * linear(c.red) + 0.7152 * linear(c.green) + 0.0722 * linear(c.blue)

    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = luminance(a).let { la -> luminance(b).let { lb -> if (la >= lb) la to lb else lb to la } }
        return (hi + 0.05) / (lo + 0.05)
    }

    private class ColourPair(
        val name: String,
        val foreground: (PhotopherColors) -> Color,
        val background: (PhotopherColors) -> Color,
        val stated: Double,
    )

    private fun p(name: String, foreground: (PhotopherColors) -> Color, background: (PhotopherColors) -> Color, stated: Double) =
        ColourPair(name, foreground, background, stated)

    private val normalTextPairs = listOf(
        p("text / surface", { it.text }, { it.surface }, 16.91),
        p("text / background", { it.text }, { it.background }, 15.50),
        p("text / chosen", { it.text }, { it.chosen }, 13.67),
        p("text / hover", { it.text }, { it.hover }, 14.50),
        p("text / pressed", { it.text }, { it.pressed }, 12.57),
        p("text / warningFill", { it.text }, { it.warningFill }, 15.19),
        p("text / errorFill", { it.text }, { it.errorFill }, 14.78),
        p("mutedText / surface", { it.mutedText }, { it.surface }, 7.41),
        p("mutedText / background", { it.mutedText }, { it.background }, 6.79),
        p("mutedText / warningFill", { it.mutedText }, { it.warningFill }, 6.65),
        p("primaryText / primaryFill", { it.primaryText }, { it.primaryFill }, 6.84),
        p("primaryHoverText / primaryHoverFill", { it.primaryHoverText }, { it.primaryHoverFill }, 8.37),
        p("primaryPressedText / primaryPressedFill", { it.primaryPressedText }, { it.primaryPressedFill }, 10.41),
        p("accent / surface", { it.accent }, { it.surface }, 6.84),
        p("error / surface", { it.error }, { it.surface }, 6.57),
        p("error / errorFill", { it.error }, { it.errorFill }, 5.74),
        p("error / errorPressed", { it.error }, { it.errorPressed }, 4.77),
        p("disabledText / disabledFill", { it.disabledText }, { it.disabledFill }, 4.64),
        p("disabledText / surface", { it.disabledText }, { it.surface }, 5.39),
        p("onInk / ink", { it.onInk }, { it.ink }, 15.04),
        p("onInkMainText / onInkMainFill", { it.onInkMainText }, { it.onInkMainFill }, 15.04),
        p("inkMuted / ink", { it.inkMuted }, { it.ink }, 9.75),
        p("onInkMainHoverText / onInkMainHoverFill", { it.onInkMainHoverText }, { it.onInkMainHoverFill }, 10.51),
        p("text / aside", { it.text }, { it.aside }, 13.76),
        p("mutedText / aside", { it.mutedText }, { it.aside }, 6.03),
        p("inkDisabledText / ink", { it.inkDisabledText }, { it.ink }, 7.01),
    )

    private val normalEdgePairs = listOf(
        p("border / surface", { it.border }, { it.surface }, 3.88),
        p("border / background", { it.border }, { it.background }, 3.56),
        p("chosenEdge / chosen", { it.chosenEdge }, { it.chosen }, 5.53),
        p("selection / background", { it.selection }, { it.background }, 6.27),
        p("selection / surface", { it.selection }, { it.surface }, 6.84),
        p("warningEdge / warningFill", { it.warningEdge }, { it.warningFill }, 4.97),
        p("warningEdge / surface", { it.warningEdge }, { it.surface }, 5.54),
        p("error / background", { it.error }, { it.background }, 6.02),
        p("focusRing / surface", { it.focusRing }, { it.surface }, 16.91),
        p("focusRing / background", { it.focusRing }, { it.background }, 15.50),
        p("focusRingOnInk / ink", { it.focusRingOnInk }, { it.ink }, 15.04),
        p("inkLine / ink", { it.inkLine }, { it.ink }, 3.64),
        p("border / aside", { it.border }, { it.aside }, 3.16),
        p("warningEdge / background", { it.warningEdge }, { it.background }, 5.07),
        p("warningEdge / chosen", { it.warningEdge }, { it.chosen }, 4.47),
        p("warningEdge / hover", { it.warningEdge }, { it.hover }, 4.74),
        p("warningEdge / pressed", { it.warningEdge }, { it.pressed }, 4.12),
    )

    private class TintRow(val name: String, val foreground: (PhotopherColors) -> Color, val sideBar: Double, val glow: Double)

    private val tintRows = listOf(
        TintRow("text", { it.text }, 12.87, 12.13),
        TintRow("mutedText", { it.mutedText }, 5.64, 5.31),
        TintRow("borderOnTint", { it.borderOnTint }, 3.57, 3.36),
        TintRow("accent", { it.accent }, 5.21, 4.91),
        TintRow("focusRing", { it.focusRing }, 12.87, 12.13),
    )

    private val highContrastPairs = listOf(
        p("text / background", { it.text }, { it.background }, 21.00),
        p("primaryText / primaryFill", { it.primaryText }, { it.primaryFill }, 21.00),
        p("mutedText / background", { it.mutedText }, { it.background }, 14.87),
        p("onChosen / chosen", { it.onChosen }, { it.chosen }, 15.11),
        p("accent / background", { it.accent }, { it.background }, 15.11),
        p("onWarning / warningFill", { it.onWarning }, { it.warningFill }, 16.57),
        p("warningEdge / background", { it.warningEdge }, { it.background }, 16.57),
        p("warningOnChosen / chosen", { it.warningOnChosen }, { it.chosen }, 15.11),
        p("warningOnChosen / pressed", { it.warningOnChosen }, { it.pressed }, 15.11),
        p("error / background", { it.error }, { it.background }, 8.37),
        p("cautionPressedText / cautionPressedFill", { it.cautionPressedText }, { it.cautionPressedFill }, 8.37),
        p("disabledText / disabledFill", { it.disabledText }, { it.disabledFill }, 8.62),
        p("inkDisabledText / ink", { it.inkDisabledText }, { it.ink }, 7.00),
        p("focusRing / background", { it.focusRing }, { it.background }, 9.52),
    )

    private fun check(appearance: Appearance, pairs: List<ColourPair>) {
        val colors = Theme.of(appearance).colors
        for (pair in pairs) {
            val actual = ratio(pair.foreground(colors), pair.background(colors))
            assertEquals(pair.stated, actual, tolerance, "${pair.name}: recomputed $actual")
        }
    }

    /** The lower of the ratios against the two ends of [tint]: the worse end of the blend. */
    private fun worseEnd(foreground: Color, tint: TintGradient): Double =
        minOf(ratio(foreground, tint.start), ratio(foreground, tint.end))

    @Test
    fun `the ratio of black on white is twenty one`() {
        assertEquals(21.0, ratio(Color.Black, Color.White), 0.001)
    }

    @Test
    fun `normal text pairs meet their stated ratios`(): Unit = check(normal, normalTextPairs)

    @Test
    fun `normal edge pairs meet their stated ratios`(): Unit = check(normal, normalEdgePairs)

    @Test
    fun `tint pairs meet their stated ratios at the worse end of each blend`() {
        val colors = Theme.of(normal).colors
        for (row in tintRows) {
            val foreground = row.foreground(colors)
            assertEquals(row.sideBar, worseEnd(foreground, colors.sideBarTint), tolerance, "${row.name} on the side bar tint")
            assertEquals(row.glow, worseEnd(foreground, colors.glow), tolerance, "${row.name} on the glow")
        }
    }

    @Test
    fun `high contrast pairs meet their stated ratios`(): Unit = check(contrast, highContrastPairs)
}
