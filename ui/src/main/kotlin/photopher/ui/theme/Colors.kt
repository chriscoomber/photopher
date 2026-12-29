package photopher.ui.theme

import androidx.compose.ui.graphics.Color

/** Which way a [TintGradient] runs. */
enum class TintDirection { TOP_TO_BOTTOM, TOP_LEFT_TO_BOTTOM_RIGHT }

/** A background that blends from [start] to [end]. A flat colour has the same colour at both ends. */
data class TintGradient(val start: Color, val end: Color, val direction: TintDirection) {
    companion object {
        /** A tint of one colour. */
        fun flat(color: Color) = TintGradient(color, color, TintDirection.TOP_TO_BOTTOM)
    }
}

/**
 * Every colour role of the visual style guide (sections 2 and 3), in one of two palettes: normal and high
 * contrast. A colour the design gives as "none" is [Color.Transparent], and the kit draws no edge for it.
 * Widths and dashes belong to [PhotopherShapes], not to a colour.
 */
@Suppress("LongParameterList")
data class PhotopherColors(
    val background: Color, val surface: Color, val text: Color, val mutedText: Color,
    val accent: Color, val accentHover: Color, val accentPressed: Color,
    val primaryFill: Color, val primaryEdge: Color, val primaryText: Color,
    val primaryHoverFill: Color, val primaryHoverEdge: Color, val primaryHoverText: Color,
    val primaryPressedFill: Color, val primaryPressedEdge: Color, val primaryPressedText: Color,
    val chosen: Color, val chosenEdge: Color, val onChosen: Color,
    val hover: Color, val hoverEdge: Color, val hoverText: Color,
    val pressed: Color, val pressedEdge: Color, val pressedText: Color,
    val border: Color, val edge: Color, val borderOnTint: Color,
    val warningFill: Color, val warningEdge: Color, val onWarning: Color,
    /** The warning triangle on a [chosen] or [pressed] fill, where high contrast's yellow could not be seen. */
    val warningOnChosen: Color,
    val error: Color, val errorFill: Color, val errorPressed: Color, val onErrorPressed: Color,
    val selection: Color, val selectionInner: Color,
    val disabledFill: Color, val disabledText: Color, val disabledEdge: Color,
    val ink: Color, val onInk: Color, val inkMuted: Color, val inkHover: Color, val inkLine: Color, val inkDisabledText: Color,
    val tickBoxFill: Color, val tickBoxEdge: Color,
    val tickedFill: Color, val tickedEdge: Color, val tickMark: Color,
    val focusRing: Color, val focusRingOnInk: Color,
    val previewNotReadyFill: Color, val previewNotReadyEdge: Color,
    val cantReachChipFill: Color, val cantReachChipText: Color,
    val cautionHoverFill: Color, val cautionPressedFill: Color, val cautionPressedText: Color,
    val onInkMainFill: Color, val onInkMainEdge: Color, val onInkMainText: Color,
    val onInkMainHoverFill: Color, val onInkMainHoverText: Color,
    val inkHoverEdge: Color,
    val countChipFill: Color, val countChipText: Color,
    val selectionBarSearchFill: Color, val selectionBarSearchText: Color,
    val selectionBarSearchHint: Color, val selectionBarSearchEdge: Color,
    val yellowNoteButtonFill: Color, val yellowNoteButtonEdge: Color, val yellowNoteButtonText: Color,
    val yellowNoteButtonHoverFill: Color, val yellowNoteButtonHoverText: Color,
    val yellowNoteIcon: Color,
    val smallSpinnerOnInkTrack: Color, val smallSpinnerOnInkArc: Color,
    val hoverTextFill: Color, val hoverTextText: Color, val hoverTextOutline: Color,
    val messageBarEdge: Color, val messageBarOutline: Color, val messageBoxEdge: Color,
    /** The line round the edge of a control over a photo, where high contrast's white edge could vanish on a white one. */
    val overPhotoOutline: Color,
    /** The edge round a dialog: none where its shadow sets it apart, white in high contrast (which has no shadows). */
    val dialogEdge: Color,
    /** The strength (alpha) of a photo faded under a [background] overlay. */
    val fadedPhotoStrength: Float,
    val veil: Color, val scrim: Color,
    val aside: Color, val stage: Color,
    val sideBarTint: TintGradient, val glow: TintGradient,
)

