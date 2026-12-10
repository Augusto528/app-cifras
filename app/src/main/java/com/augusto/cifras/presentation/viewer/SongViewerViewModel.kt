package com.augusto.cifras.presentation.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.music.AccidentalPreference
import com.augusto.cifras.domain.music.Transposer
import com.augusto.cifras.domain.repository.SongRepository
import com.augusto.cifras.settings.AppSettings
import com.augusto.cifras.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SongViewerUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val song: Song? = null,
    /** Conteúdo já transposto, pronto para desenhar. */
    val content: SongContent = SongContent.EMPTY,
    val transposeSteps: Int = 0,
    val displayedKey: String? = null,
    val settings: AppSettings = AppSettings(),
)

class SongViewerViewModel(
    private val songId: String,
    private val songs: SongRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<SongViewerUiState> =
        combine(songs.observeSong(songId), settingsRepository.settings) { song, settings ->
            if (song == null) {
                SongViewerUiState(isLoading = false, notFound = true, settings = settings)
            } else {
                val steps = Transposer.normalizeSteps(song.transposeSteps)
                val flats = preferFlats(song, steps, settings.accidentalPreference)
                SongViewerUiState(
                    isLoading = false,
                    song = song,
                    content = Transposer.transposeContent(song.content, steps, flats),
                    transposeSteps = steps,
                    displayedKey = Transposer.transposeKey(song.originalKey, steps, settings.accidentalPreference)
                        ?: song.originalKey,
                    settings = settings,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SongViewerUiState())

    /** Sem tom informado, usa a preferência ou o primeiro acorde da música para decidir a grafia. */
    private fun preferFlats(song: Song, steps: Int, pref: AccidentalPreference): Boolean {
        val key = song.originalKey ?: firstChordAsKey(song.content)
        return Transposer.preferFlatsFor(key, steps, pref)
    }

    private fun firstChordAsKey(content: SongContent): String? =
        content.sections.asSequence()
            .flatMap { it.lines.asSequence() }
            .filterIsInstance<com.augusto.cifras.domain.model.ChordLyricLine>()
            .flatMap { it.segments.asSequence() }
            .mapNotNull { com.augusto.cifras.domain.music.ChordParser.parse(it.chord) }
            .firstOrNull()
            ?.let { it.root.toString() + if (it.isMinor) "m" else "" }

    fun transposeBy(delta: Int) {
        val current = uiState.value.transposeSteps
        setSteps(Transposer.normalizeSteps(current + delta))
    }

    fun resetTranspose() = setSteps(0)

    private fun setSteps(steps: Int) {
        viewModelScope.launch { songs.setTransposeSteps(songId, steps) }
    }

    fun changeFontSize(delta: Float) {
        val size = uiState.value.settings.sheetFontSize + delta
        viewModelScope.launch { settingsRepository.setSheetFontSize(size) }
    }

    fun toggleFavorite() {
        val song = uiState.value.song ?: return
        viewModelScope.launch { songs.setFavorite(song.id, !song.isFavorite) }
    }

    fun cycleAccidentals() {
        val next = when (uiState.value.settings.accidentalPreference) {
            AccidentalPreference.AUTO -> AccidentalPreference.SHARPS
            AccidentalPreference.SHARPS -> AccidentalPreference.FLATS
            AccidentalPreference.FLATS -> AccidentalPreference.AUTO
        }
        viewModelScope.launch { settingsRepository.setAccidentalPreference(next) }
    }
}
