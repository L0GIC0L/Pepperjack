package io.github.l0gic0l.pepperjack.ui.settings

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Schema
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.l0gic0l.pepperjack.BuildConfig
import io.github.l0gic0l.pepperjack.data.AccentColor
import io.github.l0gic0l.pepperjack.data.Contrast
import io.github.l0gic0l.pepperjack.data.Corners
import io.github.l0gic0l.pepperjack.data.MotionSpeed
import io.github.l0gic0l.pepperjack.data.MotionStyle
import io.github.l0gic0l.pepperjack.data.PaletteStyle
import io.github.l0gic0l.pepperjack.data.Settings
import io.github.l0gic0l.pepperjack.data.ThemeMode
import io.github.l0gic0l.pepperjack.data.UiPrefs
import io.github.l0gic0l.pepperjack.model.SpiceDialect
import io.github.l0gic0l.pepperjack.sim.EngineStatus

/** One setting. The search looks through [title] and [words]. */
internal class SettingRow(val title: String, val words: String, val content: @Composable () -> Unit)

internal class SettingGroup(val title: String?, val rows: List<SettingRow>)

/**
 * One page of Settings: groups of rows, under a [preview] that shows what they do. [turn] is how far
 * round the color wheel the page's colors are from the theme's own.
 */
internal class SettingPage(
    val id: String,
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val turn: Float,
    val preview: (@Composable () -> Unit)? = null,
    val groups: List<SettingGroup>,
)

/** What the rows ask of the screen they are on. */
internal class SettingsActions(
    val look: (UiPrefs.() -> UiPrefs) -> Unit,
    val grid: (Boolean) -> Unit,
    val liveHint: (Boolean) -> Unit,
    val dialect: (SpiceDialect) -> Unit,
    val about: () -> Unit,
    val resetLook: () -> Unit,
)

private class Rows(private val act: SettingsActions) {
    val list = mutableListOf<SettingRow>()

    fun row(title: String, words: String = "", content: @Composable () -> Unit) {
        list += SettingRow(title, words, content)
    }

    fun switch(title: String, subtitle: String?, icon: ImageVector, on: Boolean, set: UiPrefs.(Boolean) -> UiPrefs) =
        row(title, subtitle.orEmpty()) { SwitchRow(title, subtitle, icon, on) { v -> act.look { set(v) } } }

    fun <T> choice(
        title: String, icon: ImageVector, options: List<T>, current: T, label: (T) -> String,
        subtitle: String? = null, icons: List<ImageVector>? = null, set: UiPrefs.(T) -> UiPrefs,
    ) = row(title, subtitle.orEmpty() + " " + options.joinToString(" ", transform = label)) {
        ChoiceRow(title, subtitle, icon, options.map(label), options.indexOf(current), icons) { i -> act.look { set(options[i]) } }
    }

    fun action(title: String, subtitle: String?, icon: ImageVector, onClick: () -> Unit) = row(title, subtitle.orEmpty()) { ActionRow(title, subtitle, icon, onClick) }
}

