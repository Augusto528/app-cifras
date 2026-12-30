package com.augusto.cifras.settings

import android.content.Context
import android.content.res.Resources
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.augusto.cifras.domain.music.AccidentalPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Para que este aparelho é usado. A escolha fica só nele, fora do backup. */
enum class AppMode(val label: String, val summary: String) {
    EDITOR("Editor", "Para o celular: cuidar das cifras, partituras e repertórios, sem as funções de palco."),
    PRESENTER("Apresentador", "Para o tablet: tudo do editor, mais palco, rolagem, metrônomo, ensaio, S Pen e pedal."),
    ;

    companion object {
        /** Modo de quem ainda não escolheu: celular edita, tablet apresenta. */
        fun defaultFor(smallestWidthDp: Int): AppMode = if (smallestWidthDp < 600) EDITOR else PRESENTER
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Como o acorde é destacado na cifra. */
enum class ChordStyle { COLOR, HIGHLIGHT }

/**
 * Fontes da cifra, todas embutidas no app. As monoespaçadas alinham acordes por coluna; nas
 * proporcionais, cada acorde é posicionado sobre o trecho da letra onde começa. As que não são
 * oferecidas ([offered]) continuam valendo para quem já tinha escolhido uma delas.
 */
enum class SheetFont(val label: String, val monospace: Boolean, val offered: Boolean = false) {
    ROBOTO_MONO("Roboto Mono", true, offered = true),
    JETBRAINS_MONO("JetBrains Mono", true, offered = true),
    IBM_PLEX_MONO("IBM Plex Mono", true),
    SOURCE_CODE_PRO("Source Code Pro", true),
    COURIER_PRIME("Courier Prime", true, offered = true),
    UBUNTU_MONO("Ubuntu Mono", true),
    FIRA_MONO("Fira Mono", true),
    SPACE_MONO("Space Mono", true),
    INCONSOLATA("Inconsolata", true, offered = true),
    NOTO_SANS_MONO("Noto Sans Mono", true),
    DM_MONO("DM Mono", true),
    RED_HAT_MONO("Red Hat Mono", true),
    MI_SANS("MiSans", false),
    ROBOTO("Roboto", false, offered = true),
    INTER("Inter", false),
    NUNITO("Nunito", false, offered = true),
}

/** Instrumento dos diagramas do dicionário de acordes (um de cada vez). */
enum class ChordInstrument(val label: String) {
    VIOLAO("Violão"),
    TECLADO("Teclado"),
}

/** Horário dos lembretes de tocadas e ensaios. */
enum class ReminderTime(val label: String, val onEve: Boolean, val onDay: Boolean) {
    OFF("Sem lembretes", false, false),
    EVE("Na véspera, às 19h", true, false),
    DAY("No dia, às 8h", false, true),
    BOTH("Na véspera e no dia", true, true),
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

/** De quanto em quanto tempo o backup automático roda (ele sempre roda ao sair do app). */
enum class AutoBackupInterval(val label: String, val millis: Long) {
    ALWAYS("Sempre que sair do app", 0L),
    DAILY("Uma vez por dia", 24L * 60 * 60 * 1000),
    WEEKLY("Uma vez por semana", 7L * 24 * 60 * 60 * 1000),
}

data class AutoBackupConfig(
    /** Arquivo de destino (por exemplo, no Google Drive); nulo = desligado. */
    val uri: String? = null,
    val interval: AutoBackupInterval = AutoBackupInterval.DAILY,
    val lastSuccess: Long? = null,
    val lastError: String? = null,
) {
    val enabled: Boolean get() = uri != null

    fun isDue(now: Long): Boolean = enabled && (lastSuccess == null || now - lastSuccess >= interval.millis)
}

data class AppSettings(
    val mode: AppMode = AppMode.PRESENTER,
    val sheetFontSize: Float = DEFAULT_FONT_SIZE,
    val accidentalPreference: AccidentalPreference = AccidentalPreference.AUTO,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Cor de destaque das cifras (ARGB). */
    val accentColor: Long = PaletteColor.ORANGE.argb,
    /** Cor de destaque das partituras (ARGB); escolhida à parte da das cifras. */
    val scoreAccentColor: Long = PaletteColor.ORANGE.argb,
    /** Cor de destaque dos repertórios (ARGB). */
    val setlistAccentColor: Long = PaletteColor.ORANGE.argb,
    /** Cor das tocadas (datas dos repertórios) no calendário. */
    val eventColor: Long = PaletteColor.BLUE.argb,
    /** Cor dos ensaios no calendário. */
    val rehearsalColor: Long = PaletteColor.GREEN.argb,
    /** Cor do resto do app: configurações, acordes e o que não é cifra, partitura ou repertório. */
    val systemAccentColor: Long = PaletteColor.ORANGE.argb,
    /** Últimas cores escolhidas em qualquer lugar do app, a mais recente primeiro. */
    val recentColors: List<Long> = emptyList(),
    /** Nulo: acordes usam a cor de destaque do app. */
    val chordColor: Long? = null,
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
    /** Conta um compasso antes de a rolagem sair do começo da música. */
    val countIn: Boolean = true,
    /** Palco com fundo preto mesmo com o app no tema claro. */
    val stageBlack: Boolean = false,
    /** Quando avisar das tocadas e dos ensaios (só neste aparelho). */
    val reminder: ReminderTime = ReminderTime.OFF,
    /** Calendário litúrgico junto das datas do app. */
    val liturgy: Boolean = true,
    val pedal: PedalConfig = PedalConfig(),
    /** Mostrar graus (I, IV, V…) no lugar dos acordes. */
    val showDegrees: Boolean = false,
    /** Partituras com cores invertidas (fundo escuro) para palco à noite. */
    val pdfNight: Boolean = false,
    /** Biblioteca com lista e prévia lado a lado na tela deitada. */
    val librarySplit: Boolean = true,
    /** Tela da música só com a letra (sem acordes), para quem canta. */
    val lyricsOnly: Boolean = false,
) {
    val effectiveChordColor: Long get() = chordColor ?: accentColor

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

/** Sincronização com outros aparelhos pelo Google Drive. */
data class DriveSyncConfig(
    val enabled: Boolean = false,
    /** Conta do Google em uso. */
    val email: String? = null,
    val lastSuccess: Long? = null,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val MODE = stringPreferencesKey("app_mode")
        val FONT_SIZE = floatPreferencesKey("sheet_font_size")
        val ACCIDENTALS = stringPreferencesKey("accidental_preference")
        val THEME = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_color")
        val CHORD_COLOR = stringPreferencesKey("chord_color")
        val ACCENT_ARGB = longPreferencesKey("accent_argb")
        val SCORE_ACCENT_ARGB = longPreferencesKey("score_accent_argb")
        val SETLIST_ACCENT_ARGB = longPreferencesKey("setlist_accent_argb")
        val SYSTEM_ACCENT_ARGB = longPreferencesKey("system_accent_argb")
        val EVENT_ARGB = longPreferencesKey("calendar_event_argb")
        val REHEARSAL_ARGB = longPreferencesKey("calendar_rehearsal_argb")
        val CHORD_ARGB = longPreferencesKey("chord_argb")
        val RECENT_COLORS = stringPreferencesKey("recent_colors")
        val CHORD_STYLE = stringPreferencesKey("chord_style")
        val SCROLL_SPEED = floatPreferencesKey("default_scroll_speed")
        val SHEET_FONT = stringPreferencesKey("sheet_font")
        val CHORD_INSTRUMENT = stringPreferencesKey("chord_instrument")
        val SHOW_CHORD_STRIP = booleanPreferencesKey("show_chord_strip")
        val SHEET_COLUMNS = intPreferencesKey("sheet_columns")
        val METRONOME_SOUND = booleanPreferencesKey("metronome_sound")
        val REMINDER = stringPreferencesKey("reminder")
        val LITURGY = booleanPreferencesKey("liturgy")
        val STAGE_BLACK = booleanPreferencesKey("stage_black")
        val COUNT_IN = booleanPreferencesKey("count_in")
        val PEDAL_KEYS = stringPreferencesKey("pedal_keys")
        val PEDAL_HOLD = booleanPreferencesKey("pedal_hold_changes_song")
        val PEDAL_TURN = intPreferencesKey("pedal_turn_percent")
        val PEDAL_HALF = booleanPreferencesKey("pedal_score_half_turn")
        val PEDAL_DEBOUNCE = intPreferencesKey("pedal_debounce_ms")
        val SHOW_DEGREES = booleanPreferencesKey("show_degrees")
        val PDF_NIGHT = booleanPreferencesKey("pdf_night")
        // Chave nova na versão 38: a prévia passou a abrir só ao tocar, então volta ligada para
        // quem tinha desligado a tela dividida antiga.
        val LIBRARY_SPLIT = booleanPreferencesKey("library_preview_on_tap")
        val LYRICS_ONLY = booleanPreferencesKey("lyrics_only")
        val AUTO_BACKUP_URI = stringPreferencesKey("auto_backup_uri")
        val AUTO_BACKUP_INTERVAL = stringPreferencesKey("auto_backup_interval")
        val AUTO_BACKUP_LAST = longPreferencesKey("auto_backup_last")
        val AUTO_BACKUP_ERROR = stringPreferencesKey("auto_backup_error")
        val DRIVE_SYNC = booleanPreferencesKey("drive_sync")
        val DRIVE_SYNC_EMAIL = stringPreferencesKey("drive_sync_email")
        val DRIVE_SYNC_LAST = longPreferencesKey("drive_sync_last")
    }

    /** Configuração e situação do backup automático. */
    val autoBackup: Flow<AutoBackupConfig> = context.dataStore.data.map { prefs ->
        AutoBackupConfig(
            uri = prefs[Keys.AUTO_BACKUP_URI],
            interval = enumOrNull<AutoBackupInterval>(prefs[Keys.AUTO_BACKUP_INTERVAL]) ?: AutoBackupInterval.DAILY,
            lastSuccess = prefs[Keys.AUTO_BACKUP_LAST],
            lastError = prefs[Keys.AUTO_BACKUP_ERROR],
        )
    }

    suspend fun setAutoBackupUri(uri: String?) {
        context.dataStore.edit {
            if (uri == null) it.remove(Keys.AUTO_BACKUP_URI) else it[Keys.AUTO_BACKUP_URI] = uri
            it.remove(Keys.AUTO_BACKUP_ERROR)
        }
    }

    suspend fun setAutoBackupInterval(value: AutoBackupInterval) = put(Keys.AUTO_BACKUP_INTERVAL, value.name)

    suspend fun recordAutoBackup(time: Long?, error: String?) {
        context.dataStore.edit {
            if (time != null) it[Keys.AUTO_BACKUP_LAST] = time
            if (error == null) it.remove(Keys.AUTO_BACKUP_ERROR) else it[Keys.AUTO_BACKUP_ERROR] = error
        }
    }

    val driveSync: Flow<DriveSyncConfig> = context.dataStore.data.map { prefs ->
        DriveSyncConfig(prefs[Keys.DRIVE_SYNC] ?: false, prefs[Keys.DRIVE_SYNC_EMAIL], prefs[Keys.DRIVE_SYNC_LAST])
    }

    suspend fun setDriveSync(enabled: Boolean, email: String?) {
        context.dataStore.edit {
            it[Keys.DRIVE_SYNC] = enabled
            if (email == null) it.remove(Keys.DRIVE_SYNC_EMAIL) else it[Keys.DRIVE_SYNC_EMAIL] = email
            it.remove(Keys.DRIVE_SYNC_LAST)
        }
    }

    suspend fun recordDriveSync(time: Long) {
        context.dataStore.edit { it[Keys.DRIVE_SYNC_LAST] = time }
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            // A tela inteira do aparelho, e não a janela: o tablet com a tela dividida continua apresentador.
            mode = enumOrNull<AppMode>(prefs[Keys.MODE])
                ?: AppMode.defaultFor(Resources.getSystem().configuration.smallestScreenWidthDp),
            sheetFontSize = prefs[Keys.FONT_SIZE] ?: AppSettings.DEFAULT_FONT_SIZE,
            accidentalPreference = enumOrNull<AccidentalPreference>(prefs[Keys.ACCIDENTALS]) ?: AccidentalPreference.AUTO,
            themeMode = enumOrNull<ThemeMode>(prefs[Keys.THEME]) ?: ThemeMode.SYSTEM,
            // Versões antigas guardavam o nome da cor da paleta; as novas, a cor em si.
            accentColor = prefs[Keys.ACCENT_ARGB] ?: (enumOrNull<PaletteColor>(prefs[Keys.ACCENT]) ?: PaletteColor.ORANGE).argb,
            scoreAccentColor = prefs[Keys.SCORE_ACCENT_ARGB]
                ?: prefs[Keys.ACCENT_ARGB] ?: (enumOrNull<PaletteColor>(prefs[Keys.ACCENT]) ?: PaletteColor.ORANGE).argb,
            // Quem ainda não escolheu fica com a cor das cifras, como era antes.
            setlistAccentColor = prefs[Keys.SETLIST_ACCENT_ARGB] ?: prefs[Keys.ACCENT_ARGB] ?: (enumOrNull<PaletteColor>(prefs[Keys.ACCENT]) ?: PaletteColor.ORANGE).argb,
            systemAccentColor = prefs[Keys.SYSTEM_ACCENT_ARGB] ?: prefs[Keys.ACCENT_ARGB] ?: (enumOrNull<PaletteColor>(prefs[Keys.ACCENT]) ?: PaletteColor.ORANGE).argb,
            eventColor = prefs[Keys.EVENT_ARGB] ?: PaletteColor.BLUE.argb,
            rehearsalColor = prefs[Keys.REHEARSAL_ARGB] ?: PaletteColor.GREEN.argb,
            chordColor = prefs[Keys.CHORD_ARGB] ?: enumOrNull<PaletteColor>(prefs[Keys.CHORD_COLOR])?.argb,
            recentColors = decodeColors(prefs[Keys.RECENT_COLORS]),
            chordStyle = enumOrNull<ChordStyle>(prefs[Keys.CHORD_STYLE]) ?: ChordStyle.COLOR,
            defaultScrollSpeed = prefs[Keys.SCROLL_SPEED] ?: AppSettings.DEFAULT_SCROLL_SPEED,
            sheetFont = enumOrNull<SheetFont>(prefs[Keys.SHEET_FONT]) ?: SheetFont.ROBOTO_MONO,
            chordInstrument = enumOrNull<ChordInstrument>(prefs[Keys.CHORD_INSTRUMENT]) ?: ChordInstrument.VIOLAO,
            showChordStrip = prefs[Keys.SHOW_CHORD_STRIP] ?: true,
            sheetColumns = (prefs[Keys.SHEET_COLUMNS] ?: 1).coerceIn(1, AppSettings.MAX_COLUMNS),
            metronomeSound = prefs[Keys.METRONOME_SOUND] ?: true,
            reminder = enumOrNull<ReminderTime>(prefs[Keys.REMINDER]) ?: ReminderTime.OFF,
            liturgy = prefs[Keys.LITURGY] ?: true,
            stageBlack = prefs[Keys.STAGE_BLACK] ?: false,
            countIn = prefs[Keys.COUNT_IN] ?: true,
            pedal = PedalConfig(
                keys = PedalConfig.decodeKeys(prefs[Keys.PEDAL_KEYS]),
                holdChangesSong = prefs[Keys.PEDAL_HOLD] ?: false,
                turnPercent = (prefs[Keys.PEDAL_TURN] ?: 85).coerceIn(30, 100),
                scoreHalfTurn = prefs[Keys.PEDAL_HALF] ?: false,
                debounceMs = (prefs[Keys.PEDAL_DEBOUNCE] ?: 300).coerceIn(0, 2000),
            ),
            showDegrees = prefs[Keys.SHOW_DEGREES] ?: false,
            pdfNight = prefs[Keys.PDF_NIGHT] ?: false,
            librarySplit = prefs[Keys.LIBRARY_SPLIT] ?: true,
            lyricsOnly = prefs[Keys.LYRICS_ONLY] ?: false,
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

    suspend fun setReminder(value: ReminderTime) = put(Keys.REMINDER, value.name)

    suspend fun setLiturgy(value: Boolean) {
        context.dataStore.edit { it[Keys.LITURGY] = value }
    }

    suspend fun setStageBlack(value: Boolean) {
        context.dataStore.edit { it[Keys.STAGE_BLACK] = value }
    }

    suspend fun setCountIn(value: Boolean) {
        context.dataStore.edit { it[Keys.COUNT_IN] = value }
    }

    suspend fun setMetronomeSound(value: Boolean) {
        context.dataStore.edit { it[Keys.METRONOME_SOUND] = value }
    }

    suspend fun setPedalKeys(keys: Map<Int, PedalAction>) {
        context.dataStore.edit { it[Keys.PEDAL_KEYS] = PedalConfig(keys = keys).encodeKeys() }
    }

    suspend fun setPedalHold(value: Boolean) {
        context.dataStore.edit { it[Keys.PEDAL_HOLD] = value }
    }

    suspend fun setPedalTurnPercent(value: Int) {
        context.dataStore.edit { it[Keys.PEDAL_TURN] = value.coerceIn(30, 100) }
    }

    suspend fun setScoreHalfTurn(value: Boolean) {
        context.dataStore.edit { it[Keys.PEDAL_HALF] = value }
    }

    suspend fun setPedalDebounce(value: Int) {
        context.dataStore.edit { it[Keys.PEDAL_DEBOUNCE] = value.coerceIn(0, 2000) }
    }

    suspend fun setLibrarySplit(value: Boolean) {
        context.dataStore.edit { it[Keys.LIBRARY_SPLIT] = value }
    }

    suspend fun setLyricsOnly(value: Boolean) {
        context.dataStore.edit { it[Keys.LYRICS_ONLY] = value }
    }

    suspend fun setPdfNight(value: Boolean) {
        context.dataStore.edit { it[Keys.PDF_NIGHT] = value }
    }

    suspend fun setShowDegrees(value: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_DEGREES] = value }
    }

    suspend fun setShowChordStrip(value: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_CHORD_STRIP] = value }
    }
    suspend fun setMode(value: AppMode) = put(Keys.MODE, value.name)
    suspend fun setThemeMode(value: ThemeMode) = put(Keys.THEME, value.name)
    suspend fun setAccentColor(value: Long) {
        context.dataStore.edit { it[Keys.ACCENT_ARGB] = value; pushRecent(it, value) }
    }

