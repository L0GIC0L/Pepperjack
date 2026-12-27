package io.github.l0gic0l.pepperjack.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.l0gic0l.pepperjack.data.AccentColor
import io.github.l0gic0l.pepperjack.data.Contrast
import io.github.l0gic0l.pepperjack.data.MotionStyle
import io.github.l0gic0l.pepperjack.data.PaletteStyle
import io.github.l0gic0l.pepperjack.data.ThemeMode
import io.github.l0gic0l.pepperjack.data.UiPrefs

private val LightColors = lightColorScheme(
    primary = Color(0xFF3A5BA9),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDAE2FF),
    onPrimaryContainer = Color(0xFF001946),
    secondary = Color(0xFF575E71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDBE2F9),
    onSecondaryContainer = Color(0xFF141B2C),
    tertiary = Color(0xFF8B5000),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCBE),
    onTertiaryContainer = Color(0xFF2C1600),
    background = Color(0xFFFAF8FF),
    surface = Color(0xFFFAF8FF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB1C5FF),
    onPrimary = Color(0xFF002C70),
    primaryContainer = Color(0xFF1D438F),
    onPrimaryContainer = Color(0xFFDAE2FF),
    secondary = Color(0xFFBFC6DC),
    onSecondary = Color(0xFF293041),
    secondaryContainer = Color(0xFF3F4759),
    onSecondaryContainer = Color(0xFFDBE2F9),
    tertiary = Color(0xFFFFB870),
    onTertiary = Color(0xFF4A2800),
    tertiaryContainer = Color(0xFF6A3B00),
    onTertiaryContainer = Color(0xFFFFDCBE),
    background = Color(0xFF121318),
    surface = Color(0xFF121318),
)

/** The app's own colors: a warm "pepper jack" amber with a chili-red tertiary, built from Material 3 tonal steps. */
private val PepperLight = lightColorScheme(
    primary = Color(0xFF7B5800),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDEA6),
    onPrimaryContainer = Color(0xFF271900),
    secondary = Color(0xFF6B5D3F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF5E0BB),
    onSecondaryContainer = Color(0xFF241A04),
    tertiary = Color(0xFFA23F2F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDAD3),
    onTertiaryContainer = Color(0xFF3E0500),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFFF8F2),
    onBackground = Color(0xFF1F1B13),
    surface = Color(0xFFFFF8F2),
    onSurface = Color(0xFF1F1B13),
    surfaceVariant = Color(0xFFEDE1CF),
    onSurfaceVariant = Color(0xFF4D4639),
    outline = Color(0xFF7F7667),
    outlineVariant = Color(0xFFD0C5B4),
    inverseSurface = Color(0xFF353027),
    inverseOnSurface = Color(0xFFF8EFE2),
    inversePrimary = Color(0xFFF7BD48),
    surfaceDim = Color(0xFFE2D9CC),
    surfaceBright = Color(0xFFFFF8F2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF2E5),
    surfaceContainer = Color(0xFFF6EDDF),
    surfaceContainerHigh = Color(0xFFF0E7D9),
    surfaceContainerHighest = Color(0xFFEBE1D4),
    scrim = Color(0xFF000000),
)

private val PepperDark = darkColorScheme(
    primary = Color(0xFFF7BD48),
    onPrimary = Color(0xFF412D00),
    primaryContainer = Color(0xFF5D4200),
    onPrimaryContainer = Color(0xFFFFDEA6),
    secondary = Color(0xFFD8C4A0),
    onSecondary = Color(0xFF3A2F15),
    secondaryContainer = Color(0xFF52452A),
    onSecondaryContainer = Color(0xFFF5E0BB),
    tertiary = Color(0xFFFFB4A6),
    onTertiary = Color(0xFF5F150A),
    tertiaryContainer = Color(0xFF81281A),
    onTertiaryContainer = Color(0xFFFFDAD3),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF17130B),
    onBackground = Color(0xFFEBE1D4),
    surface = Color(0xFF17130B),
    onSurface = Color(0xFFEBE1D4),
    surfaceVariant = Color(0xFF4D4639),
    onSurfaceVariant = Color(0xFFD0C5B4),
    outline = Color(0xFF998F80),
    outlineVariant = Color(0xFF4D4639),
    inverseSurface = Color(0xFFEBE1D4),
    inverseOnSurface = Color(0xFF353027),
    inversePrimary = Color(0xFF7B5800),
    surfaceDim = Color(0xFF17130B),
    surfaceBright = Color(0xFF3E382F),
    surfaceContainerLowest = Color(0xFF110E07),
    surfaceContainerLow = Color(0xFF1F1B13),
    surfaceContainer = Color(0xFF231F17),
    surfaceContainerHigh = Color(0xFF2E2921),
    surfaceContainerHighest = Color(0xFF39342B),
    scrim = Color(0xFF000000),
)

