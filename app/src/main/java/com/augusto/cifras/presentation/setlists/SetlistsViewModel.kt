package com.augusto.cifras.presentation.setlists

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

class SetlistsViewModel(private val repository: SetlistRepository) : ViewModel() {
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
        viewModelScope.launch { repository.delete(id) }
    }
}

data class SetlistDetailUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val name: String = "",
    val entries: List<SetlistEntry> = emptyList(),
    val library: List<SongSummary> = emptyList(),
    val scores: List<Score> = emptyList(),
)

class SetlistDetailViewModel(
    private val setlistId: String,
    private val setlists: SetlistRepository,
    songs: SongRepository,
    scores: ScoreRepository,
) : ViewModel() {

    val uiState: StateFlow<SetlistDetailUiState> = combine(
        setlists.observeName(setlistId),
        setlists.observeEntries(setlistId),
        songs.observeSummaries(),
        scores.observeAll(),
    ) { name, entries, library, scoreList ->
        if (name == null) SetlistDetailUiState(isLoading = false, notFound = true)
        else SetlistDetailUiState(isLoading = false, name = name, entries = entries, library = library, scores = scoreList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetlistDetailUiState())

    fun addSongs(songIds: List<String>) {
        viewModelScope.launch { setlists.addSongs(setlistId, songIds) }
    }

    /** Adiciona cifras e partituras, nessa ordem, no fim do repertório. */
    fun add(songIds: List<String>, scoreIds: List<String>) {
        viewModelScope.launch {
            if (songIds.isNotEmpty()) setlists.addSongs(setlistId, songIds)
            if (scoreIds.isNotEmpty()) setlists.addScores(setlistId, scoreIds)
        }
    }

    fun remove(entry: SetlistEntry) {
        viewModelScope.launch { setlists.removeEntry(setlistId, entry.entryId) }
    }

    /** Move a música da posição [from] para [to] e salva a nova ordem. */
    fun move(from: Int, to: Int) {
        val list = uiState.value.entries.toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return
        val item = list.removeAt(from)
        list.add(to, item)
        viewModelScope.launch { setlists.reorder(setlistId, list.map { it.entryId }) }
    }

    fun rename(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { setlists.rename(setlistId, name) }
    }

    fun delete() {
        viewModelScope.launch { setlists.delete(setlistId) }
    }
}
