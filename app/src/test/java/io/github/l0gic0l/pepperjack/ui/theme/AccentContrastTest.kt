package io.github.l0gic0l.pepperjack.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.l0gic0l.pepperjack.data.AccentColor
import io.github.l0gic0l.pepperjack.data.Contrast
import io.github.l0gic0l.pepperjack.data.PaletteStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    /** White text on every accent's swatch needs 4.5:1. */
    @Test fun everyAccentKeepsReadableText() {
        for (accent in AccentColor.entries) {
            val c = contrast(accentSwatch(accent), Color.White)
            assertTrue("${accent.label}: $c", c >= 4.5f)
        }
    }

    /** The text the app draws, and what it draws it on. */
    private fun ColorScheme.pairs() = listOf(
        Triple("onPrimary/primary", onPrimary, primary),
        Triple("onSecondary/secondary", onSecondary, secondary),
        Triple("onTertiary/tertiary", onTertiary, tertiary),
        Triple("onPrimaryContainer/primaryContainer", onPrimaryContainer, primaryContainer),
        Triple("onSecondaryContainer/secondaryContainer", onSecondaryContainer, secondaryContainer),
        Triple("onTertiaryContainer/tertiaryContainer", onTertiaryContainer, tertiaryContainer),
        Triple("onSurface/surface", onSurface, surface),
        Triple("onSurface/surfaceContainerHighest", onSurface, surfaceContainerHighest),
        Triple("onSurfaceVariant/surfaceContainer", onSurfaceVariant, surfaceContainer),
        Triple("onSurfaceVariant/surfaceContainerHigh", onSurfaceVariant, surfaceContainerHigh),
        Triple("primary/surface", primary, surface),
        Triple("primary/surfaceContainer", primary, surfaceContainer),
        Triple("tertiary/surfaceContainer", tertiary, surfaceContainer),
        Triple("error/surfaceContainer", error, surfaceContainer),
    )

    /** Every accent and custom hue, in every palette style and contrast, light, dark and black. */
    @Test fun everyPaletteKeepsReadableText() {
        val hues = AccentColor.entries.filter { it != AccentColor.PEPPERJACK }.map { it.hueShift } + (-180..180 step 15).map { it.toFloat() }
        val schemes = { dark: Boolean -> hues.map { "hue=%.0f".format(it) to builtInScheme(dark, it) } + ("own" to builtInScheme(dark, 0f, own = true)) }
        val worst = ArrayList<String>()
        for (dark in listOf(false, true)) for (black in if (dark) listOf(false, true) else listOf(false)) {
            for ((hue, base) in schemes(dark)) for (style in PaletteStyle.entries) for (level in Contrast.entries) {
                val scheme = base.styled(style, dark).let { if (black) it.blackened() else it }.contrasted(level, dark)
                for ((name, text, behind) in scheme.pairs()) {
                    val c = contrast(text, behind)
                    if (c < 4.5f) worst += "%.2f %s dark=%s black=%s %s %s %s".format(c, name, dark, black, hue, style, level)
                }
            }
        }
        assertTrue(worst.sorted().take(12).joinToString("\n") + "\n(${worst.size} in all)", worst.isEmpty())
    }

    /** More contrast must mean more, for every pair of text and background. */
    @Test fun contrastLevelsIncrease() {
        for (dark in listOf(false, true)) for (style in PaletteStyle.entries) {
            val levels = Contrast.entries.map { builtInScheme(dark, 0f).styled(style, dark).contrasted(it, dark).pairs() }
            for (i in levels[0].indices) {
                val c = levels.map { contrast(it[i].second, it[i].third) }
                assertTrue("${levels[0][i].first} dark=$dark $style: $c", c[0] <= c[1] + 0.01f && c[1] <= c[2] + 0.01f)
            }
        }
    }

    @Test fun tuningKeepsLuminance() {
        for (color in listOf(Color(0xFF3A5BA9), Color(0xFFDAE2FF), Color(0xFF725573), Color(0xFFB2C5FF))) {
            for (hue in -180..180 step 20) for (vividness in listOf(0f, 0.5f, 1f, 1.7f, 4f)) {
                assertEquals("$color $hue $vividness", color.luminance(), color.tuned(hue.toFloat(), vividness).luminance(), 0.012f)
            }
        }
    }

    /** Lines need 3:1 against the sheet they are drawn on, in the app's own colors too. */
    @Test fun circuitsKeepVisibleLines() {
        for (dark in listOf(false, true)) for (own in listOf(false, true)) for (level in Contrast.entries) {
            val scheme = builtInScheme(dark, 0f, own).contrasted(level, dark)
            val circuit = circuitColors(scheme)
            for (line in listOf(circuit.wire, circuit.part, circuit.selection, circuit.openPin)) {
                assertTrue("dark=$dark own=$own $level: ${contrast(line, scheme.surface)}", contrast(line, scheme.surface) >= 3f)
            }
        }
    }
}