private fun rgb(value: Long) = Color(0xFF000000L or value)

internal fun normalColors(): PhotopherColors {
    val background = rgb(0xF4F5F7)
    val surface = rgb(0xFFFFFF)
    val text = rgb(0x1A1D21)
    val accent = rgb(0x1A56B8)
    val accentHover = rgb(0x164A9E)
    val accentPressed = rgb(0x123D82)
    val white = rgb(0xFFFFFF)
    val border = rgb(0x7A828C)
    val hover = rgb(0xE8EEF7)
    val warningEdge = rgb(0x8A6100)
    val error = rgb(0xB42318)
    val errorFill = rgb(0xFDECEA)
    val errorPressed = rgb(0xF9D3CF)
    val disabledFill = rgb(0xECEEF1)
    val ink = rgb(0x1F2733)
    val inkHover = rgb(0x36404D)
    val inkLine = rgb(0x747E8A)
    val mutedText = rgb(0x50565E)
    return PhotopherColors(
        background = background, surface = surface, text = text, mutedText = mutedText,
        accent = accent, accentHover = accentHover, accentPressed = accentPressed,
        primaryFill = accent, primaryEdge = accent, primaryText = white,
        primaryHoverFill = accentHover, primaryHoverEdge = accentHover, primaryHoverText = white,
        primaryPressedFill = accentPressed, primaryPressedEdge = accentPressed, primaryPressedText = white,
        chosen = rgb(0xDCE8FB), chosenEdge = accent, onChosen = text,
        hover = hover, hoverEdge = text, hoverText = text,
        pressed = rgb(0xD5DFEE), pressedEdge = text, pressedText = text,
        border = border, edge = rgb(0xC3C8CF), borderOnTint = rgb(0x6E7480),
        warningFill = rgb(0xFFF3C4), warningEdge = warningEdge, onWarning = text, warningOnChosen = warningEdge,
        error = error, errorFill = errorFill, errorPressed = errorPressed, onErrorPressed = error,
        selection = accent, selectionInner = white,
        disabledFill = disabledFill, disabledText = rgb(0x646B73), disabledEdge = rgb(0xC4C9CF),
        ink = ink, onInk = white, inkMuted = rgb(0xC9D1DB), inkHover = inkHover, inkLine = inkLine,
        inkDisabledText = rgb(0xA9B2BD),
        tickBoxFill = surface, tickBoxEdge = text,
        tickedFill = accent, tickedEdge = accent, tickMark = white,
        focusRing = text, focusRingOnInk = white,
        previewNotReadyFill = disabledFill, previewNotReadyEdge = Color.Transparent,
        cantReachChipFill = white, cantReachChipText = text,
        cautionHoverFill = errorFill, cautionPressedFill = errorPressed, cautionPressedText = error,
        onInkMainFill = white, onInkMainEdge = white, onInkMainText = ink,
        onInkMainHoverFill = inkHover, onInkMainHoverText = white,
        inkHoverEdge = white,
        countChipFill = white, countChipText = ink,
        selectionBarSearchFill = surface, selectionBarSearchText = text,
        selectionBarSearchHint = mutedText, selectionBarSearchEdge = white,
        yellowNoteButtonFill = surface, yellowNoteButtonEdge = border, yellowNoteButtonText = text,
        yellowNoteButtonHoverFill = hover, yellowNoteButtonHoverText = text,
        yellowNoteIcon = warningEdge,
        smallSpinnerOnInkTrack = inkLine, smallSpinnerOnInkArc = white,
        hoverTextFill = ink, hoverTextText = white, hoverTextOutline = Color.Transparent,
        messageBarEdge = Color.Transparent, messageBarOutline = Color.Transparent, messageBoxEdge = border,
        overPhotoOutline = Color.Transparent,
        dialogEdge = Color.Transparent,
        fadedPhotoStrength = 0.40f,
        veil = background.copy(alpha = 0.60f), scrim = text.copy(alpha = 0.50f),
        aside = rgb(0xE5E8ED), stage = rgb(0x16191D),
        sideBarTint = TintGradient(rgb(0xECEFFC), rgb(0xE4DDF7), TintDirection.TOP_TO_BOTTOM),
        glow = TintGradient(rgb(0xD3E1FB), rgb(0xE1D5F7), TintDirection.TOP_LEFT_TO_BOTTOM_RIGHT),
    )
}

