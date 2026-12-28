package photopher.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A folder's full place on the computer, in Small Muted, as under a name box or in a dialog. A long place breaks
 * after a "\" (or "/") where it must, rather than anywhere in a folder's name.
 */
@Composable
fun PlaceText(place: String, modifier: Modifier = Modifier) {
    KitText(PlaceBreaks.breakable(place), TextKind.SMALL, TextTone.MUTED, userData = true, modifier = modifier)
}

/** Where a place may break across lines. Pure. */
object PlaceBreaks {
    private const val BREAK_OPPORTUNITY = '\u200B'

    /** [place] with an invisible break opportunity after each separator, so lines break there first. */
    fun breakable(place: String): String = buildString(place.length + place.length / 8) {
        for (c in place) {
            append(c)
            if (c == '\\' || c == '/') append(BREAK_OPPORTUNITY)
        }
    }
}
