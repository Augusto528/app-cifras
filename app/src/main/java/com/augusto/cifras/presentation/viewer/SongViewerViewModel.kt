package com.augusto.cifras.presentation.viewer

import com.augusto.cifras.domain.music.TextNormalizer
import com.augusto.cifras.data.repository.FolderRepository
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

/** Próximo item do repertório e o que muda até ele (tom, capo). */
data class NextItem(val title: String, val change: String?)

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
    /** Lembrete deste item no repertório. */
    val entryNote: String? = null,
    /** Partes recolhidas salvas neste item do repertório; nulo fora de repertório. */
    val entryCollapsed: Set<Int>? = null,
    /** Título do próximo item do repertório ou da pasta. */
    val next: NextItem? = null,
    /** Versões desta música (a principal primeiro); vazia quando só existe uma. */
    val versions: List<Song> = emptyList(),
    /** Tocando uma pasta em sequência (e não um repertório). */
    val playingFolder: Boolean = false,
    /** Cifra ligada à partitura aberta (para alternar), ou partitura ligada à cifra aberta. */
    val linkedSongId: String? = null,
    val linkedScoreId: String? = null,
) {
    /** Dá para alternar entre cifra e partitura deste item. */
    val hasLinked: Boolean get() = linkedSongId != null || linkedScoreId != null
}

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
    /** Toca as músicas e partituras desta pasta em sequência, em ordem alfabética. */
    private val folderId: String? = null,
    private val folders: FolderRepository? = null,
) : ViewModel() {

    /** Item aberto: uma cifra ou uma partitura. */
    private data class ItemRef(val songId: String?, val scoreId: String?)
    private data class Loaded(
        val song: Song?,
        val score: Score?,
        val linkedSongId: String? = null,
        val linkedScoreId: String? = null,
    )

    /**
     * Preferência ao alternar cifra e partitura ligadas: verdadeiro mostra a partitura, falso a
     * cifra, nulo o que o item é. Vale para os próximos itens do repertório também.
     */
    private val preferScore = MutableStateFlow<Boolean?>(null)

    private val entries: Flow<List<SetlistEntry>> = when {
        // Separadores aparecem na lista do repertório, mas não ao tocar.
        setlistId != null -> setlists.observeEntries(setlistId).map { list -> list.filter { !it.isSeparator } }
        folderId != null && folders != null -> combine(
            folders.observeLinks(), songs.observeSummaries(), scores.observeAll(),
        ) { links, songList, scoreList ->
            val songIds = links.songsIn(folderId)
            val scoreIds = links.scoresIn(folderId)
            (songList.filter { it.id in songIds }.map { SetlistEntry(0, 0, it.id, it.title, it.artist, it.originalKey) } +
                scoreList.filter { it.id in scoreIds }.map { SetlistEntry(0, 0, null, it.title, it.artist, null, it.id) })
                .sortedBy { TextNormalizer.normalize(it.title) }
                .mapIndexed { i, e -> e.copy(entryId = -1L - i, position = i) }
        }
        else -> flowOf(emptyList())
    }
    private val setlistName: Flow<String?> = when {
        setlistId != null -> setlists.observeName(setlistId)
        folderId != null && folders != null -> folders.observeAll().map { list -> list.firstOrNull { it.id == folderId }?.name }
        else -> flowOf(null)
    }

    /** Versão escolhida fora de um repertório (no repertório, a versão fica no item). */
    private val chosenVersion = MutableStateFlow<String?>(null)

    private val index = MutableStateFlow(startIndex)

    /** Item atual: o da rota, ou o da posição atual no repertório. */
    private val currentItem: Flow<ItemRef> = combine(entries, index, chosenVersion) { list, i, version ->
        val ref = list.getOrNull(i)?.let { ItemRef(it.songId, it.scoreId) } ?: ItemRef(initialSongId, initialScoreId)
        if (version != null && ref.songId != null && setlistId == null) ref.copy(songId = version) else ref
    }.distinctUntilChanged()

    private val loaded: Flow<Loaded> = combine(currentItem, preferScore) { ref, pref -> ref to pref }.flatMapLatest { (ref, pref) ->
        when {
            ref.scoreId != null -> songs.observeSongForScore(ref.scoreId).flatMapLatest { partner ->
                if (pref == false && partner != null) songs.observeSong(partner.id).map { Loaded(it, null, linkedScoreId = ref.scoreId) }
                else scores.observe(ref.scoreId).map { Loaded(null, it, linkedSongId = partner?.id) }
            }
            ref.songId != null -> songs.observeSong(ref.songId).flatMapLatest { song ->
                val linked = song?.scoreId
                if (pref == true && linked != null) {
                    scores.observe(linked).map { sc -> if (sc == null) Loaded(song, null) else Loaded(null, sc, linkedSongId = song?.id) }
                } else {
                    // A partitura ligada pode ter sido excluída: só oferece a troca se ela existir.
                    (linked?.let { scores.observe(it) } ?: flowOf(null)).map { sc -> Loaded(song, null, linkedScoreId = sc?.id) }
                }
            }
            else -> flowOf(Loaded(null, null))
        }
    }

    /** Troca entre a cifra e a partitura ligadas (botão ou pedal). */
    fun toggleLinked() {
        val state = uiState.value
        if (!state.hasLinked) return
        preferScore.value = state.score == null
    }

    /** Liga (ou desliga, com nulo) uma partitura a esta cifra. */
    fun setLinkedScore(scoreId: String?) {
        val song = uiState.value.song ?: return
        viewModelScope.launch { songs.setScoreLink(song.id, scoreId) }
    }

    fun setAudio(uri: String?) {
        val song = uiState.value.song ?: return
        viewModelScope.launch { songs.setAudioUri(song.id, uri) }
    }

    fun toggleLyricsOnly() {
        val on = !uiState.value.settings.lyricsOnly
        viewModelScope.launch { settingsRepository.setLyricsOnly(on) }
    }

    fun restoreHistory(id: Long) {
        viewModelScope.launch { songs.restoreHistory(id) }
    }

    private val position: Flow<SetlistPosition?> = combine(setlistName, entries, index) { name, list, i ->
        if ((setlistId == null && folderId == null) || name == null || list.isEmpty()) null
        else SetlistPosition(name, i.coerceIn(0, list.lastIndex), list.size)
    }

    val allSetlists: StateFlow<List<Setlist>> = setlists.observeSetlists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Item atual do repertório, com o tom e o capo próprios dele. */
    private val currentEntry: Flow<SetlistEntry?> = combine(entries, index) { list, i ->
        if (setlistId == null) null else list.getOrNull(i)
    }

    /** Item seguinte, para o aviso no fim da música. */
    private val nextItem: Flow<NextItem?> = combine(entries, index) { list, i ->
        list.getOrNull(i + 1)?.let { next -> NextItem(next.title, if (setlistId == null) null else list.getOrNull(i)?.let(next::changeFrom)) }
    }

    private val versions: Flow<List<Song>> = loaded.flatMapLatest { item ->
        val song = item.song ?: return@flatMapLatest flowOf(emptyList())
        songs.observeVersions(song.versionRoot).map { if (it.size > 1) it else emptyList() }
    }

    private data class Extras(val next: NextItem?, val versions: List<Song>)
    private val extras: Flow<Extras> = combine(nextItem, versions) { n, v -> Extras(n, v) }

    val uiState: StateFlow<SongViewerUiState> =
        combine(
            loaded,
            settingsRepository.settings,
            position,
            currentEntry,
            extras,
        ) { item, settings, pos, entry, extra ->
            val song = item.song
            if (item.score != null) {
                SongViewerUiState(
                    isLoading = false, score = item.score, settings = settings, setlist = pos,
                    entryNote = entry?.note, next = extra.next, playingFolder = folderId != null,
                    linkedSongId = item.linkedSongId,
                )
            } else if (song == null && setlistId != null && pos == null) {
                // Repertório ainda carregando: sem item, nada a mostrar além da espera.
                SongViewerUiState(isLoading = true, settings = settings)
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
                    // Graus (I, IV, V...) no lugar dos acordes, se ligado nas configurações.
                    content = if (settings.showDegrees) {
                        val shownKey = Transposer.transposeKey(song.originalKey ?: firstChordAsKey(song.content), shown, settings.accidentalPreference)
                        com.augusto.cifras.domain.music.Degrees.applyTo(content, shownKey)
                    } else content,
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
                    entryNote = entry?.note,
                    entryCollapsed = ownEntry?.collapsed,
                    next = extra.next,
                    versions = extra.versions,
                    playingFolder = folderId != null,
                    linkedScoreId = item.linkedScoreId,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SongViewerUiState())

    fun next() {
        val pos = uiState.value.setlist ?: return
        if (pos.hasNext) { chosenVersion.value = null; index.value = pos.index + 1 }
    }

    fun previous() {
        val pos = uiState.value.setlist ?: return
        if (pos.hasPrevious) { chosenVersion.value = null; index.value = pos.index - 1 }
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

    fun setScoreMarkers(markers: List<com.augusto.cifras.domain.model.ScoreMarker>) {
        val score = uiState.value.score ?: return
        viewModelScope.launch { scores.setMarkers(score.id, markers) }
    }

    fun setStudyStatus(status: com.augusto.cifras.domain.model.StudyStatus?) {
        val song = uiState.value.song ?: return
        viewModelScope.launch { songs.setStudyStatus(song.id, status) }
    }

    fun setScoreOrder(order: List<Int>) {
        val score = uiState.value.score ?: return
        viewModelScope.launch { scores.setPageOrder(score.id, order) }
    }

    fun setScoreCrop(crop: Boolean) {
        val score = uiState.value.score ?: return
        viewModelScope.launch { scores.setCropMargins(score.id, crop) }
    }

    /** Abre outra versão; no repertório, a troca fica gravada neste item. */
    fun openVersion(songId: String) {
        val entry = entryForCurrentSong()
        if (entry != null) {
            viewModelScope.launch {
                setlists.setEntrySong(entry.entryId, songId)
                // Tom e capo do item eram da versão anterior.
                setlists.setEntryTranspose(entry.entryId, null)
                setlists.setEntryCapo(entry.entryId, null)
            }
        } else {
            chosenVersion.value = songId
        }
    }

    /** Copia a música aberta como nova versão e já abre a cópia. */
    fun createVersion(name: String, onCreated: (String) -> Unit = {}) {
        val song = uiState.value.song ?: return
        viewModelScope.launch {
            val copy = songs.createVersion(song.id, name, java.util.UUID.randomUUID().toString(), System.currentTimeMillis())
                ?: return@launch
            if (entryForCurrentSong() == null) chosenVersion.value = copy.id
            onCreated(copy.id)
        }
    }

    fun renameVersion(songId: String, name: String?) {
        viewModelScope.launch { songs.renameVersion(songId, name) }
    }

    fun makeMainVersion(songId: String) {
        viewModelScope.launch { songs.makeMainVersion(songId) }
    }

    fun setEntryNote(note: String?) {
        if (setlistId == null) return
        val i = index.value
        val entry = lastEntries.getOrNull(i) ?: return
        viewModelScope.launch { setlists.setEntryNote(entry.entryId, note) }
    }

    fun setPdfNight(on: Boolean) {
        viewModelScope.launch { settingsRepository.setPdfNight(on) }
    }

    fun toggleDegrees() {
        val show = !uiState.value.settings.showDegrees
        viewModelScope.launch { settingsRepository.setShowDegrees(show) }
    }

    /** A música aberta, no tom e capo de agora, com a partitura ligada, para o PDF. */
    suspend fun exportSong(mode: com.augusto.cifras.domain.export.ExportMode): com.augusto.cifras.data.export.ExportJob? {
        val state = uiState.value
        val song = state.song ?: return null
        val item = com.augusto.cifras.data.export.ExportBuilder.song(
            song, state.transposeSteps, state.playCapo, state.settings.accidentalPreference,
        )
        val score = song.scoreId?.let { scores.get(it) }
            ?.let { com.augusto.cifras.data.export.PdfItem.ScoreItem(it.title, scores.fileOf(it), it.ink) }
        return com.augusto.cifras.data.export.ExportJob(song.title, null, listOf(com.augusto.cifras.data.export.PdfItem.SongItem(item, score)))
    }

    private val _collapsed = MutableStateFlow<Map<String, Set<Int>>>(emptyMap())

    /** Partes recolhidas de cada música aberta nesta tela (valem até sair dela). */
    val collapsed: StateFlow<Map<String, Set<Int>>> = _collapsed

    fun toggleSection(songId: String, key: Int) {
        // Num repertório, fica salvo no item; fora dele, vale só enquanto a música está aberta.
        val entry = entryForCurrentSong()?.takeIf { it.songId == songId }
        if (entry != null) {
            val now = entry.collapsed
            val next = if (key in now) now - key else now + key
            lastEntries = lastEntries.map { if (it.entryId == entry.entryId) it.copy(collapsed = next) else it }
            viewModelScope.launch { setlists.setEntryCollapsed(entry.entryId, next) }
            return
        }
        val now = _collapsed.value[songId].orEmpty()
        _collapsed.value = _collapsed.value + (songId to (if (key in now) now - key else now + key))
    }

    /** Dá outro nome à etiqueta de uma parte (fica salvo na música). */
    fun renameSection(index: Int, label: String) {
        val song = uiState.value.song ?: return
        val renamed = com.augusto.cifras.domain.model.SectionFolding.rename(song.content, index, label)
        if (renamed == song.content) return
        viewModelScope.launch {
            val fresh = songs.getSong(song.id) ?: return@launch
            songs.save(fresh.copy(content = com.augusto.cifras.domain.model.SectionFolding.rename(fresh.content, index, label), updatedAt = System.currentTimeMillis()))
        }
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
