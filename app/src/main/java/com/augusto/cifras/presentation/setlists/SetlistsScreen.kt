package com.augusto.cifras.presentation.setlists

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilledIconButton
import com.augusto.cifras.presentation.components.isPresenter
import com.augusto.cifras.presentation.components.isNarrow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import com.augusto.cifras.presentation.components.highlightBrush
import com.augusto.cifras.presentation.components.SettingsAction
import com.augusto.cifras.presentation.components.SearchField
import com.augusto.cifras.presentation.components.CardShape
import kotlinx.coroutines.launch
import com.augusto.cifras.presentation.settings.rememberRestorePicker
import com.augusto.cifras.domain.model.SetlistWhen
import com.augusto.cifras.domain.model.SetlistGroups
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Clear
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.clickable
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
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
import com.augusto.cifras.data.sync.SetlistShare
import com.augusto.cifras.domain.model.Setlist
import androidx.compose.material.icons.filled.QrCodeScanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetlistsScreen(
    startCreating: Boolean = false,
    onBack: () -> Unit,
    onOpenSetlist: (String) -> Unit,
    onPlaySetlist: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
) {
    val container = LocalContext.current.appContainer
    val viewModel: SetlistsViewModel = viewModel(
        factory = viewModelFactory { initializer { SetlistsViewModel(container.setlistRepository, container.deletions) } }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var creating by rememberSaveable { mutableStateOf(startCreating) }
    var renaming by remember { mutableStateOf<Setlist?>(null) }
    var deleting by remember { mutableStateOf<Setlist?>(null) }
    var dating by remember { mutableStateOf<Setlist?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var show by rememberSaveable { mutableStateOf(SetlistWhen.ALL) }
    var archivedOpen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importMessage by remember { mutableStateOf<String?>(null) }
    var loadFrom by remember { mutableStateOf<((() -> java.io.InputStream?) -> Unit)?>(null) }
    var importMenu by remember { mutableStateOf(false) }
    val importFile = rememberRestorePicker(onBusy = {}, onMessage = { importMessage = it }, resultTitle = "Repertório importado", onLoader = { loadFrom = it })
    LaunchedEffect(importMessage) {
        importMessage?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }
    val presenter = isPresenter()
    val today = remember { todayEpochDay() }
    val groups = remember(state.setlists, query, show, today) { SetlistGroups.of(state.setlists, today, query, show) }

    Scaffold(
        topBar = {
            TopAppBar(
                // É uma aba da barra de baixo: sem seta de voltar, como Cifras e Partituras.
                title = { Text("Repertórios", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = onOpenCalendar) { Icon(Icons.Filled.CalendarMonth, contentDescription = "Calendário") }
                    Box {
                        IconButton(onClick = { importMenu = true }) { Icon(Icons.Filled.FileOpen, contentDescription = "Importar repertório recebido") }
                        DropdownMenu(expanded = importMenu, onDismissRequest = { importMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Abrir arquivo") },
                                leadingIcon = { Icon(Icons.Filled.FileOpen, contentDescription = null) },
                                onClick = { importMenu = false; importFile() },
                            )
                            DropdownMenuItem(
                                text = { Text("Ler QR code") },
                                leadingIcon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null) },
                                onClick = {
                                    importMenu = false
                                    scanSetlist(context) { code ->
                                        loadFrom?.invoke {
                                            val file = java.io.File(context.cacheDir, "recebido.zip")
                                            SetlistShare.receive(code, file)
                                            file.inputStream()
                                        }
                                    }
                                },
                            )
                        }
                    }
                    SettingsAction(onOpenSettings)
                },
            )
        },
        floatingActionButton = {
            androidx.compose.material3.FloatingActionButton(
                onClick = { creating = true },
                shape = androidx.compose.foundation.shape.CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Icon(Icons.Filled.Add, contentDescription = "Novo repertório") }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.setlists.isEmpty() -> Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text("Nenhum repertório ainda", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Crie um repertório para juntar as músicas de um culto, show ou ensaio e tocá-las em sequência.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 320.dp),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "busca", span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SearchField(query, { query = it }, "Pesquisar repertórios")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = show == SetlistWhen.ALL, onClick = { show = SetlistWhen.ALL }, label = { Text("Todos") })
                                FilterChip(selected = show == SetlistWhen.UPCOMING, onClick = { show = SetlistWhen.UPCOMING }, label = { Text("Próximos") })
                                FilterChip(selected = show == SetlistWhen.ARCHIVED, onClick = { show = SetlistWhen.ARCHIVED }, label = { Text("Arquivados") })
                            }
                        }
                    }
                    if (groups.isEmpty) {
                        item(key = "vazio", span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                when {
                                    query.isNotBlank() -> "Nenhum repertório com esse nome."
                                    show == SetlistWhen.UPCOMING -> "Nenhum repertório com data marcada daqui para frente. Use \"Data do evento\" no menu de um repertório."
                                    else -> "Nenhum repertório arquivado. Os que têm data passada aparecem aqui."
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    }
                    val setlistCard: @Composable (Setlist, Boolean) -> Unit = { setlist, featured ->
                        SetlistCard(
                            setlist = setlist,
                            today = today,
                            onClick = { onOpenSetlist(setlist.id) },
                            featured = featured,
                            onPlay = if (featured && presenter) ({ onPlaySetlist(setlist.id) }) else null,
                            onRename = { renaming = setlist },
                            onDate = { dating = setlist },
                            onDuplicate = { viewModel.duplicate(setlist) { id -> onOpenSetlist(id) } },
                            onShare = { scope.launch { shareSetlist(context, container.backupRepository, setlist.id, setlist.name) } },
                            onDelete = { deleting = setlist },
                        )
                    }
                    val card: LazyGridScope.(List<Setlist>) -> Unit = { list ->
                        items(list, key = { it.id }) { setlist -> setlistCard(setlist, false) }
                    }
                    if (groups.upcoming.isNotEmpty()) {
                        if (show == SetlistWhen.ALL) item(key = "h-proximos", span = { GridItemSpan(maxLineSpan) }) { GroupHeader("Próximos") }
                        // O mais próximo em destaque, na largura toda e com o botão de tocar.
                        val next = groups.upcoming.first()
                        item(key = next.id, span = { GridItemSpan(maxLineSpan) }) { setlistCard(next, true) }
                        card(groups.upcoming.drop(1))
                    }
                    if (groups.undated.isNotEmpty()) {
                        if (groups.upcoming.isNotEmpty()) item(key = "h-semdata", span = { GridItemSpan(maxLineSpan) }) { GroupHeader("Sem data") }
                        card(groups.undated)
                    }
                    if (groups.archived.isNotEmpty()) {
                        val open = archivedOpen || show == SetlistWhen.ARCHIVED || query.isNotBlank()
                        item(key = "h-arquivados", span = { GridItemSpan(maxLineSpan) }) {
                            GroupHeader(
                                "Arquivados (${groups.archived.size})",
                                expanded = open,
                                onToggle = if (show == SetlistWhen.ARCHIVED || query.isNotBlank()) null else ({ archivedOpen = !archivedOpen }),
                            )
                        }
                        if (open) card(groups.archived)
                    }
                }
            }
        }
    }

    if (creating) {
        SetlistNameDialog(
            title = "Novo repertório",
            confirmLabel = "Criar",
            onDismiss = { creating = false },
            onConfirm = { name ->
                creating = false
                viewModel.create(name) { id -> onOpenSetlist(id) }
            },
        )
    }
    renaming?.let { setlist ->
        SetlistNameDialog(
            title = "Renomear repertório",
            initial = setlist.name,
            onDismiss = { renaming = null },
            onConfirm = { name -> viewModel.rename(setlist.id, name); renaming = null },
        )
    }
    dating?.let { setlist ->
        EventDateDialog(
            initial = setlist.eventDate,
            onDismiss = { dating = null },
            onPick = { day -> viewModel.setEventDate(setlist.id, day); dating = null },
        )
    }
    deleting?.let { setlist ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Excluir repertório?") },
            text = { Text("\"${setlist.name}\" será excluído e fica 30 dias na lixeira, nas Configurações. As músicas continuam na biblioteca.") },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(setlist.id); deleting = null }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
}

