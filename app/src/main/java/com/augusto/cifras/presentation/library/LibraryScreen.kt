package com.augusto.cifras.presentation.library

import com.augusto.cifras.presentation.theme.AccentTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import com.augusto.cifras.presentation.setlists.DuplicateAddDialog
import com.augusto.cifras.presentation.setlists.SongPickerDialog
import com.augusto.cifras.presentation.setlists.AddToSetlistDialog
import androidx.compose.foundation.layout.heightIn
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
    onPlayFolder: (String) -> Unit = {},
) {
    val container = LocalContext.current.appContainer
    val viewModel: LibraryViewModel = viewModel(
        factory = viewModelFactory { initializer { LibraryViewModel(container.songRepository, container.folderRepository, container.scoreRepository, container.setlistRepository, container.deletions) } }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<SongSummary?>(null) }
    val scoreViewModel: ScoreLibraryViewModel = viewModel(
        factory = viewModelFactory { initializer { ScoreLibraryViewModel(container.scoreRepository, container.setlistRepository, container.folderRepository, container.deletions) } }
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
    // Itens a pôr numa pasta ou num repertório (um só, pelo menu, ou vários, pela seleção).
    var folderToSetlist by remember { mutableStateOf(false) }
    var coloringFolder by remember { mutableStateOf<Folder?>(null) }
    var pickingForFolder by remember { mutableStateOf(false) }
    var folderTarget by remember { mutableStateOf<Targets?>(null) }
    var setlistTarget by remember { mutableStateOf<Targets?>(null) }
    val selection = remember { Selection() }
    val allSetlists by viewModel.allSetlists.collectAsStateWithLifecycle()
    val scoreState by scoreViewModel.uiState.collectAsStateWithLifecycle()
    DuplicateAddDialog(viewModel.adder)
    DuplicateAddDialog(scoreViewModel.adder)
    BackHandler(enabled = selection.active) { selection.clear() }
    val selectionTargets = { Targets(selection.songs.toList(), selection.scores.toList()) }
    // Tela deitada e larga: lista e prévia lado a lado.
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val splitSetting by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
    val twoPane = wide && splitSetting?.librarySplit != false
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    val openSong: (String) -> Unit = { id -> if (twoPane) preview = songPreview(id) else onOpenSong(id) }
    val openScore: (String) -> Unit = { id -> if (twoPane) preview = scorePreview(id) else onOpenScore(id) }
    // A prévia some ao trocar de aba ou ao desligar a tela dividida.
    LaunchedEffect(showScores, twoPane) {
        val p = preview
        if (!twoPane || (p != null && p.startsWith("score:") != showScores)) preview = null
    }
    BackHandler(enabled = preview != null && !selection.active) { preview = null }
    var arrangingFolders by remember { mutableStateOf(false) }
    val folderActions = FolderActions(
        open = viewModel::openFolder,
        rename = { renamingFolder = it },
        move = { movingFolder = it },
        delete = { deletingFolder = it },
        arrange = { arrangingFolders = true },
    )
    if (arrangingFolders) {
        ReorderFoldersDialog(
            folders = state.subfolders.map { it.folder },
            onDismiss = { arrangingFolders = false },
            onSave = { ids -> viewModel.reorderFolders(ids); arrangingFolders = false },
        )
    }
    BackHandler(enabled = state.folderId != null && !selection.active) {
        viewModel.openFolder(state.path.getOrNull(state.path.size - 2)?.id)
    }
    val searching = if (showScores) scoreQuery.isNotBlank() else state.filters.query.isNotBlank()
    val folderHeader: @Composable () -> Unit = {
        if (!searching) {
            FolderBreadcrumb(state.path, viewModel::openFolder)
            FolderRow(state.subfolders, folderActions, onSeeAll = { seeAllFolders = true })
        }
    }

    AccentTheme(if (showScores) splitSetting?.scoreAccentColor else null) {
        Scaffold(
            topBar = {
                if (selection.active) {
                    SelectionTopBar(
                        count = selection.count,
                        onClose = selection::clear,
                        onSelectAll = {
                            if (showScores) {
                                val members = state.scoresInFolder
                                selection.selectScores(scoreState.scores.filter { members == null || it.id in members }.map { it.id })
                            } else {
                                selection.selectSongs(state.songs.map { it.id })
                            }
                        },
                        onAddToFolder = { folderTarget = selectionTargets() },
                        onAddToSetlist = { setlistTarget = selectionTargets() },
                        onRemoveFromFolder = if (state.folderId != null) {
                            {
                                viewModel.removeFromFolder(selection.songs.toList(), selection.scores.toList())
                                selection.clear()
                            }
                        } else null,
                    )
                } else TopAppBar(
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
                val openFolder = state.path.lastOrNull()
                if (openFolder != null && !selection.active) FolderFabs(
                    folder = openFolder,
                    onToSetlist = { folderToSetlist = true },
                    onPlay = { onPlayFolder(openFolder.id) },
                    onRename = { renamingFolder = openFolder },
                    onColor = { coloringFolder = openFolder },
                    onNewSubfolder = { creatingFolder = true },
                    onMoveFolder = { movingFolder = openFolder },
                    onDeleteFolder = { deletingFolder = openFolder },
                    onAddExisting = { pickingForFolder = true },
                    onNewSong = { onAddSong(state.folderId) },
                    onImportSong = { onImport(state.folderId) },
                    onImportPdf = importPdf,
                ) else LibraryActions(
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
                    ScoreFilterBar(scoreViewModel)
                    folderHeader()
                    LibrarySplit(
                        preview,
                        onOpenSong = onOpenSong,
                        onOpenScore = onOpenScore,
                        onClose = { preview = null },
                    ) { listModifier ->
                        Box(listModifier) {
                            ScoreLibrary(
                                scoreViewModel,
                                scoreQuery,
                                members = state.scoresInFolder,
                                onOpen = openScore,
                                onImport = importPdf,
                                selection = selection,
                                onAddToFolder = { folderTarget = Targets(emptyList(), listOf(it.id)) },
                                onRemoveFromFolder = if (state.folderId != null) {
                                    { score -> viewModel.removeFromFolder(emptyList(), listOf(score.id)) }
                                } else null,
                            )
                        }
                    }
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
                    state.totalCount == 0 && state.folderId == null ->
                        EmptyLibrary({ onAddSong(null) }, { onImport(null) })
                    state.songs.isEmpty() && !state.filters.isActive -> Text(
                        "Nenhuma cifra nesta pasta. Use \"Adicionar à pasta\" no menu de uma cifra, ou segure " +
                            "uma cifra na tela inicial para escolher várias de uma vez.",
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
                    else -> {
                    val grid: @Composable (Modifier) -> Unit = { gridModifier -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 320.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 240.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = gridModifier,
                    ) {
                        if (!state.filters.isActive && state.folderId == null && state.recent.isNotEmpty()) {
                            item(key = "recentes", span = { GridItemSpan(maxLineSpan) }) {
                                RecentRow(state.recent, state.mostPlayed, openSong)
                            }
                        }
                        items(state.songs, key = { it.id }) { song ->
                            SongCard(
                                song = song,
                                versions = state.versionCounts[song.versionRoot] ?: 0,
                                folderColors = state.links.foldersOfSong(song.id)
                                    .mapNotNull { state.tree[it] }
                                    .filter { it.id != state.folderId }
                                    .map { it.color },
                                onClick = { openSong(song.id) },
                                onEdit = { onEditSong(song.id) },
                                onToggleFavorite = { viewModel.toggleFavorite(song) },
                                onDelete = { pendingDelete = song },
                                onAddToFolder = { folderTarget = Targets(listOf(song.id), emptyList()) },
                                onRemoveFromFolder = if (state.folderId != null) {
                                    { viewModel.removeFromFolder(listOf(song.id), emptyList()) }
                                } else null,
                                selection = selection,
                            )
                        }
                    } }
                    LibrarySplit(preview, onOpenSong = onOpenSong, onOpenScore = onOpenScore, onClose = { preview = null }, list = grid)
                    }
                }
            }
        }
    }

    pendingDelete?.let { song ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Excluir música?") },
            text = { Text("\"${song.title}\" será removida da biblioteca. Logo depois, dá para desfazer.") },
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
    folderTarget?.let { t ->
        val single = t.songs.singleOrNull()?.let { id -> state.links.foldersOfSong(id) }
            ?: t.scores.singleOrNull()?.takeIf { t.songs.isEmpty() }?.let { id -> state.links.foldersOfScore(id) }
        FolderPickerDialog(
            tree = state.tree,
            title = if (t.count == 1) "Adicionar à pasta" else "Adicionar ${t.count} itens à pasta",
            startFolderId = state.folderId,
            confirmLabel = "Adicionar aqui",
            allowRoot = false,
            marked = single.orEmpty().toSet(),
            onDismiss = { folderTarget = null },
            onPick = { target ->
                if (target != null) {
                    viewModel.addToFolder(t.songs, t.scores, target)
                    val name = state.tree[target]?.name.orEmpty()
                    android.widget.Toast.makeText(
                        context,
                        if (t.count == 1) "Adicionada à pasta $name" else "${t.count} itens adicionados à pasta $name",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
                folderTarget = null
                selection.clear()
            },
            onCreateFolder = { name, parent -> viewModel.createFolder(name, parent) },
        )
    }
    coloringFolder?.let { folder ->
        FolderColorDialog(folder, onDismiss = { coloringFolder = null }) { color ->
            viewModel.setFolderColor(folder.id, color)
            coloringFolder = null
        }
    }
    if (pickingForFolder) {
        val folderId = state.folderId
        SongPickerDialog(
            library = state.library,
            scores = state.allScores,
            title = "Adicionar a \"${state.path.lastOrNull()?.name.orEmpty()}\"",
            onDismiss = { pickingForFolder = false },
            onConfirm = { songIds, scoreIds ->
                if (folderId != null) viewModel.addToFolder(songIds, scoreIds, folderId)
                pickingForFolder = false
            },
        )
    }
    if (folderToSetlist) {
        val folderName = state.path.lastOrNull()?.name.orEmpty()
        val (songs, scores) = remember(state.folderId) { viewModel.folderContents() }
        val parts = listOfNotNull(
            songs.size.takeIf { it > 0 }?.let { if (it == 1) "1 cifra" else "$it cifras" },
            scores.size.takeIf { it > 0 }?.let { if (it == 1) "1 partitura" else "$it partituras" },
        ).joinToString(" e ")
        AlertDialog(
            onDismissRequest = { folderToSetlist = false },
            title = { Text("Virar repertório") },
            text = {
                Text(
                    if (parts.isEmpty()) "A pasta \"$folderName\" está vazia."
                    else "Criar o repertório \"$folderName\" com $parts desta pasta, em ordem alfabética? " +
                        "Depois dá para mudar a ordem no repertório."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createSetlistWith(folderName, songs.map { it.id }, scores.map { it.id })
                        android.widget.Toast.makeText(context, "Repertório \"$folderName\" criado", android.widget.Toast.LENGTH_SHORT).show()
                        folderToSetlist = false
                    },
                    enabled = parts.isNotEmpty(),
                ) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { folderToSetlist = false }) { Text("Cancelar") } },
        )
    }
    setlistTarget?.let { t ->
        AddToSetlistDialog(
            setlists = allSetlists,
            onDismiss = { setlistTarget = null },
            onPick = { id ->
                viewModel.addToSetlist(id, t.songs, t.scores)
                val name = allSetlists.firstOrNull { it.id == id }?.name.orEmpty()
                android.widget.Toast.makeText(
                    context,
                    if (t.count == 1) "Adicionada ao repertório $name" else "${t.count} itens adicionados ao repertório $name",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
                setlistTarget = null
                selection.clear()
            },
            onCreate = { name ->
                viewModel.createSetlistWith(name, t.songs, t.scores)
                setlistTarget = null
                selection.clear()
            },
        )
    }
}

@Composable
private fun SongCard(
    song: SongSummary,
    versions: Int,
    folderColors: List<Long?>,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onAddToFolder: () -> Unit,
    onRemoveFromFolder: (() -> Unit)?,
    selection: Selection,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val selected = song.id in selection.songs
    Card(
        colors = selectedCardColors(selected),
        modifier = Modifier
            .fillMaxWidth()
            .selectableCard(selection.active, onClick) { selection.toggleSong(song.id) },
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selection.active) SelectionMark(selected)
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Bolinhas com a cor das pastas onde a música está.
                    if (folderColors.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            val fallback = MaterialTheme.colorScheme.primary
                            folderColors.take(4).forEach { c ->
                                Box(Modifier.size(8.dp).background(c?.let { Color(it) } ?: fallback, CircleShape))
                            }
                        }
                    }
                    Text(
                        song.artist.ifBlank { "Artista não informado" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (versions > 1) {
                        Text(
                            "$versions versões",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    } else if (song.versionName != null && song.versionGroup != null) {
                        Text(
                            song.versionName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (!selection.active) IconButton(onClick = onToggleFavorite) {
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
            if (!selection.active) Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Editar") }, onClick = { menuOpen = false; onEdit() })
                    DropdownMenuItem(text = { Text("Adicionar à pasta") }, onClick = { menuOpen = false; onAddToFolder() })
                    onRemoveFromFolder?.let { remove ->
                        DropdownMenuItem(text = { Text("Tirar desta pasta") }, onClick = { menuOpen = false; remove() })
                    }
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
private fun RecentRow(recent: List<SongSummary>, mostPlayed: List<SongSummary>, onOpenSong: (String) -> Unit) {
    var showMostPlayed by rememberSaveable { mutableStateOf(false) }
    val songs = if (showMostPlayed && mostPlayed.isNotEmpty()) mostPlayed else recent
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(false to "Recentes", true to "Mais tocadas").forEach { (most, label) ->
                if (most && mostPlayed.isEmpty()) return@forEach
                val active = showMostPlayed == most
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { showMostPlayed = most },
                )
            }
        }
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
                            listOfNotNull(
                                song.artist.ifBlank { null },
                                song.originalKey,
                                if (showMostPlayed) "${song.playCount}×" else null,
                            ).joinToString(" · "),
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

/** Cifras e partituras escolhidas para uma ação. */
private data class Targets(val songs: List<String>, val scores: List<String>) {
    val count: Int get() = songs.size + scores.size
}
