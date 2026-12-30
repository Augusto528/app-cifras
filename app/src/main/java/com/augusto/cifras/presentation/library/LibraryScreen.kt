package com.augusto.cifras.presentation.library

import com.augusto.cifras.presentation.components.isShort
import com.augusto.cifras.presentation.components.isPresenter
import com.augusto.cifras.presentation.components.isNarrow
import androidx.compose.runtime.key
import androidx.compose.material3.Button
import com.augusto.cifras.presentation.components.favoriteColor
import com.augusto.cifras.presentation.components.SettingsAction
import com.augusto.cifras.presentation.components.SearchField
import com.augusto.cifras.presentation.components.KeyBadge
import com.augusto.cifras.presentation.components.CardShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Wifi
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
import com.augusto.cifras.domain.model.StudyStatus
import com.augusto.cifras.presentation.components.StudyStatusDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onAddSong: (folderId: String?) -> Unit,
    onOpenSong: (String) -> Unit,
    onEditSong: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onImport: (folderId: String?) -> Unit,
    onCreateSetlist: () -> Unit,
    onOpenScore: (String) -> Unit = {},
    onPlayFolder: (String) -> Unit = {},
    /** Aba ativa (cifras ou partituras), escolhida na barra de baixo. */
    showScores: Boolean = false,
    onShowScores: (Boolean) -> Unit = {},
    onOpenSetlist: (String) -> Unit = {},
    onPlaySetlist: (String) -> Unit = {},
    onFollowStage: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    /** Abre o Cifra Club direto, para buscar e importar. */
    onSearchWeb: (folderId: String?) -> Unit = {},
) {
    val presenter = isPresenter()
    val narrow = isNarrow()
    val short = isShort()
    val container = LocalContext.current.appContainer
    val viewModel: LibraryViewModel = viewModel(
        factory = viewModelFactory { initializer { LibraryViewModel(container.songRepository, container.folderRepository, container.scoreRepository, container.setlistRepository, container.deletions, container.groupRepository) } }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<SongSummary?>(null) }
    val scoreViewModel: ScoreLibraryViewModel = viewModel(
        factory = viewModelFactory { initializer { ScoreLibraryViewModel(container.scoreRepository, container.setlistRepository, container.folderRepository, container.deletions) } }
    )
    var groupTarget by remember { mutableStateOf<Targets?>(null) }
    var managingGroups by remember { mutableStateOf(false) }
    var renamingGroup by remember { mutableStateOf<com.augusto.cifras.domain.model.LibraryGroup?>(null) }
    var deletingGroup by remember { mutableStateOf<com.augusto.cifras.domain.model.LibraryGroup?>(null) }
    var choosingStatus by remember { mutableStateOf<SongSummary?>(null) }
    var syncDialog by remember { mutableStateOf(false) }
    // Aba de categoria escolhida (vale para cifras e partituras); só no início e sem pesquisa.
    var groupTab by rememberSaveable { mutableStateOf<String?>(null) }
    var scoreQuery by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            onShowScores(true)
            scoreViewModel.import(uris, state.folderId) { ok, failed -> importToast(context, ok, failed) }
        }
    }
    val importPdf = { pickPdf.launch(arrayOf("application/pdf")) }

    // Pastas: diálogos abertos e ações.
    var creatingFolder by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<Folder?>(null) }
    var movingFolder by remember { mutableStateOf<Folder?>(null) }
    var deletingFolder by remember { mutableStateOf<Folder?>(null) }
    // Itens a pôr numa pasta ou num repertório (um só, pelo menu, ou vários, pela seleção).
    var folderToSetlist by remember { mutableStateOf(false) }
    var coloringFolder by remember { mutableStateOf<Folder?>(null) }
    var pickingForFolder by remember { mutableStateOf(false) }
    var folderTarget by remember { mutableStateOf<Targets?>(null) }
    var setlistTarget by remember { mutableStateOf<Targets?>(null) }
    val selection = remember { Selection() }
    val allSetlists by viewModel.allSetlists.collectAsStateWithLifecycle()
    val scoreState by scoreViewModel.uiState.collectAsStateWithLifecycle()
    val scoreFilters by scoreViewModel.filters.collectAsStateWithLifecycle()
    DuplicateAddDialog(viewModel.adder)
    DuplicateAddDialog(scoreViewModel.adder)
    BackHandler(enabled = selection.active) { selection.clear() }
    val selectionTargets = { Targets(selection.songs.toList(), selection.scores.toList()) }
    // Tela deitada e larga: lista e prévia lado a lado.
    val wide = LocalConfiguration.current.screenWidthDp >= 600 && !short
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
    val playSetlist = onPlaySetlist.takeIf { presenter }
    val searching = if (showScores) scoreQuery.isNotBlank() else state.filters.query.isNotBlank()
    val folderHeader: @Composable () -> Unit = {
        if (!searching) {
            FolderBreadcrumb(state.path, viewModel::openFolder)
            ScrollingFolderRow(
                state.subfolders,
                folderActions,
                Modifier.padding(horizontal = 16.dp),
                enabled = !selection.active,
            )
        }
    }

    val songGroups = if (state.folderId == null && state.filters.query.isBlank()) state.groups else emptyList()
    val scoreGroups = if (state.folderId == null && scoreQuery.isBlank()) state.groups else emptyList()
    val tabSongs = LibrarySearch.inGroup(state.songs, songGroups, groupTab) { it.groupId }

    AccentTheme(if (showScores) splitSetting?.scoreAccentColor else splitSetting?.accentColor) {
        Scaffold(
            topBar = {
                if (selection.active) {
                    SelectionTopBar(
                        count = selection.count,
                        onClose = selection::clear,
                        onSelectAll = {
                            if (showScores) {
                                val shown = scoreViewModel.visible(scoreState.scores, scoreQuery, state.scoresInFolder, scoreFilters)
                                selection.selectScores(LibrarySearch.inGroup(shown, scoreGroups, groupTab) { it.groupId }.map { it.id })
                            } else {
                                selection.selectSongs(tabSongs.map { it.id })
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
                        onMoveToGroup = { groupTarget = selectionTargets() },
                    )
                } else Box {
                TopAppBar(
                    title = { Text(if (showScores) "Partituras" else "Cifras", fontWeight = FontWeight.SemiBold) },
                    actions = {
                        IconButton(onClick = onOpenCalendar) { Icon(Icons.Filled.CalendarMonth, contentDescription = "Calendário") }
                        if (presenter) {
                        val syncing by container.stageSync.role.collectAsStateWithLifecycle()
                        IconButton(onClick = { syncDialog = true }) {
                            Icon(
                                Icons.Filled.Wifi,
                                contentDescription = "Palco sincronizado",
                                tint = if (syncing != com.augusto.cifras.data.sync.SyncRole.IDLE) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        }
                        SettingsAction(onOpenSettings)
                    },
                )
                // Pílula dos eventos dos próximos dias, no centro da barra (no celular, abaixo dela).
                if (!narrow && state.upcomingEvents.isNotEmpty()) Box(
                    Modifier
                        .matchParentSize()
                        .windowInsetsPadding(TopAppBarDefaults.windowInsets),
                    contentAlignment = Alignment.Center,
                ) {
                    EventPill(state.upcomingEvents, onOpen = onOpenSetlist, onPlay = playSetlist, modifier = Modifier.width(if (short) 320.dp else 400.dp))
                }
                }
            },
            floatingActionButton = {
                val openFolder = state.path.lastOrNull()
                if (openFolder != null && !selection.active) FolderFabs(
                    folder = openFolder,
                    onToSetlist = { folderToSetlist = true },
                    onPlay = if (presenter) ({ onPlayFolder(openFolder.id) }) else null,
                    onRename = { renamingFolder = openFolder },
                    onColor = { coloringFolder = openFolder },
                    onNewSubfolder = { creatingFolder = true },
                    onMoveFolder = { movingFolder = openFolder },
                    onDeleteFolder = { deletingFolder = openFolder },
                    onAddExisting = { pickingForFolder = true },
                    onNewSong = { onAddSong(state.folderId) },
                    onImportSong = { onImport(state.folderId) },
                    onImportPdf = importPdf,
                    onSearchWeb = if (presenter) null else ({ onSearchWeb(state.folderId) }),
                ) else LibraryActions(
                    onAddSong = { onAddSong(state.folderId) },
                    onImport = { onImport(state.folderId) },
                    onCreateSetlist = onCreateSetlist,
                    onImportPdf = importPdf,
                    onNewFolder = { creatingFolder = true },
                    onGroups = { managingGroups = true },
                    onSearchWeb = if (presenter) null else ({ onSearchWeb(state.folderId) }),
                )
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
            // Mesmo efeito de troca das outras abas (que trocam de tela).
            androidx.compose.animation.Crossfade(showScores, animationSpec = androidx.compose.animation.core.tween(TAB_FADE_MS), label = "aba") { scoresTab ->
            Column(Modifier.fillMaxSize()) {
                if (narrow && !searching && !selection.active && state.upcomingEvents.isNotEmpty()) EventPill(
                    state.upcomingEvents,
                    onOpen = onOpenSetlist,
                    onPlay = playSetlist,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
                if (scoresTab) {
                    SearchRow(short) { rowItem ->
                    SearchField(scoreQuery, { scoreQuery = it }, "Pesquisar partituras", rowItem.padding(horizontal = 16.dp, vertical = 4.dp))
                    val atRoot = state.folderId == null && scoreQuery.isBlank()
                    QuickRow(
                        if (atRoot) LibrarySearch.recentScores(state.allScores).map { RecentItem(it.id, it.title, null, it.playCount) } else emptyList(),
                        if (atRoot) LibrarySearch.mostPlayedScores(state.allScores).map { RecentItem(it.id, it.title, null, it.playCount) } else emptyList(),
                        onOpen = openScore,
                        modifier = rowItem,
                    ) {
                        FilterButton(
                            scoreFilters,
                            scoreViewModel::setFilters,
                            artists = LibrarySearch.artistsOf(state.allScores.map { it.artist }),
                        )
                    }
                    }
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
                                openId = preview?.removePrefix("score:"),
                                onOpen = openScore,
                                onImport = importPdf,
                                selection = selection,
                                onAddToFolder = { folderTarget = Targets(emptyList(), listOf(it.id)) },
                                onRemoveFromFolder = if (state.folderId != null) {
                                    { score -> viewModel.removeFromFolder(emptyList(), listOf(score.id)) }
                                } else null,
                                groups = scoreGroups,
                                groupTab = groupTab,
                                onGroupTab = { groupTab = it },
                                onManageGroups = { managingGroups = true },
                                onMoveToGroup = { groupTarget = Targets(emptyList(), listOf(it.id)) },
                            )
                        }
                    }
                    return@Column
                }
                SearchRow(short) { rowItem ->
                SearchField(
                    state.filters.query,
                    viewModel::onQueryChange,
                    if (narrow || short) "Título, artista ou letra" else "Pesquisar por título, artista ou trecho da letra",
                    rowItem.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                if (state.totalCount > 0) {
                    val atRoot = state.folderId == null && state.filters.query.isBlank()
                    QuickRow(
                        if (atRoot) state.recent.map { RecentItem(it.id, it.title, it.originalKey, it.playCount) } else emptyList(),
                        if (atRoot) state.mostPlayed.map { RecentItem(it.id, it.title, it.originalKey, it.playCount) } else emptyList(),
                        if (atRoot) state.forgotten.map { RecentItem(it.id, it.title, LibrarySearch.ago(it.lastPlayedAt ?: 0, System.currentTimeMillis()), it.playCount) } else emptyList(),
                        openSong,
                        rowItem,
                    ) {
                        FilterButton(
                            state.filters,
                            viewModel::setFilters,
                            artists = state.artists,
                            keys = state.keys,
                            withStatus = true,
                            countText = "${state.songs.size} de ${state.totalCount}",
                        )
                    }
                }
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
                    val songCard: @Composable (SongSummary) -> Unit = { song ->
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
                                open = preview == songPreview(song.id),
                                onMoveToGroup = { groupTarget = Targets(listOf(song.id), emptyList()) },
                                onStatus = { choosingStatus = song },
                            )
                    }
                    val grid: @Composable (Modifier) -> Unit = { gridModifier ->
                        Column(gridModifier) {
                            GroupTabs(state.songs, songGroups, groupTab, { groupTab = it }, { managingGroups = true }) { it.groupId }
                            // Cada categoria começa do topo da lista.
                            key(groupTab) {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 320.dp),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = if (state.folderId == null) 104.dp else 296.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    items(tabSongs, key = { it.id }) { song -> songCard(song) }
                                }
                            }
                        }
                    }
                    LibrarySplit(preview, onOpenSong = onOpenSong, onOpenScore = onOpenScore, onClose = { preview = null }, list = grid)
                    }
                }
            }
            }
            }
        }
    }

    if (managingGroups) {
        ManageGroupsDialog(
            groups = state.groups,
            onCreate = { viewModel.createGroup(it) },
            onRename = { renamingGroup = it },
            onMove = { g, d -> viewModel.shiftGroup(g.id, d) },
            onDelete = { deletingGroup = it },
            onDismiss = { managingGroups = false },
        )
    }
    groupTarget?.let { t ->
        MoveToGroupDialog(
            groups = state.groups,
            current = t.songs.singleOrNull()?.let { id -> state.library.firstOrNull { it.id == id }?.groupId }
                ?: t.scores.singleOrNull()?.let { id -> state.allScores.firstOrNull { it.id == id }?.groupId },
            count = t.count,
            onPick = { id -> viewModel.moveToGroup(t.songs, id, t.scores); groupTarget = null; selection.clear() },
            onCreate = { name -> viewModel.createGroup(name, t.songs, t.scores); groupTarget = null; selection.clear() },
            onDismiss = { groupTarget = null },
        )
    }
    renamingGroup?.let { g ->
        GroupNameDialog("Renomear categoria", g.name, onDismiss = { renamingGroup = null }) { viewModel.renameGroup(g.id, it); renamingGroup = null }
    }
    deletingGroup?.let { g ->
        AlertDialog(
            onDismissRequest = { deletingGroup = null },
            title = { Text("Excluir a categoria \"${g.name}\"?") },
            text = { Text("As músicas e partituras dela continuam na biblioteca, sem categoria.") },
            confirmButton = { TextButton(onClick = { viewModel.deleteGroup(g.id); deletingGroup = null }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { deletingGroup = null }) { Text("Cancelar") } },
        )
    }
    if (syncDialog) {
        com.augusto.cifras.presentation.sync.StageSyncDialog(
            onFollow = { syncDialog = false; onFollowStage() },
            onDismiss = { syncDialog = false },
        )
    }

    choosingStatus?.let { song ->
        StudyStatusDialog(song.studyStatus, onPick = { viewModel.setStudyStatus(song.id, it); choosingStatus = null }, onDismiss = { choosingStatus = null })
    }
    pendingDelete?.let { song ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Excluir música?") },
            text = { Text("\"${song.title}\" será removida da biblioteca. Ela fica 30 dias na lixeira, nas Configurações.") },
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
                Button(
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

/** Situação de estudo no cartão; "Pronta" chama menos atenção que o que falta estudar. */
@Composable
private fun StatusTag(status: StudyStatus) {
    val pending = status != StudyStatus.READY
    Text(
        status.label,
        style = MaterialTheme.typography.labelSmall,
        color = if (pending) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .background(if (pending) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.small)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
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
    /** Se é a cifra aberta na prévia ao lado. */
    open: Boolean = false,
    onMoveToGroup: () -> Unit = {},
    onStatus: () -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val selected = song.id in selection.songs
    Card(
        shape = CardShape,
        colors = selectedCardColors(selected, open),
        border = openCardBorder(open),
        modifier = Modifier
            .fillMaxWidth()
            .selectableCard(selection.active, onClick) { selection.toggleSong(song.id) },
    ) {
        Row(
            Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selection.active) SelectionMark(selected)
            // Tom na frente, para bater o olho; sem tom, um traço mantém o alinhamento.
            val key = song.originalKey?.takeIf { it.isNotBlank() }
            KeyBadge(key ?: "–", Modifier.padding(end = 12.dp), muted = key == null)
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val hasDetails = song.artist.isNotBlank() || folderColors.isNotEmpty() || versions > 1 || song.studyStatus != null ||
                    (song.versionName != null && song.versionGroup != null)
                if (hasDetails) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Bolinhas com a cor das pastas onde a música está.
                    if (folderColors.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            val fallback = MaterialTheme.colorScheme.primary
                            folderColors.take(4).forEach { c ->
                                Box(Modifier.size(8.dp).background(c?.let { Color(it) } ?: fallback, CircleShape))
                            }
                        }
                    }
                    if (song.artist.isNotBlank()) Text(
                        song.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    song.studyStatus?.let { StatusTag(it) }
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
            // Estrela só nas favoritas; as outras se marcam pelo menu.
            if (song.isFavorite && !selection.active) IconButton(onClick = onToggleFavorite) {
                Icon(Icons.Filled.Star, contentDescription = "Remover dos favoritos", tint = favoriteColor())
            }
            // Andamento, para escolher músicas de ritmo parecido.
            song.bpm?.takeIf { !isNarrow() }?.let { bpm ->
                Text(
                    "♩ $bpm",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            if (!selection.active) Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Editar") }, onClick = { menuOpen = false; onEdit() })
                    if (!song.isFavorite) {
                        DropdownMenuItem(text = { Text("Adicionar aos favoritos") }, onClick = { menuOpen = false; onToggleFavorite() })
                    }
                    DropdownMenuItem(text = { Text("Adicionar à pasta") }, onClick = { menuOpen = false; onAddToFolder() })
                    DropdownMenuItem(text = { Text("Categoria") }, onClick = { menuOpen = false; onMoveToGroup() })
                    DropdownMenuItem(text = { Text("Situação") }, onClick = { menuOpen = false; onStatus() })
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

/** Botão redondo de inserir, que abre as opções de criação (acordes e repertórios ficam na barra de baixo). */
@Composable
private fun LibraryActions(
    onAddSong: () -> Unit,
    onImport: () -> Unit,
    onCreateSetlist: () -> Unit,
    onImportPdf: () -> Unit,
    onNewFolder: () -> Unit,
    onGroups: () -> Unit,
    /** Só no editor: atalho para a busca no site. */
    onSearchWeb: (() -> Unit)?,
) {
    var menu by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box {
            FloatingActionButton(
                onClick = { menu = true },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Icon(Icons.Filled.Add, contentDescription = "Adicionar") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                onSearchWeb?.let { search ->
                    DropdownMenuItem(
                        text = { Text("Buscar no Cifra Club") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        onClick = { menu = false; search() },
                    )
                }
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
                    text = { Text("Categorias") },
                    leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null) },
                    onClick = { menu = false; onGroups() },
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

/** Busca e linha de recentes: uma embaixo da outra ou, no celular deitado, lado a lado. */
@Composable
private fun SearchRow(sideBySide: Boolean, content: @Composable (item: Modifier) -> Unit) {
    if (sideBySide) Row(verticalAlignment = Alignment.CenterVertically) { content(Modifier.weight(1f)) } else content(Modifier)
}

/** Duração do efeito ao trocar de aba (igual entre todas as abas). */
const val TAB_FADE_MS = 250

/**
 * Eventos dos próximos 3 dias numa pílula no topo: nome, data, número de músicas e o botão de
 * tocar em sequência. Com mais de um evento, arrasta-se para os lados dentro dela.
 */
@Composable
private fun EventPill(
    events: List<com.augusto.cifras.domain.model.Setlist>,
    onOpen: (String) -> Unit,
    /** Nulo no modo editor, sem o botão de tocar. */
    onPlay: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val pager = androidx.compose.foundation.pager.rememberPagerState { events.size }
    val dateFormat = remember { java.time.format.DateTimeFormatter.ofPattern("dd/MM") }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.height(44.dp),
    ) {
        Box {
            androidx.compose.foundation.pager.HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                val event = events[page]
                // Data à esquerda, nome no centro, músicas e tocar à direita.
                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable { onOpen(event.id) }
                        .padding(start = 18.dp, end = 4.dp),
                ) {
                    Text(
                        java.time.LocalDate.ofEpochDay(event.eventDate ?: 0).format(dateFormat),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.align(Alignment.CenterStart),
                    )
                    Text(
                        event.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = if (onPlay == null) 60.dp else 76.dp),
                    )
                    Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            event.songCount.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.semantics { contentDescription = "${event.songCount} músicas" },
                        )
                        Spacer(Modifier.width(if (onPlay == null) 14.dp else 8.dp))
                        if (onPlay != null) androidx.compose.material3.FilledIconButton(
                            onClick = { onPlay(event.id) },
                            modifier = Modifier.size(36.dp),
                        ) { Icon(Icons.Filled.PlayArrow, contentDescription = "Tocar ${event.name} em sequência") }
                    }
                }
            }
            if (events.size > 1) Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                repeat(events.size) { i ->
                    Box(
                        Modifier
                            .size(4.dp)
                            .background(
                                LocalContentColor.current.copy(alpha = if (i == pager.currentPage) 0.9f else 0.35f),
                                CircleShape,
                            )
                    )
                }
            }
        }
    }
}


/** Cifras e partituras escolhidas para uma ação. */
private data class Targets(val songs: List<String>, val scores: List<String>) {
    val count: Int get() = songs.size + scores.size
}
