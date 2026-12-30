package com.augusto.cifras.presentation.setlists

import kotlinx.coroutines.flow.first
import com.augusto.cifras.domain.music.AccidentalPreference
import com.augusto.cifras.data.export.PdfItem
import com.augusto.cifras.data.export.ExportBuilder
import com.augusto.cifras.data.export.ExportJob
import com.augusto.cifras.domain.export.ExportMode
import com.augusto.cifras.settings.SettingsRepository
import com.augusto.cifras.data.repository.Deletions
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.data.repository.ScoreRepository
import com.augusto.cifras.domain.model.Setlist
import com.augusto.cifras.domain.model.SetlistEntry
import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.domain.repository.SetlistRepository
import com.augusto.cifras.domain.repository.SongRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SetlistsUiState(val isLoading: Boolean = true, val setlists: List<Setlist> = emptyList())

class SetlistsViewModel(
    private val repository: SetlistRepository,
    private val deletions: Deletions? = null,
) : ViewModel() {
    val uiState: StateFlow<SetlistsUiState> = repository.observeSetlists()
        .map { SetlistsUiState(isLoading = false, setlists = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetlistsUiState())

    fun create(name: String, onCreated: (String) -> Unit = {}) {
        if (name.isBlank()) return
        viewModelScope.launch { onCreated(repository.create(name)) }
    }

    fun rename(id: String, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.rename(id, name) }
    }

    fun delete(id: String) {
        viewModelScope.launch { deletions?.deleteSetlist(id) ?: repository.delete(id) }
    }

    fun setEventDate(id: String, day: Long?) {
        viewModelScope.launch { repository.setEventDate(id, day) }
    }

    fun duplicate(setlist: Setlist, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch { repository.duplicate(setlist.id, "${setlist.name} (cópia)")?.let(onCreated) }
    }
}

data class SetlistDetailUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val name: String = "",
    val entries: List<SetlistEntry> = emptyList(),
    val library: List<SongSummary> = emptyList(),
    val scores: List<Score> = emptyList(),
    /** Dia do evento (dias desde 1970-01-01); nulo = sem data. */
    val eventDate: Long? = null,
)

class SetlistDetailViewModel(
    private val setlistId: String,
    private val setlists: SetlistRepository,
    private val songs: SongRepository,
    private val scores: ScoreRepository,
    private val deletions: Deletions? = null,
    private val settings: SettingsRepository? = null,
) : ViewModel() {

    val uiState: StateFlow<SetlistDetailUiState> = combine(
        setlists.observeName(setlistId),
        setlists.observeEntries(setlistId),
        songs.observeSummaries(),
        scores.observeAll(),
        setlists.observeEventDate(setlistId),
    ) { name, entries, library, scoreList, eventDate ->
        if (name == null) SetlistDetailUiState(isLoading = false, notFound = true)
        else SetlistDetailUiState(isLoading = false, name = name, entries = entries, library = library, scores = scoreList, eventDate = eventDate)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetlistDetailUiState())

    val adder = SetlistAdder(setlists, viewModelScope)

    fun addSongs(songIds: List<String>) = adder.add(setlistId, songIds, emptyList())

    /** Separador com título e cor; [before] = posição na lista (nulo = no fim). */
    fun addSeparator(label: String, color: Long?, before: Int? = null) {
        if (label.isBlank()) return
        viewModelScope.launch { setlists.addSeparator(setlistId, label, color, before) }
    }

    fun editSeparator(entry: SetlistEntry, label: String, color: Long?) {
        if (label.isBlank()) return
        viewModelScope.launch { setlists.editSeparator(entry.entryId, label, color) }
    }

    fun setNote(entry: SetlistEntry, note: String?) {
        viewModelScope.launch { setlists.setEntryNote(entry.entryId, note) }
    }

    /** Troca a versão da música tocada neste item (o tom próprio do item volta ao da versão). */
    fun setVersion(entry: SetlistEntry, songId: String) {
        viewModelScope.launch {
            setlists.setEntrySong(entry.entryId, songId)
            setlists.setEntryTranspose(entry.entryId, null)
            setlists.setEntryCapo(entry.entryId, null)
        }
    }

    /** O repertório inteiro para o PDF, na ordem e no tom de cada item. */
    suspend fun exportJob(mode: ExportMode): ExportJob {
        val state = uiState.value
        val pref = settings?.settings?.first()?.accidentalPreference ?: AccidentalPreference.AUTO
        // Partitura que já é item do repertório não sai de novo junto da cifra ligada a ela.
        val ownItems = state.entries.mapNotNull { it.scoreId }.toSet()
        val items = state.entries.filter { !it.isSeparator }.mapNotNull { e ->
            when {
                e.songId != null -> songs.getSong(e.songId)?.let { song ->
                    PdfItem.SongItem(
                        ExportBuilder.song(song, e.transposeSteps ?: song.transposeSteps, e.playCapo ?: song.effectivePlayCapo, pref),
                        song.scoreId?.takeIf { it !in ownItems }?.let { scoreItem(it) },
                    )
                }
                e.scoreId != null -> scoreItem(e.scoreId)
                else -> null
            }
        }
        return ExportJob(state.name, state.name, items)
    }

    private suspend fun scoreItem(id: String) = scores.get(id)?.let { PdfItem.ScoreItem(it.title, scores.fileOf(it), it.ink) }

    /** Adiciona cifras e partituras, nessa ordem, no fim do repertório. */
    fun add(songIds: List<String>, scoreIds: List<String>) = adder.add(setlistId, songIds, scoreIds)

    fun remove(entry: SetlistEntry) {
        viewModelScope.launch {
            deletions?.removeEntry(entry.entryId, entry.title) ?: setlists.removeEntry(setlistId, entry.entryId)
        }
    }

    /** Move a música da posição [from] para [to] e salva a nova ordem. */
    fun move(from: Int, to: Int) {
        val list = uiState.value.entries.toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return
        val item = list.removeAt(from)
        list.add(to, item)
        viewModelScope.launch { setlists.reorder(setlistId, list.map { it.entryId }) }
    }

    fun setEventDate(day: Long?) {
        viewModelScope.launch { setlists.setEventDate(setlistId, day) }
    }

    fun rename(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { setlists.rename(setlistId, name) }
    }

    fun delete() {
        viewModelScope.launch { deletions?.deleteSetlist(setlistId) ?: setlists.delete(setlistId) }
    }
}