/** The app's theme as set in Settings, for the whole app. */
@Composable
fun PepperjackTheme(prefs: UiPrefs, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPrefs provides prefs) {
        PepperjackTheme(
            mode = prefs.theme, dynamicColor = prefs.dynamicColor, pureBlack = prefs.pureBlack, accentHue = prefs.accentHue, own = prefs.accent == AccentColor.PEPPERJACK,
            palette = prefs.palette, contrast = prefs.contrast, corners = prefs.corners.factor, bouncy = prefs.motion == MotionStyle.BOUNCY,
            content = content,
        )
    }
}

@Composable
fun PepperjackTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    pureBlack: Boolean = false,
    /** Degrees to turn the built-in palette round the colour wheel; not used with wallpaper colours. */
    accentHue: Float = 0f,
    /** The app's own amber instead of the built-in palette. */
    own: Boolean = false,
    palette: PaletteStyle = PaletteStyle.VIBRANT,
    contrast: Contrast = Contrast.NORMAL,
    /** Rounding of every card and button relative to the default. */
    corners: Float = 1f,
    /** Springs that overshoot (Material's expressive motion) or glide to a stop (its standard motion). */
    bouncy: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val wallpaper = remember(dark, dynamicColor, context, LocalConfiguration.current) { if (dynamicColor) wallpaperScheme(context, dark) else null }
    val scheme = remember(wallpaper, dark, pureBlack, accentHue, own, palette, contrast) {
        (wallpaper ?: builtInScheme(dark, accentHue, own)).styled(palette, dark).let { if (dark && pureBlack) it.blackened() else it }.contrasted(contrast, dark)
    }
    val circuit = remember(wallpaper, dark, own, contrast) { circuitColors((wallpaper ?: builtInScheme(dark, 0f, own)).contrasted(contrast, dark)) }
    CompositionLocalProvider(LocalCorners provides corners, LocalDark provides dark, LocalCircuitColors provides circuit) {
        MaterialTheme(
            colorScheme = animateColorScheme(scheme),
            motionScheme = if (bouncy) MotionScheme.expressive() else MotionScheme.standard(),
            shapes = remember(corners) { scaledShapes(corners) },
            content = content,
        )
    }
}

/** Null where the phone has no colours to give. */
private fun wallpaperScheme(context: Context, dark: Boolean): ColorScheme? =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) null else if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

/** The app's own colours, turned to an accent, for phones without wallpaper colours or with them switched off. */
fun builtInScheme(dark: Boolean, accentHue: Float, own: Boolean = false): ColorScheme =
    if (own) (if (dark) PepperDark else PepperLight) else (if (dark) DarkColors else LightColors).rotateHue(accentHue)

/** Rounding set in Settings, as a factor on every corner; see [corner]. */
val LocalCorners = staticCompositionLocalOf { 1f }

/** Whether the dark theme is on, whoever chose it. */
val LocalDark = staticCompositionLocalOf { false }

/** The preferences, for parts far below the view model. */
val LocalPrefs = staticCompositionLocalOf { UiPrefs() }

/**
 * Colors the schematic and plots need beyond the Material roles. They follow the wallpaper and the app's own colors, but
 * no other accent and no palette: with a red accent every wire would look like an open pin, and the Mono palette would
 * draw wires, parts and the selection all alike.
 */
