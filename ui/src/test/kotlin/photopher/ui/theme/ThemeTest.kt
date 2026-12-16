package photopher.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.isSpecified
import photopher.core.appearance.Appearance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ThemeTest {
    private val normal = Appearance(highContrast = false, largerText = false, fewerAnimations = false)
    private val larger = normal.copy(largerText = true)
    private val contrast = normal.copy(highContrast = true)
    private val both = Appearance(highContrast = true, largerText = true, fewerAnimations = false)
    private val everyCombination = listOf(normal, larger, contrast, both)

    private fun rgb(value: Long) = Color(0xFF000000L or value)

    /** A number token of any kind (Dp, a plain number or a flag) as a double, so the test does not depend on the exact type. */
    private fun number(token: Any?): Double = when (token) {
        is Dp -> token.value.toDouble()
        is Number -> token.toDouble()
        is Boolean -> if (token) 1.0 else 0.0
        else -> error("Not a number token: $token")
    }

    private class ColourToken(val name: String, val of: (PhotopherColors) -> Color, val normal: Color?, val high: Color?)

    private fun c(name: String, of: (PhotopherColors) -> Color, normal: Long?, high: Long?) =
        ColourToken(name, of, normal?.let { rgb(it) }, high?.let { rgb(it) })

    // The palette of the design, both columns. Tokens that the design defines as another token
    // are written out in their final value.
    private val palette = listOf(
        c("background", { it.background }, 0xF4F5F7, 0x000000),
        c("surface", { it.surface }, 0xFFFFFF, 0x000000),
        c("text", { it.text }, 0x1A1D21, 0xFFFFFF),
        c("mutedText", { it.mutedText }, 0x50565E, 0xD9D9D9),
        c("accent", { it.accent }, 0x1A56B8, 0x3FF0FF),
        c("accentHover", { it.accentHover }, 0x164A9E, 0x3FF0FF),
        c("accentPressed", { it.accentPressed }, 0x123D82, 0x3FF0FF),
        c("primaryFill", { it.primaryFill }, 0x1A56B8, 0xFFFFFF),
        c("primaryEdge", { it.primaryEdge }, 0x1A56B8, 0xFFFFFF),
        c("primaryText", { it.primaryText }, 0xFFFFFF, 0x000000),
        c("primaryHoverFill", { it.primaryHoverFill }, 0x164A9E, 0x3FF0FF),
        c("primaryHoverEdge", { it.primaryHoverEdge }, 0x164A9E, 0x3FF0FF),
        c("primaryHoverText", { it.primaryHoverText }, 0xFFFFFF, 0x000000),
        c("primaryPressedFill", { it.primaryPressedFill }, 0x123D82, 0x3FF0FF),
        c("primaryPressedEdge", { it.primaryPressedEdge }, 0x123D82, 0x3FF0FF),
        c("primaryPressedText", { it.primaryPressedText }, 0xFFFFFF, 0x000000),
        c("chosen", { it.chosen }, 0xDCE8FB, 0x3FF0FF),
        c("chosenEdge", { it.chosenEdge }, 0x1A56B8, 0x3FF0FF),
        c("onChosen", { it.onChosen }, 0x1A1D21, 0x000000),
        c("hover", { it.hover }, 0xE8EEF7, 0x000000),
        c("hoverEdge", { it.hoverEdge }, 0x1A1D21, 0x3FF0FF),
        c("hoverText", { it.hoverText }, 0x1A1D21, 0x3FF0FF),
        c("pressed", { it.pressed }, 0xD5DFEE, 0x3FF0FF),
        c("pressedEdge", { it.pressedEdge }, 0x1A1D21, 0x3FF0FF),
        c("pressedText", { it.pressedText }, 0x1A1D21, 0x000000),
        c("border", { it.border }, 0x7A828C, 0xFFFFFF),
        c("edge", { it.edge }, 0xC3C8CF, 0xFFFFFF),
        c("borderOnTint", { it.borderOnTint }, 0x6E7480, 0xFFFFFF),
        c("warningFill", { it.warningFill }, 0xFFF3C4, 0xFFE600),
        c("warningEdge", { it.warningEdge }, 0x8A6100, 0xFFE600),
        c("onWarning", { it.onWarning }, 0x1A1D21, 0x000000),
        c("error", { it.error }, 0xB42318, 0xFF7B7B),
        c("errorFill", { it.errorFill }, 0xFDECEA, 0x000000),
        c("errorPressed", { it.errorPressed }, 0xF9D3CF, 0xFF7B7B),
        c("onErrorPressed", { it.onErrorPressed }, 0xB42318, 0x000000),
        c("selection", { it.selection }, 0x1A56B8, 0x3FF0FF),
        c("selectionInner", { it.selectionInner }, 0xFFFFFF, 0x000000),
        c("disabledFill", { it.disabledFill }, 0xECEEF1, 0x000000),
        c("disabledText", { it.disabledText }, 0x646B73, 0xA6A6A6),
        c("disabledEdge", { it.disabledEdge }, 0xC4C9CF, 0xA6A6A6),
        c("ink", { it.ink }, 0x1F2733, 0xFFFFFF),
        c("onInk", { it.onInk }, 0xFFFFFF, 0x000000),
        c("inkMuted", { it.inkMuted }, 0xC9D1DB, 0x000000),
        c("inkHover", { it.inkHover }, 0x36404D, 0x3FF0FF),
        c("inkLine", { it.inkLine }, 0x747E8A, 0x000000),
        c("inkDisabledText", { it.inkDisabledText }, 0xA9B2BD, 0x595959),
        c("tickBoxFill", { it.tickBoxFill }, 0xFFFFFF, 0x000000),
        c("tickBoxEdge", { it.tickBoxEdge }, 0x1A1D21, 0xFFFFFF),
        c("tickedFill", { it.tickedFill }, 0x1A56B8, 0x3FF0FF),
        c("tickedEdge", { it.tickedEdge }, 0x1A56B8, 0x000000),
        c("tickMark", { it.tickMark }, 0xFFFFFF, 0x000000),
        c("focusRing", { it.focusRing }, 0x1A1D21, 0xFF7BFF),
        c("focusRingOnInk", { it.focusRingOnInk }, 0xFFFFFF, 0x000000),
        c("previewNotReadyFill", { it.previewNotReadyFill }, 0xECEEF1, 0x000000),
        c("cantReachChipFill", { it.cantReachChipFill }, 0xFFFFFF, 0xFFFFFF),
        c("cantReachChipText", { it.cantReachChipText }, 0x1A1D21, 0x000000),
        c("cautionHoverFill", { it.cautionHoverFill }, 0xFDECEA, 0x000000),
        c("cautionPressedFill", { it.cautionPressedFill }, 0xF9D3CF, 0xFF7B7B),
        c("cautionPressedText", { it.cautionPressedText }, 0xB42318, 0x000000),
        c("onInkMainFill", { it.onInkMainFill }, 0xFFFFFF, 0x000000),
        c("onInkMainEdge", { it.onInkMainEdge }, 0xFFFFFF, 0x000000),
        c("onInkMainText", { it.onInkMainText }, 0x1F2733, 0xFFFFFF),
        c("onInkMainHoverFill", { it.onInkMainHoverFill }, 0x36404D, 0x3FF0FF),
        c("onInkMainHoverText", { it.onInkMainHoverText }, 0xFFFFFF, 0x000000),
        c("inkHoverEdge", { it.inkHoverEdge }, 0xFFFFFF, 0x000000),
        c("countChipFill", { it.countChipFill }, 0xFFFFFF, 0x000000),
        c("countChipText", { it.countChipText }, 0x1F2733, 0xFFFFFF),
        c("selectionBarSearchFill", { it.selectionBarSearchFill }, 0xFFFFFF, 0x000000),
        c("selectionBarSearchText", { it.selectionBarSearchText }, 0x1A1D21, 0xFFFFFF),
        c("selectionBarSearchHint", { it.selectionBarSearchHint }, 0x50565E, 0xD9D9D9),
        c("selectionBarSearchEdge", { it.selectionBarSearchEdge }, 0xFFFFFF, 0x000000),
        c("yellowNoteButtonFill", { it.yellowNoteButtonFill }, 0xFFFFFF, 0x000000),
        c("yellowNoteButtonEdge", { it.yellowNoteButtonEdge }, 0x7A828C, 0x000000),
        c("yellowNoteButtonText", { it.yellowNoteButtonText }, 0x1A1D21, 0xFFFFFF),
        c("yellowNoteButtonHoverFill", { it.yellowNoteButtonHoverFill }, 0xE8EEF7, 0x3FF0FF),
        c("yellowNoteButtonHoverText", { it.yellowNoteButtonHoverText }, 0x1A1D21, 0x000000),
        c("yellowNoteIcon", { it.yellowNoteIcon }, 0x8A6100, 0x000000),
        c("smallSpinnerOnInkTrack", { it.smallSpinnerOnInkTrack }, 0x747E8A, 0xA6A6A6),
        c("smallSpinnerOnInkArc", { it.smallSpinnerOnInkArc }, 0xFFFFFF, 0x000000),
        c("hoverTextFill", { it.hoverTextFill }, 0x1F2733, 0xFFFFFF),
        c("hoverTextText", { it.hoverTextText }, 0xFFFFFF, 0x000000),
        c("aside", { it.aside }, 0xE5E8ED, 0x000000),
        c("stage", { it.stage }, 0x16191D, 0x000000),
    )

    private fun colourOf(appearance: Appearance, token: ColourToken) = token.of(Theme.of(appearance).colors)

    @Test
    fun `every combination is complete`() {
        for (appearance in everyCombination) {
            val values = Theme.of(appearance)
            for (token in palette) {
                assertNotEquals(Color.Unspecified, token.of(values.colors), "colour ${token.name} for $appearance")
            }
            for (tint in listOf(values.colors.sideBarTint, values.colors.glow)) {
                assertNotEquals(Color.Unspecified, tint.start, "tint start for $appearance")
                assertNotEquals(Color.Unspecified, tint.end, "tint end for $appearance")
            }
            assertNotEquals(Color.Unspecified, values.colors.veil)
            assertNotEquals(Color.Unspecified, values.colors.scrim)
            val styles = listOf(
                values.type.display, values.type.title, values.type.heading, values.type.tileName, values.type.body,
                values.type.bodySemibold, values.type.label, values.type.labelDisabled, values.type.small,
                values.type.smallSemibold,
            )
            styles.forEach { style ->
                assertTrue(style.fontSize.isSpecified, "font size for $appearance")
                assertTrue(style.lineHeight.isSpecified, "line height for $appearance")
                assertTrue(style.fontWeight != null, "font weight for $appearance")
            }
            for (size in sizeTokens) {
                assertFalse(number(size.of(values.sizes)).isNaN(), "size ${size.name} for $appearance")
            }
        }
    }

    @Test
    fun `the normal colours are the design's normal palette`() {
        for (token in palette) {
            assertEquals(token.normal, colourOf(normal, token), "colour ${token.name}")
        }
    }

    @Test
    fun `the high contrast colours are the design's high contrast palette`() {
        for (token in palette) {
            assertEquals(token.high, colourOf(contrast, token), "colour ${token.name}")
        }
    }

    @Test
    fun `colours depend only on high contrast`() {
        for (token in palette) {
            assertEquals(colourOf(normal, token), colourOf(larger, token), "normal vs larger text: ${token.name}")
            assertEquals(colourOf(contrast, token), colourOf(both, token), "high contrast vs both: ${token.name}")
        }
    }

    @Test
    fun `the side bar and glow tints blend between their two ends`() {
        val n = Theme.of(normal).colors
        assertEquals(rgb(0xECEFFC), n.sideBarTint.start)
        assertEquals(rgb(0xE4DDF7), n.sideBarTint.end)
        assertEquals(rgb(0xD3E1FB), n.glow.start)
        assertEquals(rgb(0xE1D5F7), n.glow.end)
    }

    @Test
    fun `the tints are flat black in high contrast`() {
        val h = Theme.of(contrast).colors
        listOf(h.sideBarTint, h.glow).forEach {
            assertEquals(rgb(0x000000), it.start)
            assertEquals(rgb(0x000000), it.end)
        }
    }

    @Test
    fun `the veil and the scrim are the background and text at their strengths`() {
        val n = Theme.of(normal).colors
        assertEquals(n.background.copy(alpha = 0.60f), n.veil)
        assertEquals(n.text.copy(alpha = 0.50f), n.scrim)
        val h = Theme.of(contrast).colors
        assertEquals(rgb(0x000000).copy(alpha = 0.60f), h.veil)
        assertEquals(rgb(0x000000).copy(alpha = 0.75f), h.scrim)
    }

    @Test
    fun `the faded photo strength is point four normally and point three five in high contrast`() {
        assertEquals(0.40f, Theme.of(normal).colors.fadedPhotoStrength)
        assertEquals(0.35f, Theme.of(contrast).colors.fadedPhotoStrength)
    }

    private class TypeStep(val name: String, val of: (PhotopherType) -> TextStyle, val size: Float, val line: Float, val weight: Int)

    private val typeSteps = listOf(
        TypeStep("display", { it.display }, 32f, 40f, 600) to TypeStep("display", { it.display }, 40f, 50f, 600),
        TypeStep("title", { it.title }, 24f, 32f, 600) to TypeStep("title", { it.title }, 30f, 40f, 600),
        TypeStep("heading", { it.heading }, 20f, 28f, 600) to TypeStep("heading", { it.heading }, 25f, 34f, 600),
        TypeStep("tileName", { it.tileName }, 18f, 24f, 600) to TypeStep("tileName", { it.tileName }, 22f, 30f, 600),
        TypeStep("body", { it.body }, 16f, 24f, 400) to TypeStep("body", { it.body }, 20f, 30f, 400),
        TypeStep("bodySemibold", { it.bodySemibold }, 16f, 24f, 600) to TypeStep("bodySemibold", { it.bodySemibold }, 20f, 30f, 600),
        TypeStep("label", { it.label }, 16f, 20f, 600) to TypeStep("label", { it.label }, 20f, 26f, 600),
        TypeStep("labelDisabled", { it.labelDisabled }, 16f, 20f, 400) to TypeStep("labelDisabled", { it.labelDisabled }, 20f, 26f, 400),
        TypeStep("small", { it.small }, 14f, 20f, 400) to TypeStep("small", { it.small }, 18f, 26f, 400),
        TypeStep("smallSemibold", { it.smallSemibold }, 14f, 20f, 600) to TypeStep("smallSemibold", { it.smallSemibold }, 18f, 26f, 600),
    )

    private fun checkType(appearance: Appearance, pick: (Pair<TypeStep, TypeStep>) -> TypeStep) {
        val type = Theme.of(appearance).type
        for (pair in typeSteps) {
            val expected = pick(pair)
            val style = expected.of(type)
            assertEquals(expected.size, style.fontSize.value, "font size of ${expected.name}")
            assertEquals(expected.line, style.lineHeight.value, "line height of ${expected.name}")
            assertEquals(expected.weight, style.fontWeight?.weight, "weight of ${expected.name}")
        }
    }

    @Test
    fun `normal text has the design's size, line and weight for every step`() = checkType(normal) { it.first }

    @Test
    fun `larger text multiplies each type step as the style guide's table says`() = checkType(larger) { it.second }

    @Test
    fun `high contrast alone leaves the type steps at normal size`() = checkType(contrast) { it.first }

    @Test
    fun `tabular digits ask for equal-width numbers`() {
        val style = tabular(Theme.of(normal).type.bodySemibold)
        assertEquals("tnum", style.fontFeatureSettings)
    }

    private class SizeToken(val name: String, val of: (PhotopherSizes) -> Any, val normal: Double, val larger: Double)

    private fun s(name: String, of: (PhotopherSizes) -> Any, normal: Int, larger: Int = normal) =
        SizeToken(name, of, normal.toDouble(), larger.toDouble())

    private val sizeTokens = listOf(
        s("minTarget", { it.minTarget }, 44, 52),
        s("buttonPaddingH", { it.buttonPaddingH }, 16, 20),
        s("icon", { it.icon }, 20, 24),
        s("tickBox", { it.tickBox }, 28, 32),
        s("primaryTallHeight", { it.primaryTallHeight }, 56, 64),
        s("welcomeRowMinHeight", { it.welcomeRowMinHeight }, 64),
        s("welcomeColumnWidth", { it.welcomeColumnWidth }, 720),
        s("emptyStateMaxWidth", { it.emptyStateMaxWidth }, 560),
        s("groupTileWidth", { it.groupTileWidth }, 180),
        s("collage", { it.collage }, 160),
        s("collageCell", { it.collageCell }, 79),
        s("collageGap", { it.collageGap }, 2),
        s("photoTile", { it.photoTile }, 120),
        s("sideBarWidth", { it.sideBarWidth }, 232, 272),
        s("topBarMinHeight", { it.topBarMinHeight }, 64, 76),
        s("pathRowMinHeight", { it.pathRowMinHeight }, 56),
        s("textBoxHeight", { it.textBoxHeight }, 44, 52),
        s("searchBoxWidth", { it.searchBoxWidth }, 360, 440),
        s("progressBarHeight", { it.progressBarHeight }, 24, 28),
        s("spinner", { it.spinner }, 40),
        s("spinnerRing", { it.spinnerRing }, 5),
        s("dialogWidth", { it.dialogWidth }, 560, 680),
        s("dialogMinWidth", { it.dialogMinWidth }, 360),
        s("scrollBarWidth", { it.scrollBarWidth }, 12, 14),
        s("photoViewSwitchContentWidth", { it.photoViewSwitchContentWidth }, 1048, 1192),
        s("bigStepWidth", { it.bigStepWidth }, 88, 104),
        s("bigStepMinHeight", { it.bigStepMinHeight }, 160),
        s("narrowStepWidth", { it.narrowStepWidth }, 128, 160),
        s("narrowStepHeight", { it.narrowStepHeight }, 44, 52),
        s("detailsPanelWidth", { it.detailsPanelWidth }, 280, 320),
        s("reasonLineHeight", { it.reasonLineHeight }, 24, 30),
        s("messageRoom", { it.messageRoom }, 68, 76),
        s("fullWindowStripWidth", { it.fullWindowStripWidth }, 120, 136),
        s("fullWindowStripTop", { it.fullWindowStripTop }, 76, 84),
        s("fullWindowStepWidth", { it.fullWindowStepWidth }, 88, 104),
        s("fullWindowStepHeight", { it.fullWindowStepHeight }, 160, 184),
        s("leftOutSwitchContentWidth", { it.leftOutSwitchContentWidth }, 1028, 1186),
        s("leftOutListWidth", { it.leftOutListWidth }, 624, 740),
        s("leftOutPictureMinWidth", { it.leftOutPictureMinWidth }, 320, 360),
        s("settingsCardMinWidth", { it.settingsCardMinWidth }, 200),
        s("settingsCardMaxWidth", { it.settingsCardMaxWidth }, 280),
        s("settingsCardMinHeight", { it.settingsCardMinHeight }, 64),
        s("progressPanelMaxWidthFullWindow", { it.progressPanelMaxWidthFullWindow }, 720),
    )

    @Test
    fun `normal sizes are the design's normal column`() {
        val sizes = Theme.of(normal).sizes
        for (t in sizeTokens) assertEquals(t.normal, number(t.of(sizes)), "size ${t.name}")
    }

    @Test
    fun `larger text changes sizes and leaves spacing alone`() {
        val big = Theme.of(larger)
        for (t in sizeTokens) assertEquals(t.larger, number(t.of(big.sizes)), "larger size ${t.name}")
        val spacing = listOf<(PhotopherSpacing) -> Any>(
            { it.s1 }, { it.s2 }, { it.s3 }, { it.s4 }, { it.s5 }, { it.s6 }, { it.s7 },
        )
        val expected = listOf(4.0, 8.0, 12.0, 16.0, 24.0, 32.0, 48.0)
        for ((i, token) in spacing.withIndex()) {
            assertEquals(expected[i], number(token(big.spacing)), "spacing step ${i + 1} with larger text")
            assertEquals(expected[i], number(token(Theme.of(normal).spacing)), "spacing step ${i + 1}")
        }
    }

    @Test
    fun `high contrast alone leaves the sizes at normal`() {
        val sizes = Theme.of(contrast).sizes
        for (t in sizeTokens) assertEquals(t.normal, number(t.of(sizes)), "size ${t.name}")
    }

    private class ShapeToken(val name: String, val of: (PhotopherShapes) -> Any, val normal: Double, val high: Double)

    private fun shape(name: String, of: (PhotopherShapes) -> Any, normal: Int, high: Int = normal) =
        ShapeToken(name, of, normal.toDouble(), high.toDouble())

    private val shapeTokens = listOf(
        shape("dialog", { it.dialog }, 12),
        shape("card", { it.card }, 8),
        shape("control", { it.control }, 6),
        shape("small", { it.small }, 4),
        shape("controlEdge", { it.controlEdge }, 2),
        shape("dividerWidth", { it.dividerWidth }, 1, 2),
        shape("leftBar", { it.leftBar }, 6),
        shape("focusRing", { it.focusRing }, 3),
        shape("focusGap", { it.focusGap }, 2),
        shape("cautionActiveEdge", { it.cautionActiveEdge }, 3),
        shape("emptyStateEdge", { it.emptyStateEdge }, 0, 2),
        shape("disabledEdgeDashed", { it.disabledEdgeDashed }, 0, 1),
    )

    @Test
    fun `high contrast changes edges and dashing, and nothing else in the shapes`() {
        for (t in shapeTokens) {
            assertEquals(t.normal, number(t.of(Theme.of(normal).shapes)), "normal shape ${t.name}")
            assertEquals(t.high, number(t.of(Theme.of(contrast).shapes)), "high contrast shape ${t.name}")
            assertEquals(t.normal, number(t.of(Theme.of(larger).shapes)), "larger-text shape ${t.name}")
            assertEquals(t.high, number(t.of(Theme.of(both).shapes)), "both shape ${t.name}")
        }
    }

    private class MotionToken(val name: String, val of: (PhotopherMotion) -> Any, val full: Long)

    private val motionTokens = listOf(
        MotionToken("progressBarMillis", { it.progressBarMillis }, 200),
        MotionToken("dialogMillis", { it.dialogMillis }, 120),
        MotionToken("messageMillis", { it.messageMillis }, 150),
        MotionToken("hoverMillis", { it.hoverMillis }, 80),
        MotionToken("slideInMillis", { it.slideInMillis }, 200),
        MotionToken("slideOutMillis", { it.slideOutMillis }, 150),
        MotionToken("slideOutDelayMillis", { it.slideOutDelayMillis }, 300),
    )

    @Test
    fun `animations have the design's durations by default`() {
        val motion = Theme.of(normal).motion
        assertEquals(1000.0, number(motion.spinnerTurnMillis))
        for (t in motionTokens) assertEquals(t.full.toDouble(), number(t.of(motion)), t.name)
    }

    @Test
    fun `fewer animations makes every duration zero except the spinner's`() {
        val motion = Theme.of(normal.copy(fewerAnimations = true)).motion
        assertEquals(1000.0, number(motion.spinnerTurnMillis))
        for (t in motionTokens) assertEquals(0.0, number(t.of(motion)), t.name)
    }

    @Test
    fun `the window opens at 1280 by 800 and never gets smaller than 1024 by 640 of content`() {
        assertEquals(DpSize(Dp(1280f), Dp(800f)), WindowSizes.opening)
        assertEquals(DpSize(Dp(1024f), Dp(640f)), WindowSizes.smallestContent)
    }
}
