package com.augusto.cifras.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.augusto.cifras.domain.music.AccidentalPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Como o acorde é destacado na cifra. */
enum class ChordStyle { COLOR, HIGHLIGHT }

/**
 * Fontes da cifra, todas embutidas no app. As monoespaçadas alinham acordes por coluna; nas
 * proporcionais, cada acorde é posicionado sobre o trecho da letra onde começa.
 */
enum class SheetFont(val label: String, val monospace: Boolean) {
    ROBOTO_MONO("Roboto Mono", true),
    JETBRAINS_MONO("JetBrains Mono", true),
    IBM_PLEX_MONO("IBM Plex Mono", true),
    SOURCE_CODE_PRO("Source Code Pro", true),
    COURIER_PRIME("Courier Prime", true),
    UBUNTU_MONO("Ubuntu Mono", true),
    FIRA_MONO("Fira Mono", true),
    SPACE_MONO("Space Mono", true),
    INCONSOLATA("Inconsolata", true),
    NOTO_SANS_MONO("Noto Sans Mono", true),
    DM_MONO("DM Mono", true),
    RED_HAT_MONO("Red Hat Mono", true),
    MI_SANS("MiSans", false),
    ROBOTO("Roboto", false),
    INTER("Inter", false),
    NUNITO("Nunito", false),
}

/** Instrumento dos diagramas do dicionário de acordes (um de cada vez). */
enum class ChordInstrument(val label: String) {
    VIOLAO("Violão"),
    TECLADO("Teclado"),
}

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
    val sheetFont: SheetFont = SheetFont.ROBOTO_MONO,
    val chordInstrument: ChordInstrument = ChordInstrument.VIOLAO,
    /** Faixa de acordes no topo da cifra aberta ou recolhida. */
    val showChordStrip: Boolean = true,
    /** Cifra em 1, 2 ou 3 colunas. */
    val sheetColumns: Int = 1,
    /** Metrônomo com clique; desligado, só o pulso visual. */
    val metronomeSound: Boolean = true,
) {
    val effectiveChordColor: PaletteColor get() = chordColor ?: accentColor

    companion object {
        const val MAX_COLUMNS = 3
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
        val SHEET_FONT = stringPreferencesKey("sheet_font")
        val CHORD_INSTRUMENT = stringPreferencesKey("chord_instrument")
        val SHOW_CHORD_STRIP = booleanPreferencesKey("show_chord_strip")
        val SHEET_COLUMNS = intPreferencesKey("sheet_columns")
        val METRONOME_SOUND = booleanPreferencesKey("metronome_sound")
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
            sheetFont = enumOrNull<SheetFont>(prefs[Keys.SHEET_FONT]) ?: SheetFont.ROBOTO_MONO,
            chordInstrument = enumOrNull<ChordInstrument>(prefs[Keys.CHORD_INSTRUMENT]) ?: ChordInstrument.VIOLAO,
            showChordStrip = prefs[Keys.SHOW_CHORD_STRIP] ?: true,
            sheetColumns = (prefs[Keys.SHEET_COLUMNS] ?: 1).coerceIn(1, AppSettings.MAX_COLUMNS),
            metronomeSound = prefs[Keys.METRONOME_SOUND] ?: true,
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
    suspend fun setSheetFont(value: SheetFont) = put(Keys.SHEET_FONT, value.name)
    suspend fun setChordInstrument(value: ChordInstrument) = put(Keys.CHORD_INSTRUMENT, value.name)
    suspend fun setSheetColumns(value: Int) {
        context.dataStore.edit { it[Keys.SHEET_COLUMNS] = value.coerceIn(1, AppSettings.MAX_COLUMNS) }
    }

    suspend fun setMetronomeSound(value: Boolean) {
        context.dataStore.edit { it[Keys.METRONOME_SOUND] = value }
    }

    suspend fun setShowChordStrip(value: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_CHORD_STRIP] = value }
    }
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
