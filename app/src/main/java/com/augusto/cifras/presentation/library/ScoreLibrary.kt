package com.augusto.cifras.presentation.library

import com.augusto.cifras.presentation.components.isNarrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.runtime.key
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.Button
import com.augusto.cifras.presentation.components.favoriteColor
import com.augusto.cifras.presentation.components.CardShape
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

    /** Com pesquisa, procura em todas as pastas; sem pesquisa, mostra a pasta aberta ([members]). */
    fun visible(all: List<Score>, query: String, members: Set<String>?, filters: LibraryFilters): List<Score> {
        val inPlace = when {
            query.isNotBlank() -> all.filter { matches(it, query) }
            members == null -> all
            else -> all.filter { it.id in members }
        }
        return LibrarySearch.filterScores(inPlace, filters)
    }

    fun toggleFavoritesOnly() = _filters.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun setArtist(artist: String?) = _filters.update { it.copy(artist = artist) }
    fun setSort(sort: LibrarySort) = _filters.update { it.copy(sort = sort) }
    fun setFilters(f: LibraryFilters) = _filters.update { f }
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
    /** Partitura aberta na prévia ao lado, destacada na lista. */
    openId: String? = null,
    onOpen: (String) -> Unit,
    onImport: () -> Unit,
    selection: Selection,
    onAddToFolder: (Score) -> Unit,
    onRemoveFromFolder: ((Score) -> Unit)?,
    /** Categorias; vazio = lista simples (dentro de pastas ou pesquisando). */
    groups: List<com.augusto.cifras.domain.model.LibraryGroup> = emptyList(),
    groupTab: String? = null,
    onGroupTab: (String?) -> Unit = {},
    onManageGroups: () -> Unit = {},
    onMoveToGroup: (Score) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val setlists by viewModel.allSetlists.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<Score?>(null) }
    var deleting by remember { mutableStateOf<Score?>(null) }
    var adding by remember { mutableStateOf<Score?>(null) }
    val visible = viewModel.visible(state.scores, query, members, filters)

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
        else -> Column(Modifier.fillMaxSize()) {
            GroupTabs(visible, groups, groupTab, onGroupTab, onManageGroups) { it.groupId }
            // Cada categoria começa do topo da lista.
            key(groupTab) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isNarrow()) 140.dp else 160.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = if (members == null) 104.dp else 296.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(LibrarySearch.inGroup(visible, groups, groupTab) { it.groupId }, key = { it.id }) { score ->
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
                            open = score.id == openId,
                            onMoveToGroup = { onMoveToGroup(score) },
                        )
                    }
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

/** Partitura como capa: a primeira página em cima, título e detalhes embaixo. */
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
    open: Boolean,
    onMoveToGroup: () -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val selected = score.id in selection.scores
    Card(
        shape = CardShape,
        colors = selectedCardColors(selected, open),
        border = openCardBorder(open),
        modifier = Modifier
            .fillMaxWidth()
            .selectableCard(selection.active, onClick) { selection.toggleScore(score.id) },
    ) {
        // Enquanto a miniatura não fica pronta (ou o PDF não abre), o ícone de PDF.
        val repo = LocalContext.current.appContainer.scoreRepository
        // Capas de PDFs que chegam pela sincronização com a lista aberta.
        val arrivals by LocalContext.current.appContainer.driveSync.arrivals.collectAsStateWithLifecycle()
        val thumb by produceState<ImageBitmap?>(null, score.id, score.updatedAt, arrivals) {
            value = repo.thumbnail(score)?.asImageBitmap()
        }
        Box(Modifier.fillMaxWidth().aspectRatio(0.85f), contentAlignment = Alignment.Center) {
            val image = thumb
            if (image != null) {
                Image(
                    image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Filled.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                )
            }
            if (selection.active) Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            ) {
                Icon(
                    if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = if (selected) "Selecionada" else "Não selecionada",
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(4.dp).size(24.dp),
                )
            }
            // Estrela só nas favoritas; as outras se marcam pelo menu.
            if (score.isFavorite && !selection.active) Surface(
                onClick = onToggleFavorite,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            ) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = "Remover dos favoritos",
                    tint = favoriteColor(),
                    modifier = Modifier.padding(6.dp).size(20.dp),
                )
            }
        }
        Row(
            Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp).heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    score.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        score.artist.ifBlank { null },
                        if (score.pageCount == 1) "1 página" else "${score.pageCount} páginas",
                        "com anotações".takeIf { !score.ink.isEmpty },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!selection.active) Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Adicionar a um repertório") }, onClick = { menuOpen = false; onAddToSetlist() })
                    DropdownMenuItem(text = { Text("Renomear") }, onClick = { menuOpen = false; onRename() })
                    if (!score.isFavorite) {
                        DropdownMenuItem(text = { Text("Adicionar aos favoritos") }, onClick = { menuOpen = false; onToggleFavorite() })
                    }
                    DropdownMenuItem(text = { Text("Adicionar à pasta") }, onClick = { menuOpen = false; onAddToFolder() })
                    onRemoveFromFolder?.let { remove ->
                        DropdownMenuItem(text = { Text("Tirar desta pasta") }, onClick = { menuOpen = false; remove() })
                    }
                    DropdownMenuItem(text = { Text("Categoria") }, onClick = { menuOpen = false; onMoveToGroup() })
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
        confirmButton = { Button(onClick = { onSave(title, artist) }, enabled = title.isNotBlank()) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

