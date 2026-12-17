package photopher.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One shadow level. High contrast uses [None]. */
sealed interface ShadowSpec {
    /** No shadow is drawn. */
    data object None : ShadowSpec

    /** A soft shadow [offsetY] below the shape, blurred by [blur], in [color]. */
    data class Drop(val offsetY: Dp, val blur: Dp, val color: Color) : ShadowSpec
}

/** The three shadow levels of the style guide (section 6): 1 tiles, 2 the progress panel, 3 the busy sign and dialogs. */
data class PhotopherElevation(val level1: ShadowSpec, val level2: ShadowSpec, val level3: ShadowSpec)

internal fun photopherElevation(highContrast: Boolean, colors: PhotopherColors): PhotopherElevation {
    if (highContrast) return PhotopherElevation(ShadowSpec.None, ShadowSpec.None, ShadowSpec.None)
    fun drop(offsetY: Int, blur: Int, alpha: Float) = ShadowSpec.Drop(offsetY.dp, blur.dp, colors.text.copy(alpha = alpha))
    return PhotopherElevation(drop(1, 2, 0.12f), drop(2, 6, 0.16f), drop(8, 24, 0.24f))
}

/**
 * Animation timings in milliseconds (style guide 9). With fewer animations every duration except the
 * spinner's is 0: the spinner is the only sign that something is running. [slideOutDelayMillis] is a wait before
 * a slide, not motion, so it stays. The progress bar always glides in a straight line.
 */
data class PhotopherMotion(
    val spinnerTurnMillis: Int,
    val progressBarMillis: Int,
    val dialogMillis: Int,
    val messageMillis: Int,
    val hoverMillis: Int,
    val slideInMillis: Int,
    val slideOutMillis: Int,
    val slideOutDelayMillis: Int,
    val slideInEasing: Easing,
    val slideOutEasing: Easing,
)

internal fun photopherMotion(fewerAnimations: Boolean): PhotopherMotion {
    fun ms(full: Int) = if (fewerAnimations) 0 else full
    return PhotopherMotion(
        spinnerTurnMillis = 1000,
        progressBarMillis = ms(200),
        dialogMillis = ms(120),
        messageMillis = ms(150),
        hoverMillis = ms(80),
        slideInMillis = ms(200),
        slideOutMillis = ms(150),
        slideOutDelayMillis = 300,
        slideInEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f),
        slideOutEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f),
    )
}
