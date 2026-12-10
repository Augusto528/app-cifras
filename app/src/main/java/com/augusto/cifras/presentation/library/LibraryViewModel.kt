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

enum class LibrarySort { TITLE, ARTIST, RECENT }

data class LibraryFilters(
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val artist: String? = null,
    val sort: LibrarySort = LibrarySort.TITLE,
) {
    val isActive: Boolean get() = query.isNotBlank() || favoritesOnly || artist != null
}

data class LibraryUiState(
    val isLoading: Boolean = true,
    val filters: LibraryFilters = LibraryFilters(),
    val songs: List<SongSummary> = emptyList(),
    val artists: List<String> = emptyList(),
    val totalCount: Int = 0,
)

class LibraryViewModel(private val repository: SongRepository) : ViewModel() {

    private val filters = MutableStateFlow(LibraryFilters())

    val uiState: StateFlow<LibraryUiState> =
        combine(repository.observeSummaries(), filters) { songs, f ->
            LibraryUiState(
                isLoading = false,
                filters = f,
                songs = filter(songs, f),
                artists = songs.map { it.artist.trim() }.filter { it.isNotEmpty() }
                    .distinctBy { TextNormalizer.normalize(it) }
                    .sortedBy { TextNormalizer.normalize(it) },
                totalCount = songs.size,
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

    companion object {
        /**
         * Pesquisa: cada palavra digitada precisa aparecer no título, no artista ou na letra.
         * Resultados com a busca no título vêm primeiro.
         */
        fun filter(songs: List<SongSummary>, f: LibraryFilters): List<SongSummary> {
            val words = TextNormalizer.normalize(f.query).split(' ').filter { it.isNotEmpty() }
            val artistKey = f.artist?.let(TextNormalizer::normalize)
            val filtered = songs.filter { song ->
                (!f.favoritesOnly || song.isFavorite) &&
                    (artistKey == null || TextNormalizer.normalize(song.artist) == artistKey) &&
                    words.all { w -> song.searchText.contains(w) || TextNormalizer.normalize(song.title).contains(w) }
            }
            val sorted = when (f.sort) {
                LibrarySort.TITLE -> filtered.sortedBy { TextNormalizer.normalize(it.title) }
                LibrarySort.ARTIST -> filtered.sortedWith(
                    compareBy({ TextNormalizer.normalize(it.artist).ifEmpty { "￿" } }, { TextNormalizer.normalize(it.title) })
                )
                LibrarySort.RECENT -> filtered.sortedByDescending { it.updatedAt }
            }
            if (words.isEmpty()) return sorted
            val q = TextNormalizer.normalize(f.query)
            return sorted.sortedBy { if (TextNormalizer.normalize(it.title).contains(q)) 0 else 1 }
        }
    }
}
