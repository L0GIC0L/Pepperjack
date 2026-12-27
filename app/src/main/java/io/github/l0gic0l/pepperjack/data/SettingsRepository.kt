package io.github.l0gic0l.pepperjack.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.l0gic0l.pepperjack.model.SpiceDialect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** How much a probe's tag on the sheet shows: every reading, one line, or nothing. */
enum class TagDetail(val label: String) {
    COMPACT("Compact"), FULL("Full"), OFF("Hidden");

    /** The next level, for the sheet's button that steps through them. */
    val next: TagDetail get() = entries[(ordinal + 1) % entries.size]
}

/** What is chosen in Settings, apart from the look and motion in [UiPrefs]. */
data class Settings(
    val dialect: SpiceDialect = SpiceDialect.Default,
    val showGrid: Boolean = true,
    /** The hint over the sheet in live mode, until it has been read. */
    val liveHint: Boolean = true,
    val tagDetail: TagDetail = TagDetail.COMPACT,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private val dialectKey = stringPreferencesKey("dialect")
    private val gridKey = booleanPreferencesKey("show_grid")
    private val liveHintKey = booleanPreferencesKey("live_hint")
    private val tagDetailKey = stringPreferencesKey("tag_detail")

    val settings: Flow<Settings> = context.dataStore.data.map(::readSettings)

    // Read before the first screen is drawn, so that the app opens in the chosen look and not in the default one.
    private val saved = runBlocking { context.dataStore.data.first() }

    /** What [settings] starts with. */
    val initial: Settings = readSettings(saved)

    private val _look = MutableStateFlow(LookKeys.read(saved))

    /** The look and motion chosen in Settings. */
    val look: StateFlow<UiPrefs> = _look.asStateFlow()

    init {
        // The screen follows a finger on the color slider at once. Of what comes while one look is being saved, only the last is saved next.
        scope.launch {
            var last = LookKeys.read(saved)
            look.collect { now ->
                if (now != last) context.dataStore.edit { LookKeys.write(it, now) }
                last = now
            }
        }
    }

    fun changeLook(change: UiPrefs.() -> UiPrefs) = _look.update { it.change() }

    private fun readSettings(prefs: Preferences) = Settings(
        dialect = prefs[dialectKey]?.let { runCatching { SpiceDialect.valueOf(it) }.getOrNull() } ?: SpiceDialect.Default,
        showGrid = prefs[gridKey] ?: true,
        liveHint = prefs[liveHintKey] ?: true,
        tagDetail = prefs[tagDetailKey]?.let { runCatching { TagDetail.valueOf(it) }.getOrNull() } ?: TagDetail.COMPACT,
    )

    suspend fun setDialect(dialect: SpiceDialect) = context.dataStore.edit { it[dialectKey] = dialect.name }
    suspend fun setShowGrid(enabled: Boolean) = context.dataStore.edit { it[gridKey] = enabled }
    suspend fun setLiveHint(enabled: Boolean) = context.dataStore.edit { it[liveHintKey] = enabled }
    suspend fun setTagDetail(detail: TagDetail) = context.dataStore.edit { it[tagDetailKey] = detail.name }
}

/** Where [UiPrefs] are kept. Something this version cannot read, as from a later one, goes back to the default. */
internal object LookKeys {
    private val theme = stringPreferencesKey("theme")
    private val dynamicColor = booleanPreferencesKey("dynamic_color")
    private val pureBlack = booleanPreferencesKey("pure_black")
    private val accent = stringPreferencesKey("accent")
    private val customHue = floatPreferencesKey("custom_hue")
    private val palette = stringPreferencesKey("palette")
    private val contrast = stringPreferencesKey("contrast")
    private val corners = stringPreferencesKey("corners")
    private val motion = stringPreferencesKey("motion")
    private val motionSpeed = stringPreferencesKey("motion_speed")
    private val reduceMotion = booleanPreferencesKey("reduce_motion")

    fun read(p: Preferences): UiPrefs {
        val d = UiPrefs()
        val dynamic = p[dynamicColor] ?: d.dynamicColor
        // Before there were accents, wallpaper colors switched off meant the app's own.
        val firstAccent = if (dynamic) d.accent else AccentColor.PEPPERJACK
        return UiPrefs(
            theme = p.choice(theme, d.theme), dynamicColor = dynamic, pureBlack = p[pureBlack] ?: d.pureBlack,
            accent = p.choice(accent, firstAccent), customHue = p[customHue] ?: d.customHue,
            palette = p.choice(palette, d.palette), contrast = p.choice(contrast, d.contrast), corners = p.choice(corners, d.corners),
            motion = p.choice(motion, d.motion), motionSpeed = p.choice(motionSpeed, d.motionSpeed), reduceMotion = p[reduceMotion] ?: d.reduceMotion,
        )
    }

    fun write(p: MutablePreferences, look: UiPrefs) {
        for ((key, value) in listOf(theme to look.theme, accent to look.accent, palette to look.palette, contrast to look.contrast, corners to look.corners, motion to look.motion, motionSpeed to look.motionSpeed)) {
            p[key] = value.name
        }
        p[dynamicColor] = look.dynamicColor
        p[pureBlack] = look.pureBlack
        p[reduceMotion] = look.reduceMotion
        p[customHue] = look.customHue
    }

    private inline fun <reified T : Enum<T>> Preferences.choice(key: Preferences.Key<String>, default: T): T =
        this[key]?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
}