internal fun highContrastColors(): PhotopherColors {
    val black = rgb(0x000000)
    val white = rgb(0xFFFFFF)
    val cyan = rgb(0x3FF0FF)
    val grey = rgb(0xA6A6A6)
    val lightGrey = rgb(0xD9D9D9)
    val salmon = rgb(0xFF7B7B)
    val yellow = rgb(0xFFE600)
    return PhotopherColors(
        background = black, surface = black, text = white, mutedText = lightGrey,
        accent = cyan, accentHover = cyan, accentPressed = cyan,
        primaryFill = white, primaryEdge = white, primaryText = black,
        primaryHoverFill = cyan, primaryHoverEdge = cyan, primaryHoverText = black,
        primaryPressedFill = cyan, primaryPressedEdge = cyan, primaryPressedText = black,
        chosen = cyan, chosenEdge = cyan, onChosen = black,
        hover = black, hoverEdge = cyan, hoverText = cyan,
        pressed = cyan, pressedEdge = cyan, pressedText = black,
        border = white, edge = white, borderOnTint = white,
        warningFill = yellow, warningEdge = yellow, onWarning = black, warningOnChosen = black,
        error = salmon, errorFill = black, errorPressed = salmon, onErrorPressed = black,
        selection = cyan, selectionInner = black,
        disabledFill = black, disabledText = grey, disabledEdge = grey,
        ink = white, onInk = black, inkMuted = black, inkHover = cyan, inkLine = black,
        inkDisabledText = rgb(0x595959),
        tickBoxFill = black, tickBoxEdge = white,
        tickedFill = cyan, tickedEdge = black, tickMark = black,
        focusRing = rgb(0xFF7BFF), focusRingOnInk = black,
        previewNotReadyFill = black, previewNotReadyEdge = grey,
        cantReachChipFill = white, cantReachChipText = black,
        cautionHoverFill = black, cautionPressedFill = salmon, cautionPressedText = black,
        onInkMainFill = black, onInkMainEdge = black, onInkMainText = white,
        onInkMainHoverFill = cyan, onInkMainHoverText = black,
        inkHoverEdge = black,
        countChipFill = black, countChipText = white,
        selectionBarSearchFill = black, selectionBarSearchText = white,
        selectionBarSearchHint = lightGrey, selectionBarSearchEdge = black,
        yellowNoteButtonFill = black, yellowNoteButtonEdge = black, yellowNoteButtonText = white,
        yellowNoteButtonHoverFill = cyan, yellowNoteButtonHoverText = black,
        yellowNoteIcon = black,
        smallSpinnerOnInkTrack = grey, smallSpinnerOnInkArc = black,
        hoverTextFill = white, hoverTextText = black, hoverTextOutline = black,
        messageBarEdge = white, messageBarOutline = black, messageBoxEdge = white,
        overPhotoOutline = black,
        dialogEdge = white,
        fadedPhotoStrength = 0.35f,
        veil = black.copy(alpha = 0.60f), scrim = black.copy(alpha = 0.75f),
        aside = black, stage = black,
        sideBarTint = TintGradient.flat(black), glow = TintGradient.flat(black),
    )
}
