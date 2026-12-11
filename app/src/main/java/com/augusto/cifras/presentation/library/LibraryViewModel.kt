package com.augusto.cifras.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.augusto.cifras.data.repository.FolderRepository
import com.augusto.cifras.data.repository.ScoreRepository
import com.augusto.cifras.domain.model.Folder
import com.augusto.cifras.domain.model.FolderTree
import com.augusto.cifras.domain.model.Score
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
    /** Pasta aberta; nula = início da biblioteca. */
    val folderId: String? = null,
    /** Caminho do início até a pasta aberta. */
    val path: List<Folder> = emptyList(),
    /** Subpastas da pasta aberta. */
    val subfolders: List<FolderItem> = emptyList(),
    val tree: FolderTree = FolderTree(emptyList()),
    /** Músicas na pasta aberta (sem filtros), para saber se ela está vazia. */
    val songsInFolder: Int = 0,
)

class LibraryViewModel(
    private val repository: SongRepository,
    private val folders: FolderRepository,
    scores: ScoreRepository,
) : ViewModel() {

    private val filters = MutableStateFlow(LibraryFilters())
    private val currentFolder = MutableStateFlow<String?>(null)

    private data class Sources(val songs: List<SongSummary>, val folders: List<Folder>, val scores: List<Score>)

    private val sources = combine(repository.observeSummaries(), folders.observeAll(), scores.observeAll()) { s, f, sc ->
        Sources(s, f, sc)
    }

    val uiState: StateFlow<LibraryUiState> =
        combine(sources, filters, currentFolder) { src, f, requested ->
            val tree = FolderTree(src.folders)
            // Se a pasta aberta foi excluída, volta para o início.
            val folderId = tree.existing(requested)
            val inFolder = LibrarySearch.inFolder(src.songs, folderId, f)
            LibraryUiState(
                isLoading = false,
                filters = f,
                songs = LibrarySearch.filter(inFolder, f),
                artists = src.songs.map { it.artist.trim() }.filter { it.isNotEmpty() }
                    .distinctBy { TextNormalizer.normalize(it) }
                    .sortedBy { TextNormalizer.normalize(it) },
                totalCount = src.songs.size,
                recent = LibrarySearch.recent(src.songs),
                folderId = folderId,
                path = tree.path(folderId),
                subfolders = tree.children(folderId).map { folder ->
                    FolderItem(
                        folder,
                        src.songs.count { it.folderId == folder.id } +
                            src.scores.count { it.folderId == folder.id } +
                            tree.children(folder.id).size,
                    )
                },
                tree = tree,
                songsInFolder = src.songs.count { it.folderId == folderId },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun onQueryChange(value: String) = filters.update { it.copy(query = value) }
    fun toggleFavoritesOnly() = filters.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun setArtist(artist: String?) = filters.update { it.copy(artist = artist) }
    fun setSort(sort: LibrarySort) = filters.update { it.copy(sort = sort) }
    fun clearFilters() = filters.update { LibraryFilters(sort = it.sort) }

    fun openFolder(id: String?) {
        currentFolder.value = id
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun toggleFavorite(song: SongSummary) {
        viewModelScope.launch { repository.setFavorite(song.id, !song.isFavorite) }
    }

    fun createFolder(name: String, parentId: String? = uiState.value.folderId) {
        viewModelScope.launch { folders.create(name, parentId) }
    }

    fun renameFolder(id: String, name: String) {
        viewModelScope.launch { folders.rename(id, name) }
    }

    fun moveFolder(id: String, parentId: String?) {
        viewModelScope.launch { folders.move(id, parentId) }
    }

    fun deleteFolder(id: String) {
        viewModelScope.launch { folders.delete(id) }
    }

    fun moveSong(id: String, folderId: String?) {
        viewModelScope.launch { folders.moveSongs(listOf(id), folderId) }
    }

    fun moveScore(id: String, folderId: String?) {
        viewModelScope.launch { folders.moveScores(listOf(id), folderId) }
    }
}
