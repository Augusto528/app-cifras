package com.augusto.cifras.presentation.library

import com.augusto.cifras.presentation.setlists.SetlistAdder
import com.augusto.cifras.data.repository.Deletions
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.augusto.cifras.data.repository.FolderRepository
import com.augusto.cifras.data.repository.ScoreRepository
import com.augusto.cifras.domain.model.Folder
import com.augusto.cifras.domain.model.FolderLinks
import com.augusto.cifras.domain.model.FolderTree
import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.domain.music.TextNormalizer
import com.augusto.cifras.domain.repository.SongRepository
import com.augusto.cifras.domain.repository.SetlistRepository
import com.augusto.cifras.domain.model.Setlist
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
    val mostPlayed: List<SongSummary> = emptyList(),
    /** Número de versões das músicas que têm mais de uma (chave = id da principal). */
    val versionCounts: Map<String, Int> = emptyMap(),
    /** Pasta aberta; nula = início da biblioteca. */
    val folderId: String? = null,
    /** Caminho do início até a pasta aberta. */
    val path: List<Folder> = emptyList(),
    /** Subpastas da pasta aberta. */
    val subfolders: List<FolderItem> = emptyList(),
    val tree: FolderTree = FolderTree(emptyList()),
    val links: FolderLinks = FolderLinks(),
    /** Toda a biblioteca, para escolher o que adicionar a uma pasta. */
    val library: List<SongSummary> = emptyList(),
    val allScores: List<Score> = emptyList(),
    /** Partituras da pasta aberta; nulo no início (mostra todas). */
    val scoresInFolder: Set<String>? = null,
)

class LibraryViewModel(
    private val repository: SongRepository,
    private val folders: FolderRepository,
    scores: ScoreRepository,
    private val setlists: SetlistRepository,
    private val deletions: Deletions? = null,
) : ViewModel() {

    val allSetlists: StateFlow<List<Setlist>> = setlists.observeSetlists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val filters = MutableStateFlow(LibraryFilters())
    private val currentFolder = MutableStateFlow<String?>(null)

    private data class Sources(
        val songs: List<SongSummary>,
        val folders: List<Folder>,
        val scores: List<Score>,
        val links: FolderLinks,
    )

    private val sources = combine(
        repository.observeSummaries(), folders.observeAll(), scores.observeAll(), folders.observeLinks(),
    ) { s, f, sc, l -> Sources(s, f, sc, l) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Sources(emptyList(), emptyList(), emptyList(), FolderLinks()))

    /** Cifras e partituras da pasta aberta, em ordem alfabética (para virar repertório). */
    fun folderContents(): Pair<List<SongSummary>, List<Score>> {
        val folder = uiState.value.folderId ?: return emptyList<SongSummary>() to emptyList()
        val src = sources.value
        val songIds = src.links.songsIn(folder)
        val scoreIds = src.links.scoresIn(folder)
        return src.songs.filter { it.id in songIds }.sortedBy { TextNormalizer.normalize(it.title) } to
            src.scores.filter { it.id in scoreIds }.sortedBy { TextNormalizer.normalize(it.title) }
    }

    val uiState: StateFlow<LibraryUiState> =
        combine(sources, filters, currentFolder) { src, f, requested ->
            val tree = FolderTree(src.folders)
            // Se a pasta aberta foi excluída, volta para o início.
            val folderId = tree.existing(requested)
            val inFolder = LibrarySearch.inFolder(src.songs, folderId?.let(src.links::songsIn), f)
            LibraryUiState(
                isLoading = false,
                filters = f,
                songs = LibrarySearch.filter(inFolder, f),
                artists = src.songs.map { it.artist.trim() }.filter { it.isNotEmpty() }
                    .distinctBy { TextNormalizer.normalize(it) }
                    .sortedBy { TextNormalizer.normalize(it) },
                totalCount = src.songs.size,
                recent = LibrarySearch.recent(src.songs),
                mostPlayed = LibrarySearch.mostPlayed(src.songs),
                versionCounts = LibrarySearch.versionCounts(src.songs),
                folderId = folderId,
                path = tree.path(folderId),
                subfolders = tree.children(folderId).map { folder ->
                    FolderItem(
                        folder,
                        src.links.songsIn(folder.id).size +
                            src.links.scoresIn(folder.id).size +
                            tree.children(folder.id).size,
                    )
                },
                tree = tree,
                scoresInFolder = folderId?.let(src.links::scoresIn),
                links = src.links,
                library = src.songs,
                allScores = src.scores,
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
        viewModelScope.launch { deletions?.deleteSong(id) ?: repository.delete(id) }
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

    fun setFolderColor(id: String, color: Long?) {
        viewModelScope.launch { folders.setColor(id, color) }
    }

    fun moveFolder(id: String, parentId: String?) {
        viewModelScope.launch { folders.move(id, parentId) }
    }

    /** Nova ordem das pastas do nível aberto. */
    fun reorderFolders(ids: List<String>) {
        viewModelScope.launch { folders.reorder(ids) }
    }

    fun deleteFolder(id: String) {
        viewModelScope.launch { deletions?.deleteFolder(id) ?: folders.delete(id) }
    }

    /** Coloca cifras e partituras numa pasta; elas continuam na biblioteca e nas outras pastas. */
    fun addToFolder(songIds: List<String>, scoreIds: List<String>, folderId: String) {
        viewModelScope.launch {
            val present = folders.memberIds(folderId)
            val repeated = (songIds + scoreIds).count { it in present }
            folders.addSongs(folderId, songIds.filter { it !in present })
            folders.addScores(folderId, scoreIds.filter { it !in present })
            if (repeated > 0) {
                // Na pasta cada item aparece uma vez só; o aviso diz o que já estava lá.
                val name = folders.nameOf(folderId).orEmpty()
                val total = songIds.size + scoreIds.size
                deletions?.notice(
                    when {
                        total == 1 -> "Já estava na pasta \"$name\""
                        repeated == total -> "Todas já estavam na pasta \"$name\""
                        repeated == 1 -> "1 já estava na pasta \"$name\"; as outras foram adicionadas"
                        else -> "$repeated já estavam na pasta \"$name\"; as outras foram adicionadas"
                    },
                )
            }
        }
    }

    /** Tira da pasta aberta; os itens continuam na biblioteca. */
    fun removeFromFolder(songIds: List<String>, scoreIds: List<String>) {
        val folder = uiState.value.folderId ?: return
        viewModelScope.launch {
            songIds.forEach { folders.removeSong(folder, it) }
            scoreIds.forEach { folders.removeScore(folder, it) }
        }
    }

    /** Adiciona ao fim do repertório, cifras primeiro e depois partituras, na ordem da seleção. */
    fun addToSetlist(setlistId: String, songIds: List<String>, scoreIds: List<String>) =
        adder.add(setlistId, songIds, scoreIds)

    /** Avisa quando algo já está no repertório escolhido. */
    val adder = SetlistAdder(setlists, viewModelScope)

    fun createSetlistWith(name: String, songIds: List<String>, scoreIds: List<String>) {
        viewModelScope.launch {
            val id = setlists.create(name)
            if (songIds.isNotEmpty()) setlists.addSongs(id, songIds)
            if (scoreIds.isNotEmpty()) setlists.addScores(id, scoreIds)
        }
    }
}
