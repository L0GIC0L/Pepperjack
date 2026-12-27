package io.github.l0gic0l.pepperjack.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Test

class LookKeysTest {
    @Test
    fun remembersEverySetting() {
        val look = UiPrefs(
            theme = ThemeMode.DARK, dynamicColor = false, pureBlack = true, accent = AccentColor.CUSTOM, customHue = 75f, palette = PaletteStyle.MONO,
            contrast = Contrast.HIGH, corners = Corners.SHARP, motion = MotionStyle.SMOOTH, motionSpeed = MotionSpeed.FAST, reduceMotion = true,
        )
        assertEquals(look, LookKeys.read(mutablePreferencesOf().also { LookKeys.write(it, look) }))
    }

    @Test
    fun startsWithMaterialYouColors() = assertEquals(UiPrefs(), LookKeys.read(mutablePreferencesOf()))

    /** Whoever had switched wallpaper colors off keeps the amber they had. */
    @Test
    fun takesOverTheThemeOfEarlierVersions() {
        val old = mutablePreferencesOf(stringPreferencesKey("theme") to "DARK", booleanPreferencesKey("dynamic_color") to false)
        assertEquals(UiPrefs(theme = ThemeMode.DARK, dynamicColor = false, accent = AccentColor.PEPPERJACK), LookKeys.read(old))
    }

    @Test
    fun aChoiceItDoesNotKnowCostsNothingElse() {
        val later = mutablePreferencesOf(stringPreferencesKey("palette") to "NEON", stringPreferencesKey("corners") to "SHARP")
        assertEquals(UiPrefs(corners = Corners.SHARP), LookKeys.read(later))
    }
}
