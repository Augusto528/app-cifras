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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val isLoading: Boolean = true,
    val filters: LibraryFilters = LibraryFilters(),
    val songs: List<SongSummary> = emptyList(),
    val artists: List<String> = emptyList(),
    val totalCount: Int = 0,
    val recent: List<SongSummary> = emptyList(),
)

class LibraryViewModel(private val repository: SongRepository) : ViewModel() {

    private val filters = MutableStateFlow(LibraryFilters())

    val uiState: StateFlow<LibraryUiState> =
        combine(repository.observeSummaries(), filters) { songs, f ->
            LibraryUiState(
                isLoading = false,
                filters = f,
                songs = LibrarySearch.filter(songs, f),
                artists = songs.map { it.artist.trim() }.filter { it.isNotEmpty() }
                    .distinctBy { TextNormalizer.normalize(it) }
                    .sortedBy { TextNormalizer.normalize(it) },
                totalCount = songs.size,
                recent = LibrarySearch.recent(songs),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun onQueryChange(value: String) = filters.update { it.copy(query = value) }
    fun toggleFavoritesOnly() = filters.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun setArtist(artist: String?) = filters.update { it.copy(artist = artist) }
    fun setSort(sort: LibrarySort) = filters.update { it.copy(sort = sort) }
    fun clearFilters() = filters.update { LibraryFilters(sort = it.sort) }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun toggleFavorite(song: SongSummary) {
        viewModelScope.launch { repository.setFavorite(song.id, !song.isFavorite) }
    }
}
