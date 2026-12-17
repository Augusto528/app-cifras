package com.augusto.cifras.presentation.library

import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Star
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.MutableStateFlow
import com.augusto.cifras.appContainer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import com.augusto.cifras.presentation.setlists.SetlistAdder
import com.augusto.cifras.data.repository.Deletions
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.augusto.cifras.data.repository.ScoreRepository
import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.domain.model.Setlist
import com.augusto.cifras.domain.repository.SetlistRepository
import com.augusto.cifras.domain.music.TextNormalizer
import com.augusto.cifras.presentation.setlists.AddToSetlistDialog
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ScoreLibraryUiState(val isLoading: Boolean = true, val scores: List<Score> = emptyList())

class ScoreLibraryViewModel(
    private val scores: ScoreRepository,
    private val setlists: SetlistRepository,
    private val folders: com.augusto.cifras.data.repository.FolderRepository,
    private val deletions: Deletions? = null,
) : ViewModel() {

    val uiState: StateFlow<ScoreLibraryUiState> = scores.observeAll()
        .map { list -> ScoreLibraryUiState(false, list.sortedBy { TextNormalizer.normalize(it.title) }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScoreLibraryUiState())

    val allSetlists: StateFlow<List<Setlist>> = setlists.observeSetlists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Copia os PDFs escolhidos para o app; devolve quantos deram certo e quantos falharam. */
    fun import(uris: List<Uri>, folderId: String?, onDone: (ok: Int, failed: Int) -> Unit) {
        viewModelScope.launch {
            var ok = 0
            uris.forEach { uri ->
                val score = scores.import(uri)
                if (score != null) {
                    ok++
                    // Importada com uma pasta aberta: entra nela também.
                    folderId?.let { folders.addScores(it, listOf(score.id)) }
                }
            }
            onDone(ok, uris.size - ok)
        }
    }

    fun rename(id: String, title: String, artist: String) {
        if (title.isBlank()) return
        viewModelScope.launch { scores.rename(id, title, artist) }
    }

    fun delete(id: String) {
        viewModelScope.launch { deletions?.deleteScore(id) ?: scores.delete(id) }
    }

    val adder = SetlistAdder(setlists, viewModelScope)

    private val _filters = MutableStateFlow(LibraryFilters())
    /** Favoritas, artista e ordem da aba de partituras. */
    val filters: StateFlow<LibraryFilters> = _filters

    fun toggleFavoritesOnly() = _filters.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun setArtist(artist: String?) = _filters.update { it.copy(artist = artist) }
    fun setSort(sort: LibrarySort) = _filters.update { it.copy(sort = sort) }
    fun clearFilters() = _filters.update { LibraryFilters(sort = it.sort) }

    fun toggleFavorite(score: Score) {
        viewModelScope.launch { scores.setFavorite(score.id, !score.isFavorite) }
    }

    fun addToSetlist(setlistId: String, scoreId: String) = adder.add(setlistId, emptyList(), listOf(scoreId))

    fun createSetlistWith(name: String, scoreId: String) {
        viewModelScope.launch {
            val id = setlists.create(name)
            setlists.addScores(id, listOf(scoreId))
        }
    }
}

/** Aviso do resultado da importação de PDFs. */
fun importToast(context: android.content.Context, ok: Int, failed: Int) {
    val text = when {
        failed == 0 && ok == 1 -> "Partitura importada"
        failed == 0 -> "$ok partituras importadas"
        ok == 0 -> "Não foi possível abrir o PDF"
        else -> "$ok importada(s); $failed arquivo(s) não abriram"
    }
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}

private fun matches(score: Score, query: String): Boolean {
    val q = TextNormalizer.normalize(query.trim())
    if (q.isEmpty()) return true
    return TextNormalizer.normalize(score.title).contains(q) || TextNormalizer.normalize(score.artist).contains(q)
}

/** Área de partituras da tela inicial: PDFs guardados no app. */
@Composable
fun ScoreLibrary(
    viewModel: ScoreLibraryViewModel,
    query: String,
    /** Partituras da pasta aberta; nulo no início, que mostra todas. */
    members: Set<String>?,
    onOpen: (String) -> Unit,
    onImport: () -> Unit,
    selection: Selection,
    onAddToFolder: (Score) -> Unit,
    onRemoveFromFolder: ((Score) -> Unit)?,
    /** Separadores da tela inicial; vazio = lista simples (dentro de pastas ou pesquisando). */
    groups: List<com.augusto.cifras.domain.model.LibraryGroup> = emptyList(),
    onToggleGroup: (com.augusto.cifras.domain.model.LibraryGroup) -> Unit = {},
    onMoveToGroup: (Score) -> Unit = {},
    showRecent: Boolean = false,
) {
    var othersCollapsed by rememberSaveable { mutableStateOf(false) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val setlists by viewModel.allSetlists.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<Score?>(null) }
    var deleting by remember { mutableStateOf<Score?>(null) }
    var adding by remember { mutableStateOf<Score?>(null) }
    // Com pesquisa, procura em todas as pastas; sem pesquisa, mostra a pasta aberta.
    val inPlace = if (query.isBlank()) {
        if (members == null) state.scores else state.scores.filter { it.id in members }
    } else {
        state.scores.filter { matches(it, query) }
    }
    val visible = LibrarySearch.filterScores(inPlace, filters)

    when {
        state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        state.scores.isEmpty() -> Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Filled.PictureAsPdf,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.padding(8.dp))
            Text("Nenhuma partitura ainda", style = MaterialTheme.typography.titleLarge)
            Text(
                "Importe partituras em PDF para ler aqui e usar nos repertórios, junto com as cifras. " +
                    "Dá para anotar por cima com a S Pen.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            TextButton(onClick = onImport, modifier = Modifier.padding(top = 16.dp)) { Text("Importar PDF") }
        }
        visible.isEmpty() -> Text(
            when {
                query.isNotBlank() || filters.isActive -> "Nenhuma partitura encontrada com esses filtros."
                else -> "Nenhuma partitura nesta pasta. Use \"Adicionar à pasta\" no menu de uma partitura " +
                    "(ou segure para escolher várias), ou importe um PDF com a pasta aberta."
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(24.dp),
        )
        else -> LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 320.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 240.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            val card: @Composable (Score) -> Unit = { score ->
                ScoreCard(
                    score,
                    onClick = { onOpen(score.id) },
                    onToggleFavorite = { viewModel.toggleFavorite(score) },
                    onRename = { renaming = score },
                    onAddToSetlist = { adding = score },
                    onDelete = { deleting = score },
                    onAddToFolder = { onAddToFolder(score) },
                    onRemoveFromFolder = onRemoveFromFolder?.let { remove -> { remove(score) } },
                    selection = selection,
                    onMoveToGroup = { onMoveToGroup(score) },
                )
            }
            val recent = LibrarySearch.recentScores(state.scores)
            if (showRecent && !filters.isActive && recent.isNotEmpty()) {
                item(key = "recentes", span = { GridItemSpan(maxLineSpan) }) {
                    RecentRow(
                        recent.map { RecentItem(it.id, it.title, null, it.playCount) },
                        LibrarySearch.mostPlayedScores(state.scores).map { RecentItem(it.id, it.title, null, it.playCount) },
                        onOpen,
                    )
                }
            }
            if (groups.isEmpty()) {
                items(visible, key = { it.id }) { card(it) }
            } else {
                LibrarySearch.grouped(visible, groups, showEmpty = !filters.isActive) { it.groupId }.forEach { (group, list) ->
                    val collapsed = group?.collapsed ?: othersCollapsed
                    item(key = "sep-" + (group?.id ?: "outras"), span = { GridItemSpan(maxLineSpan) }) {
                        GroupHeader(
                            group = group,
                            count = list.size,
                            collapsed = collapsed,
                            onToggle = { if (group != null) onToggleGroup(group) else othersCollapsed = !othersCollapsed },
                            otherLabel = "Outras partituras",
                        )
                    }
                    if (!collapsed) items(list, key = { it.id }) { card(it) }
                }
            }
        }
    }

    renaming?.let { score ->
        RenameScoreDialog(
            score,
            onDismiss = { renaming = null },
            onSave = { title, artist -> viewModel.rename(score.id, title, artist); renaming = null },
        )
    }
    deleting?.let { score ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Excluir partitura?") },
            text = { Text("\"${score.title}\" e suas anotações serão apagadas do app e dos repertórios.") },
            confirmButton = { TextButton(onClick = { viewModel.delete(score.id); deleting = null }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
    adding?.let { score ->
        AddToSetlistDialog(
            setlists = setlists,
            onDismiss = { adding = null },
            onPick = { id -> viewModel.addToSetlist(id, score.id); adding = null },
            onCreate = { name -> viewModel.createSetlistWith(name, score.id); adding = null },
        )
    }
}

@Composable
private fun ScoreCard(
    score: Score,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onAddToSetlist: () -> Unit,
    onDelete: () -> Unit,
    onAddToFolder: () -> Unit,
    onRemoveFromFolder: (() -> Unit)?,
    selection: Selection,
    onMoveToGroup: () -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val selected = score.id in selection.scores
    Card(
        colors = selectedCardColors(selected),
        modifier = Modifier
            .fillMaxWidth()
            .selectableCard(selection.active, onClick) { selection.toggleScore(score.id) },
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selection.active) {
                SelectionMark(selected)
            } else {
                // Miniatura da primeira página; enquanto não fica pronta, o ícone de PDF.
                val repo = LocalContext.current.appContainer.scoreRepository
                val thumb by produceState<ImageBitmap?>(null, score.id, score.updatedAt) {
                    value = repo.thumbnail(score)?.asImageBitmap()
                }
                val image = thumb
                if (image != null) {
                    Image(
                        image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(width = 44.dp, height = 58.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall),
                    )
                } else {
                    Icon(
                        Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    score.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        score.artist.ifBlank { null },
                        if (score.pageCount == 1) "1 página" else "${score.pageCount} páginas",
                        "com anotações".takeIf { !score.ink.isEmpty },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!selection.active) IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (score.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = if (score.isFavorite) "Remover dos favoritos" else "Adicionar aos favoritos",
                    tint = if (score.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                )
            }
            if (!selection.active) IconButton(onClick = onAddToSetlist) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Adicionar a um repertório")
            }
            if (!selection.active) Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Renomear") }, onClick = { menuOpen = false; onRename() })
                    DropdownMenuItem(text = { Text("Adicionar à pasta") }, onClick = { menuOpen = false; onAddToFolder() })
                    onRemoveFromFolder?.let { remove ->
                        DropdownMenuItem(text = { Text("Tirar desta pasta") }, onClick = { menuOpen = false; remove() })
                    }
                    DropdownMenuItem(text = { Text("Separador na tela inicial") }, onClick = { menuOpen = false; onMoveToGroup() })
                    DropdownMenuItem(text = { Text("Excluir") }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun RenameScoreDialog(score: Score, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var title by remember { mutableStateOf(score.title) }
    var artist by remember { mutableStateOf(score.artist) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Renomear partitura") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Compositor / artista") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(title, artist) }, enabled = title.isNotBlank()) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Filtros da aba de partituras: os mesmos da aba de cifras (favoritas, artista e ordem). */
@Composable
fun ScoreFilterBar(viewModel: ScoreLibraryViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val f by viewModel.filters.collectAsStateWithLifecycle()
    if (state.scores.isEmpty()) return
    val artists = remember(state.scores) { LibrarySearch.artistsOf(state.scores.map { it.artist }) }
    val shown = remember(state.scores, f) { LibrarySearch.filterScores(state.scores, f).size }
    var artistMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = f.favoritesOnly,
            onClick = viewModel::toggleFavoritesOnly,
            label = { Text("Favoritas") },
            leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
        Box {
            FilterChip(
                selected = f.artist != null,
                onClick = { artistMenu = true },
                label = { Text(f.artist ?: "Artista") },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            )
            DropdownMenu(expanded = artistMenu, onDismissRequest = { artistMenu = false }) {
                DropdownMenuItem(text = { Text("Todos os artistas") }, onClick = { viewModel.setArtist(null); artistMenu = false })
                artists.forEach { artist ->
                    DropdownMenuItem(text = { Text(artist) }, onClick = { viewModel.setArtist(artist); artistMenu = false })
                }
            }
        }
        Box {
            FilterChip(
                selected = false,
                onClick = { sortMenu = true },
                label = {
                    Text(
                        "Ordem: " + when (f.sort) {
                            LibrarySort.TITLE -> "título"
                            LibrarySort.ARTIST -> "artista"
                            LibrarySort.RECENT -> "recentes"
                            LibrarySort.MOST_PLAYED -> "mais tocadas"
                        }
                    )
                },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            )
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                DropdownMenuItem(text = { Text("Título") }, onClick = { viewModel.setSort(LibrarySort.TITLE); sortMenu = false })
                DropdownMenuItem(text = { Text("Artista") }, onClick = { viewModel.setSort(LibrarySort.ARTIST); sortMenu = false })
                DropdownMenuItem(text = { Text("Editadas recentemente") }, onClick = { viewModel.setSort(LibrarySort.RECENT); sortMenu = false })
                DropdownMenuItem(text = { Text("Mais tocadas") }, onClick = { viewModel.setSort(LibrarySort.MOST_PLAYED); sortMenu = false })
            }
        }
        if (f.isActive) {
            TextButton(onClick = viewModel::clearFilters) { Text("Limpar") }
        }
        Text(
            "$shown de ${state.scores.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
