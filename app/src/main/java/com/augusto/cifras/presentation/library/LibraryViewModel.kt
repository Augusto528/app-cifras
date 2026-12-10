package com.augusto.cifras.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.domain.music.TextNormalizer
import com.augusto.cifras.domain.repository.SongRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val songs: List<SongSummary> = emptyList(),
    val totalCount: Int = 0,
)

class LibraryViewModel(private val repository: SongRepository) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<LibraryUiState> =
        combine(repository.observeSummaries(), query) { songs, q ->
            val normalized = TextNormalizer.normalize(q)
            val filtered = if (normalized.isEmpty()) songs else songs.filter {
                TextNormalizer.normalize(it.title).contains(normalized) ||
                    TextNormalizer.normalize(it.artist).contains(normalized)
            }
            LibraryUiState(isLoading = false, query = q, songs = filtered, totalCount = songs.size)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }
}
