package com.augusto.cifras.presentation.viewer

import com.augusto.cifras.presentation.setlists.SetlistAdder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.domain.model.Setlist
import com.augusto.cifras.data.repository.ScoreRepository
import com.augusto.cifras.domain.model.SetlistEntry
import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.music.AccidentalPreference
import com.augusto.cifras.domain.music.ChordParser
import com.augusto.cifras.domain.music.Transposer
import com.augusto.cifras.domain.repository.SetlistRepository
import com.augusto.cifras.domain.repository.SongRepository
import com.augusto.cifras.settings.AppSettings
import com.augusto.cifras.domain.model.SongInk
import kotlinx.coroutines.flow.distinctUntilChanged
import com.augusto.cifras.settings.ChordInstrument
import com.augusto.cifras.domain.chords.SongChords
import com.augusto.cifras.settings.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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
    /** Preenchido quando a música é tocada dentro de um repertório. */
    val setlist: SetlistPosition? = null,
    /** Velocidade de rolagem desta música (ou a padrão), de 1 a 20. */
    val scrollSpeed: Float = AppSettings.DEFAULT_SCROLL_SPEED,
    /** Acordes da música no tom exibido, na ordem em que aparecem. */
    val chords: List<String> = emptyList(),
    /** Tom de referência (o original, ou o primeiro acorde) para o seletor de tom. */
    val baseKey: String? = null,
    /** Capotraste que você vai usar (0 = sem capo). */
    val playCapo: Int = 0,
    /** Tom das formas tocadas com o capo, quando há capo. */
    val shapeKey: String? = null,
    /** Preenchido quando o item atual é uma partitura em PDF (aí [song] fica nulo). */
    val score: Score? = null,
    /** Tocando num repertório: tom e capo mudados aqui valem só para este repertório. */
    val setlistKey: Boolean = false,
    /** Este item do repertório tem tom ou capo próprios. */
    val hasSetlistOverride: Boolean = false,
)

data class SetlistPosition(val name: String, val index: Int, val total: Int) {
    val hasPrevious: Boolean get() = index > 0
    val hasNext: Boolean get() = index < total - 1
}

