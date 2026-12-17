package photopher.ui.kit

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

/**
 * The photo view's size rules, kept apart from the drawing so they can be tested. All sizes are in the layout's
 * own units, so display scaling moves them with everything else. Pure.
 */
object PhotoViewLayoutRule {
    /** The gap above the photo area, between it and the button row, and above the message room. */
    val gap: Dp = 12.dp

    /** The gap between the button row and the reason line. */
    val reasonGap: Dp = 8.dp

    /** The padding below the message room. */
    val bottomPadding: Dp = 16.dp

    /**
     * True when the narrow layout is used: the content area (measured without any scroll bar, so a scroll bar can
     * never flip it) is narrower than [switchWidth], where the normal layout's photo area would be less than half
     * the content width. Uses widths only, never the photo's shape, so the layout never changes between photos.
     */
    fun isNarrow(contentWidth: Dp, switchWidth: Dp): Boolean = contentWidth < switchWidth

    /**
     * The photo area's height in a [viewport] of that height: what is left once the gap above it, the [buttonRow] at
     * its real height, the [reasonLine], the [messageRoom] (one bar row, or the bar's real height while a taller bar
     * shows) and the gaps between them are kept, so the buttons are always in view; never less than [minimum].
     */
    fun photoAreaHeight(viewport: Dp, buttonRow: Dp, reasonLine: Dp, messageRoom: Dp, minimum: Dp): Dp =
        (viewport - gap - gap - buttonRow - reasonGap - reasonLine - gap - messageRoom - bottomPadding).coerceAtLeast(minimum)

    /** How many columns the details fields go in: two when each column can be at least [columnMinWidth], else one. */
    fun detailsColumns(panelInnerWidth: Dp, columnMinWidth: Dp, columnGap: Dp): Int =
        if (panelInnerWidth >= columnMinWidth * 2 + columnGap) 2 else 1
}