    suspend fun setScoreAccentColor(value: Long) {
        context.dataStore.edit { it[Keys.SCORE_ACCENT_ARGB] = value; pushRecent(it, value) }
    }

    suspend fun setSetlistAccentColor(value: Long) {
        context.dataStore.edit { it[Keys.SETLIST_ACCENT_ARGB] = value; pushRecent(it, value) }
    }

    suspend fun setEventColor(value: Long) {
        context.dataStore.edit { it[Keys.EVENT_ARGB] = value; pushRecent(it, value) }
    }

    suspend fun setRehearsalColor(value: Long) {
        context.dataStore.edit { it[Keys.REHEARSAL_ARGB] = value; pushRecent(it, value) }
    }

    suspend fun setSystemAccentColor(value: Long) {
        context.dataStore.edit { it[Keys.SYSTEM_ACCENT_ARGB] = value; pushRecent(it, value) }
    }

    /** Guarda uma cor escolhida fora das configurações (pasta, separador) entre as recentes. */
    suspend fun rememberColor(value: Long) {
        context.dataStore.edit { pushRecent(it, value) }
    }

    private fun pushRecent(prefs: androidx.datastore.preferences.core.MutablePreferences, value: Long) {
        prefs[Keys.RECENT_COLORS] = encodeColors(recentWith(decodeColors(prefs[Keys.RECENT_COLORS]), value))
    }
    suspend fun setChordStyle(value: ChordStyle) = put(Keys.CHORD_STYLE, value.name)

    suspend fun setChordColor(value: Long?) {
        context.dataStore.edit {
            it.remove(Keys.CHORD_COLOR)
            if (value == null) it.remove(Keys.CHORD_ARGB) else { it[Keys.CHORD_ARGB] = value; pushRecent(it, value) }
        }
    }

    private suspend fun put(key: Preferences.Key<String>, value: String) {
        context.dataStore.edit { it[key] = value }
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } }
}

/** Quantas cores recentes aparecem antes das cores padrão. */
const val RECENT_COLOR_COUNT = 3

/** Põe [value] na frente das recentes, sem repetir, guardando no máximo [RECENT_COLOR_COUNT]. */
fun recentWith(recent: List<Long>, value: Long): List<Long> =
    (listOf(value) + recent.filter { it != value }).take(RECENT_COLOR_COUNT)

fun encodeColors(colors: List<Long>): String = colors.joinToString(",") { java.lang.Long.toHexString(it) }

fun decodeColors(text: String?): List<Long> =
    text.orEmpty().split(',').mapNotNull { it.trim().takeIf(String::isNotEmpty)?.toLongOrNull(16) }.take(RECENT_COLOR_COUNT)
