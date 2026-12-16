package photopher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import photopher.core.appearance.Appearance

/** Every token group for one combination of the appearance choices. */
data class PhotopherThemeValues(
    val colors: PhotopherColors,
    val type: PhotopherType,
    val sizes: PhotopherSizes,
    val spacing: PhotopherSpacing,
    val shapes: PhotopherShapes,
    val elevation: PhotopherElevation,
    val motion: PhotopherMotion,
)

private val LocalColors = staticCompositionLocalOf<PhotopherColors> { error("PhotopherTheme is missing") }
private val LocalType = staticCompositionLocalOf<PhotopherType> { error("PhotopherTheme is missing") }
private val LocalSizes = staticCompositionLocalOf<PhotopherSizes> { error("PhotopherTheme is missing") }
private val LocalSpacing = staticCompositionLocalOf<PhotopherSpacing> { error("PhotopherTheme is missing") }
private val LocalShapes = staticCompositionLocalOf<PhotopherShapes> { error("PhotopherTheme is missing") }
private val LocalElevation = staticCompositionLocalOf<PhotopherElevation> { error("PhotopherTheme is missing") }
private val LocalMotion = staticCompositionLocalOf<PhotopherMotion> { error("PhotopherTheme is missing") }

/**
 * The design tokens. [of] works out the values for an [Appearance]; inside [PhotopherTheme] the groups are read
 * through the properties. Only kit composables read colours, type and sizes; screens read spacing.
 */
object Theme {
    /**
     * The values for [appearance]: the palette follows high contrast, the type and sizes follow larger
     * text, motion follows fewer animations, and shapes and shadows follow high contrast. Pure.
     */
    fun of(appearance: Appearance): PhotopherThemeValues {
        val colors = if (appearance.highContrast) highContrastColors() else normalColors()
        return PhotopherThemeValues(
            colors = colors,
            type = photopherType(appearance.largerText),
            sizes = photopherSizes(appearance.largerText),
            spacing = PhotopherSpacing.STANDARD,
            shapes = photopherShapes(appearance.highContrast),
            elevation = photopherElevation(appearance.highContrast, colors),
            motion = photopherMotion(appearance.fewerAnimations),
        )
    }

    /** Colours (style guide 2 and 3). */
    val colors: PhotopherColors @Composable get() = LocalColors.current

    /** Type steps (style guide 4). */
    val type: PhotopherType @Composable get() = LocalType.current

    /** Sizes (style guide 5.2). */
    val sizes: PhotopherSizes @Composable get() = LocalSizes.current

    /** Spacing scale (style guide 5.1). */
    val spacing: PhotopherSpacing @Composable get() = LocalSpacing.current

    /** Corner radii and edge widths (style guide 5.3). */
    val shapes: PhotopherShapes @Composable get() = LocalShapes.current

    /** Shadow levels (style guide 6). */
    val elevation: PhotopherElevation @Composable get() = LocalElevation.current

    /** Animation timings (style guide 9). */
    val motion: PhotopherMotion @Composable get() = LocalMotion.current
}

/**
 * Provides the tokens for [appearance] to [content]. The font scale is fixed at one: larger text swaps the
 * tokens for bigger ones instead, so the layout never depends on a system font setting.
 */
@Composable
fun PhotopherTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val values = remember(appearance) { Theme.of(appearance) }
    val incoming = LocalDensity.current
    CompositionLocalProvider(
        LocalColors provides values.colors,
        LocalType provides values.type,
        LocalSizes provides values.sizes,
        LocalSpacing provides values.spacing,
        LocalShapes provides values.shapes,
        LocalElevation provides values.elevation,
        LocalMotion provides values.motion,
        LocalDensity provides Density(incoming.density, fontScale = 1f),
        content = content,
    )
}