@OptIn(ExperimentalCoroutinesApi::class)
class SongViewerViewModel(
    initialSongId: String?,
    private val setlistId: String?,
    startIndex: Int,
    private val songs: SongRepository,
    private val scores: ScoreRepository,
    private val setlists: SetlistRepository,
    private val settingsRepository: SettingsRepository,
    initialScoreId: String? = null,
) : ViewModel() {

    /** Item aberto: uma cifra ou uma partitura. */
    private data class ItemRef(val songId: String?, val scoreId: String?)
    private data class Loaded(val song: Song?, val score: Score?)

    private val entries: Flow<List<SetlistEntry>> =
        if (setlistId == null) flowOf(emptyList()) else setlists.observeEntries(setlistId)
    private val setlistName: Flow<String?> =
        if (setlistId == null) flowOf(null) else setlists.observeName(setlistId)

    private val index = MutableStateFlow(startIndex)

    /** Item atual: o da rota, ou o da posição atual no repertório. */
    private val currentItem: Flow<ItemRef> = combine(entries, index) { list, i ->
        list.getOrNull(i)?.let { ItemRef(it.songId, it.scoreId) } ?: ItemRef(initialSongId, initialScoreId)
    }.distinctUntilChanged()

    private val loaded: Flow<Loaded> = currentItem.flatMapLatest { ref ->
        when {
            ref.scoreId != null -> scores.observe(ref.scoreId).map { Loaded(null, it) }
            ref.songId != null -> songs.observeSong(ref.songId).map { Loaded(it, null) }
            else -> flowOf(Loaded(null, null))
        }
    }

    private val position: Flow<SetlistPosition?> = combine(setlistName, entries, index) { name, list, i ->
        if (setlistId == null || name == null || list.isEmpty()) null
        else SetlistPosition(name, i.coerceIn(0, list.lastIndex), list.size)
    }

    val allSetlists: StateFlow<List<Setlist>> = setlists.observeSetlists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Item atual do repertório, com o tom e o capo próprios dele. */
    private val currentEntry: Flow<SetlistEntry?> = combine(entries, index) { list, i -> list.getOrNull(i) }

    val uiState: StateFlow<SongViewerUiState> =
        combine(
            loaded,
            settingsRepository.settings,
            position,
            currentEntry,
        ) { item, settings, pos, entry ->
            val song = item.song
            if (item.score != null) {
                SongViewerUiState(isLoading = false, score = item.score, settings = settings, setlist = pos)
            } else if (song == null) {
                SongViewerUiState(isLoading = false, notFound = true, settings = settings, setlist = pos)
            } else {
                // No repertório, o item pode ter tom e capo próprios.
                val ownEntry = entry?.takeIf { it.songId == song.id }
                val steps = Transposer.normalizeSteps(ownEntry?.transposeSteps ?: song.transposeSteps)
                val playCapo = ownEntry?.playCapo ?: song.effectivePlayCapo
                // Capotraste inteligente: o tom real fica; os acordes viram as formas com o capo.
                val capoShift = song.capo - playCapo
                val shown = Transposer.normalizeSteps(steps + capoShift)
                val flats = preferFlats(song, shown, settings.accidentalPreference)
                val content = Transposer.transposeContent(song.content, shown, flats)
                val realKey = Transposer.transposeKey(song.originalKey, steps, settings.accidentalPreference)
                    ?: song.originalKey
                SongViewerUiState(
                    isLoading = false,
                    song = song,
                    content = content,
                    chords = SongChords.of(content),
                    baseKey = song.originalKey ?: firstChordAsKey(song.content),
                    transposeSteps = steps,
                    playCapo = playCapo,
                    setlistKey = ownEntry != null,
                    hasSetlistOverride = ownEntry?.hasOverride == true,
                    shapeKey = if (playCapo > 0) {
                        Transposer.transposeKey(realKey, -playCapo, settings.accidentalPreference)
                    } else null,
                    displayedKey = Transposer.transposeKey(song.originalKey, steps, settings.accidentalPreference)
                        ?: song.originalKey,
                    settings = settings,
                    setlist = pos,
                    scrollSpeed = song.scrollSpeed ?: settings.defaultScrollSpeed,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SongViewerUiState())

    fun next() {
        val pos = uiState.value.setlist ?: return
        if (pos.hasNext) index.value = pos.index + 1
    }

    fun previous() {
        val pos = uiState.value.setlist ?: return
        if (pos.hasPrevious) index.value = pos.index - 1
    }

    val adder = SetlistAdder(setlists, viewModelScope)

    fun addToSetlist(targetSetlistId: String) {
        val song = uiState.value.song ?: return
        adder.add(targetSetlistId, listOf(song.id), emptyList())
    }

    fun createSetlistWith(name: String) {
        val song = uiState.value.song ?: return
        viewModelScope.launch {
            val id = setlists.create(name)
            setlists.addSongs(id, listOf(song.id))
        }
    }

    /** Sem tom informado, usa a preferência ou o primeiro acorde da música para decidir a grafia. */
    private fun preferFlats(song: Song, steps: Int, pref: AccidentalPreference): Boolean {
        val key = song.originalKey ?: firstChordAsKey(song.content)
        return Transposer.preferFlatsFor(key, steps, pref)
    }

    private fun firstChordAsKey(content: SongContent): String? =
        content.sections.asSequence()
            .flatMap { it.lines.asSequence() }
            .filterIsInstance<ChordLyricLine>()
            .flatMap { it.segments.asSequence() }
            .mapNotNull { ChordParser.parse(it.chord) }
            .firstOrNull()
            ?.let { it.root.toString() + if (it.isMinor) "m" else "" }

    fun transposeBy(delta: Int) {
        val current = uiState.value.transposeSteps
        setSteps(Transposer.normalizeSteps(current + delta))
    }

    fun resetTranspose() = setSteps(0)

    fun setTranspose(steps: Int) = setSteps(Transposer.normalizeSteps(steps))

    private fun setSteps(steps: Int) {
        val id = uiState.value.song?.id ?: return
        val entry = entryForCurrentSong()
        viewModelScope.launch {
            if (entry != null) setlists.setEntryTranspose(entry.entryId, steps) else songs.setTransposeSteps(id, steps)
        }
    }

    /** Item do repertório da música aberta, se ela está sendo tocada num repertório. */
    private fun entryForCurrentSong(): SetlistEntry? {
        if (setlistId == null) return null
        val song = uiState.value.song ?: return null
        return lastEntries.getOrNull(index.value)?.takeIf { it.songId == song.id }
    }

    private var lastEntries: List<SetlistEntry> = emptyList()

    /** Volta este item do repertório ao tom e ao capo salvos na música. */
    fun clearSetlistKey() {
        val entry = entryForCurrentSong() ?: return
        viewModelScope.launch {
            setlists.setEntryTranspose(entry.entryId, null)
            setlists.setEntryCapo(entry.entryId, null)
        }
    }

    fun changeScrollSpeed(delta: Float) {
        val song = uiState.value.song ?: return
        val speed = (uiState.value.scrollSpeed + delta)
            .coerceIn(AppSettings.MIN_SCROLL_SPEED, AppSettings.MAX_SCROLL_SPEED)
        viewModelScope.launch { songs.setScrollSpeed(song.id, speed) }
    }

    fun changeFontSize(delta: Float) {
        val size = uiState.value.settings.sheetFontSize + delta
        viewModelScope.launch { settingsRepository.setSheetFontSize(size) }
    }

    init {
        viewModelScope.launch { entries.collect { lastEntries = it } }
        // Guarda quando cada música foi aberta, para a linha de recentes da biblioteca.
        viewModelScope.launch {
            currentItem.collect { ref ->
                ref.songId?.let { songs.markOpened(it, System.currentTimeMillis()) }
                ref.scoreId?.let { scores.markOpened(it) }
            }
        }
    }

    fun setPlayCapo(capo: Int) {
        val song = uiState.value.song ?: return
        val entry = entryForCurrentSong()
        viewModelScope.launch {
            if (entry != null) setlists.setEntryCapo(entry.entryId, capo.coerceIn(0, 12))
            else songs.setPlayCapo(song.id, capo.coerceIn(0, 12))
        }
    }

    fun setBpm(bpm: Int?) {
        val song = uiState.value.song ?: return
        viewModelScope.launch { songs.setBpm(song.id, bpm?.coerceIn(20, 300)) }
    }

    fun setDuration(seconds: Int?) {
        val song = uiState.value.song ?: return
        viewModelScope.launch { songs.setDuration(song.id, seconds) }
    }

    fun setInk(ink: SongInk) {
        val song = uiState.value.song ?: return
        viewModelScope.launch { songs.setInk(song.id, ink) }
    }

    /** Anotações da S Pen numa página da partitura. */
    fun setScoreInk(page: Int, strokes: List<com.augusto.cifras.domain.model.InkStroke>) {
        val score = uiState.value.score ?: return
        viewModelScope.launch { scores.setInk(score.id, score.ink.with(page, strokes)) }
    }

    fun setScorePage(page: Int) {
        val score = uiState.value.score ?: return
        viewModelScope.launch { scores.setLastPage(score.id, page) }
    }

    fun setScoreCrop(crop: Boolean) {
        val score = uiState.value.score ?: return
        viewModelScope.launch { scores.setCropMargins(score.id, crop) }
    }

    fun toggleFavorite() {
        val song = uiState.value.song ?: return
        viewModelScope.launch { songs.setFavorite(song.id, !song.isFavorite) }
    }

    /** Alterna entre 1, 2 e 3 colunas. */
    fun cycleColumns() {
        val next = uiState.value.settings.sheetColumns % AppSettings.MAX_COLUMNS + 1
        viewModelScope.launch { settingsRepository.setSheetColumns(next) }
    }

    fun toggleChordStrip() {
        val show = !uiState.value.settings.showChordStrip
        viewModelScope.launch { settingsRepository.setShowChordStrip(show) }
    }

    /** Só é chamado fora do modo palco. */
    fun setChordInstrument(instrument: ChordInstrument) {
        viewModelScope.launch { settingsRepository.setChordInstrument(instrument) }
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