/** Título de grupo na lista; com [onToggle], abre e fecha (usado em "Arquivados"). */
@Composable
private fun GroupHeader(text: String, expanded: Boolean = true, onToggle: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onToggle != null) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        if (onToggle != null) {
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Esconder" else "Mostrar",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Cartão de um repertório; [featured] é o destaque do próximo evento, com o botão de tocar em [onPlay]. */
@Composable
private fun SetlistCard(
    setlist: Setlist,
    today: Long,
    onClick: () -> Unit,
    featured: Boolean,
    onPlay: (() -> Unit)?,
    onRename: () -> Unit,
    onDate: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    // No destaque, os textos usam a cor feita para o fundo colorido.
    val soft = if (featured) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    val accent = if (featured) scheme.onPrimaryContainer else scheme.primary
    Card(
        onClick = onClick,
        shape = CardShape,
        colors = CardDefaults.cardColors(
            containerColor = scheme.surfaceContainerHigh,
            contentColor = if (featured) scheme.onPrimaryContainer else scheme.onSurface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .then(if (featured) Modifier.background(highlightBrush()) else Modifier)
                .padding(start = if (featured) 24.dp else 16.dp, top = if (featured) 24.dp else 12.dp, bottom = if (featured) 24.dp else 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    setlist.name,
                    style = if (featured) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                setlist.eventDate?.let { day ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Filled.Event,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (day >= today) accent else soft,
                        )
                        Text(
                            listOfNotNull(eventDateText(day, today), SetlistGroups.countdown(day, today).takeIf { featured }).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (day >= today) accent else soft,
                        )
                    }
                }
                val count = when (setlist.songCount) {
                    0 -> "Vazio"
                    1 -> "1 música"
                    else -> "${setlist.songCount} músicas"
                }
                val time = SetlistGroups.duration(setlist.totalSeconds)?.let { t ->
                    if (setlist.untimed > 0) "≈ $t + ${setlist.untimed} sem duração" else "≈ $t"
                }
                Text(
                    listOfNotNull(count, time).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = soft,
                )
            }
            if (onPlay != null && isNarrow()) FilledIconButton(onClick = onPlay, enabled = setlist.songCount > 0) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Tocar")
            } else if (onPlay != null) Button(
                onClick = onPlay,
                enabled = setlist.songCount > 0,
                contentPadding = PaddingValues(horizontal = 24.dp),
                modifier = Modifier.height(56.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text("Tocar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Renomear") }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { menu = false; onRename() })
                    DropdownMenuItem(
                        text = { Text(if (setlist.eventDate == null) "Data do evento" else "Mudar a data") },
                        leadingIcon = { Icon(Icons.Filled.Event, null) },
                        onClick = { menu = false; onDate() },
                    )
                    DropdownMenuItem(text = { Text("Duplicar") }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Compartilhar") }, leadingIcon = { Icon(Icons.Filled.Share, null) }, onClick = { menu = false; onShare() })
                    DropdownMenuItem(text = { Text("Excluir") }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}