/** Every page with the current values, built again whenever one of them changes. [engine] is null until ngspice has been tried. */
internal fun settingsPages(p: UiPrefs, settings: Settings, engine: EngineStatus?, act: SettingsActions): List<SettingPage> {
    fun group(title: String? = null, build: Rows.() -> Unit) = SettingGroup(title, Rows(act).apply(build).list)
    // Wallpaper colors came with Android 12.
    val hasWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return listOf(
        SettingPage(
            "simulation", "Simulation", "SPICE dialect and the ngspice engine", Icons.Rounded.Memory, 0f,
            groups = listOf(
                group("SPICE dialect, unless a circuit has its own") {
                    for (d in SpiceDialect.entries) row(d.label, d.description + " dialect") { RadioRow(d.label, d.description, Icons.Rounded.Code, settings.dialect == d) { act.dialect(d) } }
                },
                group("Engine") {
                    val (title, detail) = when (engine) {
                        null -> "Checking ngspice…" to null
                        is EngineStatus.Ready -> "ngspice ${engine.version}" to
                            if (engine.codeModels.isEmpty()) "No XSPICE code models loaded" else "XSPICE code models: ${engine.codeModels.joinToString()}"
                        is EngineStatus.Unavailable -> "Simulation unavailable" to engine.reason
                    }
                    row(title, "engine version") { RowFrame(title, detail, if (engine is EngineStatus.Unavailable) Icons.Rounded.ErrorOutline else Icons.Rounded.Memory) }
                },
            ),
        ),
        SettingPage(
            "sheet", "Schematic", "What shows on the sheet", Icons.Rounded.Schema, -60f,
            groups = listOf(
                group {
                    row("Schematic grid", "dots") { SwitchRow("Schematic grid", "Grid dots behind the schematic", Icons.Rounded.GridOn, settings.showGrid, onChange = act.grid) }
                    row("Live mode hint", "sheet simulation") { SwitchRow("Live mode hint", "What can be done on the sheet while live simulating", Icons.Rounded.Bolt, settings.liveHint, onChange = act.liveHint) }
                },
            ),
        ),
        SettingPage(
            "look", "Look", "Theme, colors, contrast and corners", Icons.Rounded.Palette, 112f, { LookPreview() },
            listOf(
                group("Color") {
                    choice("Theme", Icons.Rounded.BrightnessMedium, ThemeMode.entries, p.theme, { it.name.lowercase().replaceFirstChar(Char::uppercase) },
                        icons = listOf(Icons.Rounded.BrightnessMedium, Icons.Rounded.LightMode, Icons.Rounded.DarkMode)) { copy(theme = it) }
                    if (hasWallpaper) switch("Dynamic color", "Colors from your wallpaper", Icons.Rounded.Wallpaper, p.dynamicColor) { copy(dynamicColor = it) }
                    row("Accent color", AccentColor.entries.joinToString(" ") { it.label } + " hue") {
                        AccentRow(p.accent, p.customHue, enabled = !(p.dynamicColor && hasWallpaper), onPick = { a -> act.look { copy(accent = a) } }, onHue = { h -> act.look { copy(customHue = h) } })
                    }
                    choice("Palette", Icons.Rounded.ColorLens, PaletteStyle.entries, p.palette, PaletteStyle::label, "How colorful everything is. Wires, plots and live readings keep their colors.") { copy(palette = it) }
                    choice("Contrast", Icons.Rounded.Contrast, Contrast.entries, p.contrast, Contrast::label) { copy(contrast = it) }
                    switch("Pure black", "Black background in the dark theme", Icons.Rounded.InvertColors, p.pureBlack) { copy(pureBlack = it) }
                },
                group("Shapes") { choice("Corners", Icons.Rounded.RoundedCorner, Corners.entries, p.corners, Corners::label) { copy(corners = it) } },
            ),
        ),
        SettingPage(
            "motion", "Motion", "Springs, their speed, and less of it all", Icons.Rounded.Animation, 45f, { MotionPreview(p) },
            listOf(
                group {
                    choice("Movement", Icons.Rounded.Gesture, MotionStyle.entries, p.motion, MotionStyle::label, "Springs that overshoot, or glide to a stop") { copy(motion = it) }
                    choice("Speed", Icons.Rounded.Speed, MotionSpeed.entries, p.motionSpeed, MotionSpeed::label) { copy(motionSpeed = it) }
                    switch("Reduce motion", "Turns off everything that moves only for its looks", Icons.Rounded.Animation, p.reduceMotion) { copy(reduceMotion = it) }
                },
            ),
        ),
        SettingPage(
            "about", "About and reset", "Version, licenses, or start afresh", Icons.Rounded.Info, 20f,
            groups = listOf(
                group {
                    val about = "Open source (MIT) on GitHub. Simulation by ngspice 47, © the ngspice team: Modified BSD, with KLU and numparam under LGPLv2, " +
                        "OSDI under MPL 2.0 and XSPICE in the public domain. Source: sourceforge.net/projects/ngspice."
                    action("Pepperjack ${BuildConfig.VERSION_NAME}", about, Icons.Rounded.Code, act.about)
                    action("Reset look and motion", "Back to the defaults. Your circuits, models and other settings stay.", Icons.Rounded.SettingsBackupRestore, act.resetLook)
                },
            ),
        ),
    )
}
