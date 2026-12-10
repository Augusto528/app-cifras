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

data class AppSettings(
    val sheetFontSize: Float = DEFAULT_FONT_SIZE,
    val accidentalPreference: AccidentalPreference = AccidentalPreference.AUTO,
) {
    companion object {
        const val DEFAULT_FONT_SIZE = 18f
        const val MIN_FONT_SIZE = 12f
        const val MAX_FONT_SIZE = 40f
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val FONT_SIZE = floatPreferencesKey("sheet_font_size")
        val ACCIDENTALS = stringPreferencesKey("accidental_preference")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            sheetFontSize = prefs[Keys.FONT_SIZE] ?: AppSettings.DEFAULT_FONT_SIZE,
            accidentalPreference = prefs[Keys.ACCIDENTALS]
                ?.let { runCatching { AccidentalPreference.valueOf(it) }.getOrNull() }
                ?: AccidentalPreference.AUTO,
        )
    }

    suspend fun setSheetFontSize(size: Float) {
        context.dataStore.edit {
            it[Keys.FONT_SIZE] = size.coerceIn(AppSettings.MIN_FONT_SIZE, AppSettings.MAX_FONT_SIZE)
        }
    }

    suspend fun setAccidentalPreference(value: AccidentalPreference) {
        context.dataStore.edit { it[Keys.ACCIDENTALS] = value.name }
    }
}