@Immutable
data class CircuitColors(
    val wire: Color,
    val part: Color,
    val selection: Color,
    val openPin: Color,
    val grid: Color,
    val traces: List<Color>,
)

val LocalCircuitColors = staticCompositionLocalOf {
    CircuitColors(Color.Blue, Color.Black, Color.Red, Color.Red, Color.Gray, listOf(Color.Blue))
}

// Trace hues picked to stay distinguishable on both light and dark surfaces.
private val LightTraces = listOf(
    0xFF1565C0, 0xFFC62828, 0xFF2E7D32, 0xFFEF6C00, 0xFF6A1B9A, 0xFF00838F, 0xFF8D6E63, 0xFFAD1457,
).map(::Color)
private val DarkTraces = listOf(
    0xFF64B5F6, 0xFFEF9A9A, 0xFF81C784, 0xFFFFB74D, 0xFFCE93D8, 0xFF4DD0E1, 0xFFBCAAA4, 0xFFF48FB1,
).map(::Color)

/** [scheme] is the theme before accent and palette. */
internal fun circuitColors(scheme: ColorScheme): CircuitColors {
    val dark = scheme.surface.luminance() < 0.5f
    return CircuitColors(
        wire = scheme.primary,
        part = scheme.onSurface,
        selection = scheme.tertiary,
        openPin = scheme.error,
        grid = scheme.outlineVariant,
        traces = if (dark) DarkTraces else LightTraces,
    )
}

/** A rounded corner of [size], scaled by the Corners setting. */
@Composable
@ReadOnlyComposable
fun corner(size: Dp): RoundedCornerShape = RoundedCornerShape(size * LocalCorners.current)

/** Material's corner sizes, scaled. */
private fun scaledShapes(factor: Float): Shapes {
    fun r(size: Int) = RoundedCornerShape((size * factor).dp)
    return Shapes(
        extraSmall = r(4), small = r(8), medium = r(12), large = r(16), extraLarge = r(28),
        largeIncreased = r(20), extraLargeIncreased = r(32), extraExtraLarge = r(48),
    )
}

/** The primary colour of the built-in palette turned by [hueShift], for colour swatches. */
fun accentSwatch(hueShift: Float): Color = LightColors.primary.tuned(hueShift, 1.7f)

fun accentSwatch(accent: AccentColor): Color = if (accent == AccentColor.PEPPERJACK) PepperLight.primary.tuned(vividness = 1.7f) else accentSwatch(accent.hueShift)

/** Theme changes fade between colours instead of snapping. */
@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(400)
    @Composable
    fun a(c: Color) = animateColorAsState(c, spec, label = "scheme").value
    return target.copy(
        primary = a(target.primary),
        onPrimary = a(target.onPrimary),
        primaryContainer = a(target.primaryContainer),
        onPrimaryContainer = a(target.onPrimaryContainer),
        secondary = a(target.secondary),
        onSecondary = a(target.onSecondary),
        secondaryContainer = a(target.secondaryContainer),
        onSecondaryContainer = a(target.onSecondaryContainer),
        tertiary = a(target.tertiary),
        onTertiary = a(target.onTertiary),
        tertiaryContainer = a(target.tertiaryContainer),
        onTertiaryContainer = a(target.onTertiaryContainer),
        background = a(target.background),
        onBackground = a(target.onBackground),
        surface = a(target.surface),
        onSurface = a(target.onSurface),
        surfaceVariant = a(target.surfaceVariant),
        onSurfaceVariant = a(target.onSurfaceVariant),
        outline = a(target.outline),
        outlineVariant = a(target.outlineVariant),
        surfaceContainerLowest = a(target.surfaceContainerLowest),
        surfaceContainerLow = a(target.surfaceContainerLow),
        surfaceContainer = a(target.surfaceContainer),
        surfaceContainerHigh = a(target.surfaceContainerHigh),
        surfaceContainerHighest = a(target.surfaceContainerHighest),
        error = a(target.error),
        errorContainer = a(target.errorContainer),
        onErrorContainer = a(target.onErrorContainer),
    )
}
