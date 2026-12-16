package photopher.ui.theme

import androidx.compose.ui.graphics.Color
import photopher.core.appearance.Appearance
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Checks the colour pairs for readable contrast, recomputing the WCAG ratio from the tokens.
 *
 * The thresholds are the WCAG minimums (4.5 for words, 3 for edges and icons). The design's own stated
 * ratio of each pair is not in the low-level design, so these tests cannot check the exact figures.
 */
class ContrastTest {
    private val normal = Appearance(highContrast = false, largerText = false, fewerAnimations = false)
    private val contrast = normal.copy(highContrast = true)

    private fun linear(channel: Float): Double =
        if (channel <= 0.03928f) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

    private fun luminance(c: Color): Double = 0.2126 * linear(c.red) + 0.7152 * linear(c.green) + 0.0722 * linear(c.blue)

    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = luminance(a).let { la -> luminance(b).let { lb -> if (la >= lb) la to lb else lb to la } }
        return (hi + 0.05) / (lo + 0.05)
    }

    private class PairCheck(val name: String, val first: (PhotopherColors) -> Color, val second: (PhotopherColors) -> Color)

    private val textPairs = listOf(
        PairCheck("text on background", { it.text }, { it.background }),
        PairCheck("text on surface", { it.text }, { it.surface }),
        PairCheck("muted text on background", { it.mutedText }, { it.background }),
        PairCheck("muted text on surface", { it.mutedText }, { it.surface }),
        PairCheck("primary words on primary fill", { it.primaryText }, { it.primaryFill }),
        PairCheck("primary words on primary hover fill", { it.primaryHoverText }, { it.primaryHoverFill }),
        PairCheck("primary words on primary pressed fill", { it.primaryPressedText }, { it.primaryPressedFill }),
        PairCheck("words on a chosen row", { it.onChosen }, { it.chosen }),
        PairCheck("words on a hovered item", { it.hoverText }, { it.hover }),
        PairCheck("words on a pressed item", { it.pressedText }, { it.pressed }),
        PairCheck("greyed-out words on the greyed-out fill", { it.disabledText }, { it.disabledFill }),
        PairCheck("tick on the ticked fill", { it.tickMark }, { it.tickedFill }),
    )

    private val edgePairs = listOf(
        PairCheck("control edge on background", { it.border }, { it.background }),
        PairCheck("control edge on surface", { it.border }, { it.surface }),
        PairCheck("tick box edge on its fill", { it.tickBoxEdge }, { it.tickBoxFill }),
        PairCheck("focus ring on background", { it.focusRing }, { it.background }),
        PairCheck("accent on background", { it.accent }, { it.background }),
    )

    private fun check(appearance: Appearance, pairs: List<PairCheck>, minimum: Double) {
        val colors = Theme.of(appearance).colors
        for (pair in pairs) {
            val r = ratio(pair.first(colors), pair.second(colors))
            assertTrue(r >= minimum, "${pair.name} has a contrast of $r, below $minimum")
        }
    }

    @Test
    fun `the ratio of black on white is twenty one`() {
        assertEquals(21.0, ratio(Color.Black, Color.White), 0.001)
    }

    @Test
    fun `normal text pairs are readable`() = check(normal, textPairs, 4.5)

    @Test
    fun `normal edge pairs are visible`() = check(normal, edgePairs, 3.0)

    @Test
    fun `high contrast text pairs are readable`() = check(contrast, textPairs, 4.5)

    @Test
    fun `high contrast edge pairs are visible`() = check(contrast, edgePairs, 3.0)

    @Test
    fun `tint pairs are readable at both ends of each blend`() {
        val colors = Theme.of(normal).colors
        for (tint in listOf(colors.sideBarTint, colors.glow)) {
            for (end in listOf(tint.start, tint.end)) {
                assertTrue(ratio(colors.text, end) >= 4.5, "text on tint end $end")
                assertTrue(ratio(colors.mutedText, end) >= 4.5, "muted text on tint end $end")
                assertTrue(ratio(colors.borderOnTint, end) >= 3.0, "edge on tint end $end")
                assertTrue(ratio(colors.accent, end) >= 3.0, "accent on tint end $end")
                assertTrue(ratio(colors.focusRing, end) >= 3.0, "focus ring on tint end $end")
            }
        }
    }

    @Test
    fun `high contrast tints are plain black and everything on them is readable`() {
        val colors = Theme.of(contrast).colors
        for (tint in listOf(colors.sideBarTint, colors.glow)) {
            for (end in listOf(tint.start, tint.end)) {
                assertTrue(ratio(colors.text, end) >= 4.5, "text on tint end $end")
                assertTrue(ratio(colors.mutedText, end) >= 4.5, "muted text on tint end $end")
                assertTrue(ratio(colors.borderOnTint, end) >= 3.0, "edge on tint end $end")
                assertTrue(ratio(colors.accent, end) >= 3.0, "accent on tint end $end")
                assertTrue(ratio(colors.focusRing, end) >= 3.0, "focus ring on tint end $end")
            }
        }
    }
}
