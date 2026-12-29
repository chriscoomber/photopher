package photopher.ui.kit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import photopher.ui.theme.Theme
import photopher.ui.theme.tabular

/** The type steps a screen can ask for by name. */
enum class TextKind { DISPLAY, TITLE, HEADING, TILE_NAME, BODY, BODY_SEMIBOLD, LABEL, SMALL, SMALL_SEMIBOLD }

/** The colour role of some text: normal, secondary, on a chosen (highlighted) fill, or on the yellow of a warning. */
enum class TextTone { NORMAL, MUTED, ON_CHOSEN, ON_WARNING }

/**
 * Semantics properties that only the UI tests read: whether a text is the user's own data (a folder name or a
 * path, which the pseudo-language leaves alone), and whether its layout overflowed its box (was cut off).
 */
object KitSemantics {
    /** True on a text node showing the user's own data. */
    val UserData = SemanticsPropertyKey<Boolean>("UserData")

    /** True on a text node whose text did not fit and was visually cut. */
    val TextOverflowed = SemanticsPropertyKey<Boolean>("TextOverflowed")
}

/**
 * Text in one of the theme's type steps and colour roles. [tabularDigits] gives equal-width numbers.
 * [userData] marks text the user chose (folder names, paths): the pseudo-language test skips it.
 */
@Composable
fun KitText(
    text: String,
    kind: TextKind,
    tone: TextTone = TextTone.NORMAL,
    align: TextAlign = TextAlign.Unspecified,
    tabularDigits: Boolean = false,
    userData: Boolean = false,
    modifier: Modifier = Modifier,
) = KitText(AnnotatedString(text), kind, tone, align, tabularDigits, userData, modifier)

/** As the plain-string form, for text with parts in another style (the span styles come from the theme). */
@Composable
fun KitText(
    text: AnnotatedString,
    kind: TextKind,
    tone: TextTone = TextTone.NORMAL,
    align: TextAlign = TextAlign.Unspecified,
    tabularDigits: Boolean = false,
    userData: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = Theme.colors
    val color = when (tone) {
        TextTone.NORMAL -> colors.text
        TextTone.MUTED -> colors.mutedText
        TextTone.ON_CHOSEN -> colors.onChosen
        TextTone.ON_WARNING -> colors.onWarning
    }
    val base = styleOf(kind)
    ThemedText(text, if (tabularDigits) tabular(base) else base, color, align, userData, modifier)
}

/**
 * The heading over a level's photos, with room above it, and under it a line saying why the photos are there
 * ([reason], for loose photos) when there is one.
 */
@Composable
fun SectionHeading(text: String, reason: String?, modifier: Modifier = Modifier) {
    // The grid's gap gives the 8 below and part of the 24 above.
    Column(modifier.padding(top = Theme.spacing.s4)) {
        KitText(text, TextKind.HEADING)
        if (reason != null) KitText(reason, TextKind.BODY, TextTone.MUTED)
    }
}

/** The theme's style for [kind]. */
@Composable
internal fun styleOf(kind: TextKind): TextStyle {
    val type = Theme.type
    return when (kind) {
        TextKind.DISPLAY -> type.display
        TextKind.TITLE -> type.title
        TextKind.HEADING -> type.heading
        TextKind.TILE_NAME -> type.tileName
        TextKind.BODY -> type.body
        TextKind.BODY_SEMIBOLD -> type.bodySemibold
        TextKind.LABEL -> type.label
        TextKind.SMALL -> type.small
        TextKind.SMALL_SEMIBOLD -> type.smallSemibold
    }
}

/** The one place text is drawn: it also records, for the UI tests, whether the layout overflowed. */
@Composable
internal fun ThemedText(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    align: TextAlign = TextAlign.Unspecified,
    userData: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var overflowed by remember { mutableStateOf(false) }
    BasicText(
        text = text,
        style = style.copy(color = color, textAlign = align),
        onTextLayout = { overflowed = it.hasVisualOverflow },
        modifier = modifier.semantics {
            this[KitSemantics.TextOverflowed] = overflowed
            if (userData) this[KitSemantics.UserData] = true
        },
    )
}
