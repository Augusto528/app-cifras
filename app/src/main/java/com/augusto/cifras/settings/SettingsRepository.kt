package com.augusto.cifras.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.augusto.cifras.domain.music.AccidentalPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Como o acorde é destacado na cifra. */
enum class ChordStyle { COLOR, HIGHLIGHT }

/** Paleta de cores disponíveis para o destaque do app e dos acordes. */
enum class PaletteColor(val label: String, val argb: Long) {
    ORANGE("Laranja", 0xFFE8590C),
    RED("Vermelho", 0xFFD32F2F),
    PINK("Rosa", 0xFFC2185B),
    PURPLE("Roxo", 0xFF7B4FD6),
    BLUE("Azul", 0xFF1E6FD9),
    TEAL("Turquesa", 0xFF00897B),
    GREEN("Verde", 0xFF2E8B57),
    GRAPHITE("Grafite", 0xFF455A64),
}

data class AppSettings(
    val sheetFontSize: Float = DEFAULT_FONT_SIZE,
    val accidentalPreference: AccidentalPreference = AccidentalPreference.AUTO,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: PaletteColor = PaletteColor.ORANGE,
    /** Nulo: acordes usam a cor de destaque do app. */
    val chordColor: PaletteColor? = null,
    val chordStyle: ChordStyle = ChordStyle.COLOR,
    /** Velocidade padrão da rolagem automática, de 1 (lenta) a 20 (rápida). */
    val defaultScrollSpeed: Float = DEFAULT_SCROLL_SPEED,
) {
    val effectiveChordColor: PaletteColor get() = chordColor ?: accentColor

    companion object {
        const val DEFAULT_FONT_SIZE = 18f
        const val MIN_FONT_SIZE = 12f
        const val MAX_FONT_SIZE = 40f
        const val DEFAULT_SCROLL_SPEED = 5f
        const val MIN_SCROLL_SPEED = 1f
        const val MAX_SCROLL_SPEED = 20f
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val FONT_SIZE = floatPreferencesKey("sheet_font_size")
        val ACCIDENTALS = stringPreferencesKey("accidental_preference")
        val THEME = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_color")
        val CHORD_COLOR = stringPreferencesKey("chord_color")
        val CHORD_STYLE = stringPreferencesKey("chord_style")
        val SCROLL_SPEED = floatPreferencesKey("default_scroll_speed")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            sheetFontSize = prefs[Keys.FONT_SIZE] ?: AppSettings.DEFAULT_FONT_SIZE,
            accidentalPreference = enumOrNull<AccidentalPreference>(prefs[Keys.ACCIDENTALS]) ?: AccidentalPreference.AUTO,
            themeMode = enumOrNull<ThemeMode>(prefs[Keys.THEME]) ?: ThemeMode.SYSTEM,
            accentColor = enumOrNull<PaletteColor>(prefs[Keys.ACCENT]) ?: PaletteColor.ORANGE,
            chordColor = enumOrNull<PaletteColor>(prefs[Keys.CHORD_COLOR]),
            chordStyle = enumOrNull<ChordStyle>(prefs[Keys.CHORD_STYLE]) ?: ChordStyle.COLOR,
            defaultScrollSpeed = prefs[Keys.SCROLL_SPEED] ?: AppSettings.DEFAULT_SCROLL_SPEED,
        )
    }

    suspend fun setSheetFontSize(size: Float) {
        context.dataStore.edit {
            it[Keys.FONT_SIZE] = size.coerceIn(AppSettings.MIN_FONT_SIZE, AppSettings.MAX_FONT_SIZE)
        }
    }

    suspend fun setDefaultScrollSpeed(speed: Float) {
        context.dataStore.edit {
            it[Keys.SCROLL_SPEED] = speed.coerceIn(AppSettings.MIN_SCROLL_SPEED, AppSettings.MAX_SCROLL_SPEED)
        }
    }

    suspend fun setAccidentalPreference(value: AccidentalPreference) = put(Keys.ACCIDENTALS, value.name)
    suspend fun setThemeMode(value: ThemeMode) = put(Keys.THEME, value.name)
    suspend fun setAccentColor(value: PaletteColor) = put(Keys.ACCENT, value.name)
    suspend fun setChordStyle(value: ChordStyle) = put(Keys.CHORD_STYLE, value.name)

    suspend fun setChordColor(value: PaletteColor?) {
        context.dataStore.edit { if (value == null) it.remove(Keys.CHORD_COLOR) else it[Keys.CHORD_COLOR] = value.name }
    }

    private suspend fun put(key: Preferences.Key<String>, value: String) {
        context.dataStore.edit { it[key] = value }
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } }
}
