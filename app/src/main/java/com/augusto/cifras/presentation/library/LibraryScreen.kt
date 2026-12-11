package com.augusto.cifras.presentation.library

import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.domain.model.Folder
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.augusto.cifras.appContainer
import com.augusto.cifras.domain.model.SongSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onAddSong: (folderId: String?) -> Unit,
    onOpenSong: (String) -> Unit,
    onEditSong: (String) -> Unit,
    onOpenSetlists: () -> Unit,
    onOpenSettings: () -> Unit,
    onImport: (folderId: String?) -> Unit,
    onOpenChords: () -> Unit,
    onCreateSetlist: () -> Unit,
    onOpenScore: (String) -> Unit = {},
) {
    val container = LocalContext.current.appContainer
    val viewModel: LibraryViewModel = viewModel(
        factory = viewModelFactory { initializer { LibraryViewModel(container.songRepository, container.folderRepository, container.scoreRepository) } }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<SongSummary?>(null) }
    val scoreViewModel: ScoreLibraryViewModel = viewModel(
        factory = viewModelFactory { initializer { ScoreLibraryViewModel(container.scoreRepository, container.setlistRepository) } }
    )
    // Aba ativa da tela inicial: cifras ou partituras.
    var showScores by rememberSaveable { mutableStateOf(false) }
    var scoreQuery by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            showScores = true
            scoreViewModel.import(uris, state.folderId) { ok, failed -> importToast(context, ok, failed) }
        }
    }
    val importPdf = { pickPdf.launch(arrayOf("application/pdf")) }

    // Pastas: diálogos abertos e ações.
    var creatingFolder by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<Folder?>(null) }
    var movingFolder by remember { mutableStateOf<Folder?>(null) }
    var deletingFolder by remember { mutableStateOf<Folder?>(null) }
    var seeAllFolders by remember { mutableStateOf(false) }
    var movingSong by remember { mutableStateOf<SongSummary?>(null) }
    var movingScore by remember { mutableStateOf<Score?>(null) }
    val folderActions = FolderActions(
        open = viewModel::openFolder,
        rename = { renamingFolder = it },
        move = { movingFolder = it },
        delete = { deletingFolder = it },
    )
    BackHandler(enabled = state.folderId != null) {
        viewModel.openFolder(state.path.getOrNull(state.path.size - 2)?.id)
    }
    val searching = if (showScores) scoreQuery.isNotBlank() else state.filters.query.isNotBlank()
    val folderHeader: @Composable () -> Unit = {
        if (!searching) {
            FolderBreadcrumb(state.path, viewModel::openFolder)
            FolderRow(state.subfolders, folderActions, onSeeAll = { seeAllFolders = true })
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        LibraryTab("Cifras", selected = !showScores) { showScores = false }
                        LibraryTab("Partituras", selected = showScores) { showScores = true }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Configurações")
                    }
                },
            )
        },
        floatingActionButton = {
            LibraryActions(
                onOpenChords = onOpenChords,
                onOpenSetlists = onOpenSetlists,
                onAddSong = { onAddSong(state.folderId) },
                onImport = { onImport(state.folderId) },
                onCreateSetlist = onCreateSetlist,
                onImportPdf = importPdf,
                onNewFolder = { creatingFolder = true },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            if (showScores) {
                OutlinedTextField(
                    value = scoreQuery,
                    onValueChange = { scoreQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Pesquisar partituras") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (scoreQuery.isNotEmpty()) {
                            IconButton(onClick = { scoreQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Limpar pesquisa")
                            }
                        }
                    },
                    singleLine = true,
                )
                folderHeader()
                ScoreLibrary(
                    scoreViewModel,
                    scoreQuery,
                    folderId = state.folderId,
                    onOpen = onOpenScore,
                    onImport = importPdf,
                    onMove = { movingScore = it },
                )
                return@Column
            }
            OutlinedTextField(
                value = state.filters.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Pesquisar por título, artista ou trecho da letra") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.filters.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Limpar pesquisa")
                        }
                    }
                },
                singleLine = true,
            )
            if (state.totalCount > 0) {
                FilterBar(state, viewModel)
            }
            folderHeader()

            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.totalCount == 0 && state.folderId == null && state.subfolders.isEmpty() ->
                    EmptyLibrary({ onAddSong(null) }, { onImport(null) })
                state.songs.isEmpty() && !state.filters.isActive -> Text(
                    if (state.folderId == null) "Nenhuma cifra fora das pastas." else "Nenhuma cifra nesta pasta. " +
                        "Use o botão + para adicionar uma aqui, ou \"Mover para pasta\" no menu de uma cifra.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
                state.songs.isEmpty() -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("Nenhuma música encontrada com esses filtros.")
                    TextButton(onClick = viewModel::clearFilters) { Text("Limpar filtros") }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 320.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 240.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (!state.filters.isActive && state.folderId == null && state.recent.isNotEmpty()) {
                        item(key = "recentes", span = { GridItemSpan(maxLineSpan) }) {
                            RecentRow(state.recent, onOpenSong)
                        }
                    }
                    items(state.songs, key = { it.id }) { song ->
                        SongCard(
                            song = song,
                            onClick = { onOpenSong(song.id) },
                            onEdit = { onEditSong(song.id) },
                            onToggleFavorite = { viewModel.toggleFavorite(song) },
                            onDelete = { pendingDelete = song },
                            onMove = { movingSong = song },
                            folderName = if (state.filters.query.isNotBlank()) state.tree[song.folderId]?.name else null,
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { song ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Excluir música?") },
            text = { Text("\"${song.title}\" será removida da biblioteca. Essa ação não pode ser desfeita.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(song.id)
                    pendingDelete = null
                }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") } },
        )
    }

    if (creatingFolder) {
        FolderNameDialog("Nova pasta", "", "Criar", onDismiss = { creatingFolder = false }) { name ->
            viewModel.createFolder(name)
            creatingFolder = false
        }
    }
    renamingFolder?.let { folder ->
        FolderNameDialog("Renomear pasta", folder.name, "Salvar", onDismiss = { renamingFolder = null }) { name ->
            viewModel.renameFolder(folder.id, name)
            renamingFolder = null
        }
    }
    movingFolder?.let { folder ->
        FolderPickerDialog(
            tree = state.tree,
            title = "Mover \"${folder.name}\"",
            startFolderId = folder.parentId,
            blocked = state.tree.descendants(folder.id),
            onDismiss = { movingFolder = null },
            onPick = { target -> viewModel.moveFolder(folder.id, target); movingFolder = null },
            onCreateFolder = { name, parent -> viewModel.createFolder(name, parent) },
        )
    }
    deletingFolder?.let { folder ->
        DeleteFolderDialog(
            folder,
            onDismiss = { deletingFolder = null },
            onConfirm = { viewModel.deleteFolder(folder.id); deletingFolder = null },
        )
    }
    if (seeAllFolders) {
        AllFoldersDialog(state.subfolders, folderActions, onDismiss = { seeAllFolders = false })
    }
    movingSong?.let { song ->
        FolderPickerDialog(
            tree = state.tree,
            title = "Mover \"${song.title}\"",
            startFolderId = song.folderId,
            onDismiss = { movingSong = null },
            onPick = { target -> viewModel.moveSong(song.id, target); movingSong = null },
            onCreateFolder = { name, parent -> viewModel.createFolder(name, parent) },
        )
    }
    movingScore?.let { score ->
        FolderPickerDialog(
            tree = state.tree,
            title = "Mover \"${score.title}\"",
            startFolderId = score.folderId,
            onDismiss = { movingScore = null },
            onPick = { target -> viewModel.moveScore(score.id, target); movingScore = null },
            onCreateFolder = { name, parent -> viewModel.createFolder(name, parent) },
        )
    }
}

@Composable
private fun SongCard(
    song: SongSummary,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onMove: () -> Unit,
    /** Pasta da música, mostrada nos resultados da pesquisa. */
    folderName: String? = null,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(song.artist.ifBlank { "Artista não informado" }, folderName?.let { "em $it" }).joinToString("  ·  "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (song.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = if (song.isFavorite) "Remover dos favoritos" else "Adicionar aos favoritos",
                    tint = if (song.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                )
            }
            song.originalKey?.takeIf { it.isNotBlank() }?.let { key ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        key,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Editar") }, onClick = { menuOpen = false; onEdit() })
                    DropdownMenuItem(text = { Text("Mover para pasta") }, onClick = { menuOpen = false; onMove() })
                    DropdownMenuItem(text = { Text("Excluir") }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun EmptyLibrary(onAddSong: () -> Unit, onImport: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Filled.LibraryMusic,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.padding(8.dp))
        Text("Sua biblioteca está vazia", style = MaterialTheme.typography.titleLarge)
        Text(
            "Adicione sua primeira cifra. Tudo fica salvo só neste aparelho e funciona sem internet.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onAddSong) { Text("Digitar uma cifra") }
            TextButton(onClick = onImport) { Text("Importar (colar ou link)") }
        }
    }
}

@Composable
private fun FilterBar(state: LibraryUiState, viewModel: LibraryViewModel) {
    val f = state.filters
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
                state.artists.forEach { artist ->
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
                        }
                    )
                },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            )
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                DropdownMenuItem(text = { Text("Título") }, onClick = { viewModel.setSort(LibrarySort.TITLE); sortMenu = false })
                DropdownMenuItem(text = { Text("Artista") }, onClick = { viewModel.setSort(LibrarySort.ARTIST); sortMenu = false })
                DropdownMenuItem(text = { Text("Editadas recentemente") }, onClick = { viewModel.setSort(LibrarySort.RECENT); sortMenu = false })
            }
        }
        if (f.isActive) {
            TextButton(onClick = viewModel::clearFilters) { Text("Limpar") }
        }
        Text(
            "${state.songs.size} de ${state.totalCount}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Três botões redondos empilhados no canto: acordes (em cima), repertórios (no meio) e, embaixo,
 * o de inserir, que abre as opções de criação.
 */
@Composable
private fun LibraryActions(
    onOpenChords: () -> Unit,
    onOpenSetlists: () -> Unit,
    onAddSong: () -> Unit,
    onImport: () -> Unit,
    onCreateSetlist: () -> Unit,
    onImportPdf: () -> Unit,
    onNewFolder: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FloatingActionButton(
            onClick = onOpenChords,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
        ) { Icon(Icons.Filled.MusicNote, contentDescription = "Acordes") }
        FloatingActionButton(
            onClick = onOpenSetlists,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
        ) { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Repertórios") }
        Box {
            FloatingActionButton(
                onClick = { menu = true },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Icon(Icons.Filled.Add, contentDescription = "Adicionar") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Adicionar música") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = { menu = false; onAddSong() },
                )
                DropdownMenuItem(
                    text = { Text("Importar música") },
                    leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                    onClick = { menu = false; onImport() },
                )
                DropdownMenuItem(
                    text = { Text("Importar partitura (PDF)") },
                    leadingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                    onClick = { menu = false; onImportPdf() },
                )
                DropdownMenuItem(
                    text = { Text("Nova pasta") },
                    leadingIcon = { Icon(Icons.Filled.CreateNewFolder, contentDescription = null) },
                    onClick = { menu = false; onNewFolder() },
                )
                DropdownMenuItem(
                    text = { Text("Criar repertório") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                    onClick = { menu = false; onCreateSetlist() },
                )
            }
        }
    }
}

/** Linha de músicas abertas recentemente, no topo da biblioteca. */
@Composable
private fun RecentRow(songs: List<SongSummary>, onOpenSong: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Recentes", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(songs, key = { "r-" + it.id }) { song ->
                Surface(
                    onClick = { onOpenSong(song.id) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.width(200.dp),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            song.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listOfNotNull(song.artist.ifBlank { null }, song.originalKey).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}


/** Botão de aba no topo da tela inicial; a aba ativa fica destacada. */
@Composable
private fun LibraryTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}
