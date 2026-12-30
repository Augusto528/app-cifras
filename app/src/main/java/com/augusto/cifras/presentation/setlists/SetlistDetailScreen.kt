package com.augusto.cifras.presentation.setlists

import androidx.compose.material3.FilledIconButton
import com.augusto.cifras.presentation.components.isPresenter
import com.augusto.cifras.presentation.components.isNarrow
import com.augusto.cifras.domain.model.SetlistGroups
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.rememberLazyListState
import com.augusto.cifras.presentation.components.highlightBrush
import com.augusto.cifras.presentation.components.KeyBadge
import com.augusto.cifras.presentation.components.CardShape
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.Event
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.filled.Share
import com.augusto.cifras.presentation.components.ColorOption
import com.augusto.cifras.presentation.components.ColorChooser
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.augusto.cifras.presentation.components.ExportDialog
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.augusto.cifras.appContainer
import com.augusto.cifras.domain.model.SetlistEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetlistDetailScreen(
    setlistId: String,
    onBack: () -> Unit,
    onPlay: (entry: SetlistEntry, index: Int) -> Unit,
) {
    val container = LocalContext.current.appContainer
    val viewModel: SetlistDetailViewModel = viewModel(
        key = "setlist-$setlistId",
        factory = viewModelFactory {
            initializer { SetlistDetailViewModel(setlistId, container.setlistRepository, container.songRepository, container.scoreRepository, container.deletions, container.settingsRepository) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rehearsals by remember(setlistId) { container.rehearsals.observeOf(setlistId) }.collectAsStateWithLifecycle(emptyList())
    var editingRehearsal by remember { mutableStateOf<com.augusto.cifras.data.entity.RehearsalEntity?>(null) }
    val rehearsalScope = androidx.compose.runtime.rememberCoroutineScope()
    DuplicateAddDialog(viewModel.adder)
    var picking by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var editingSeparator by remember { mutableStateOf<SetlistEntry?>(null) }
    var newSeparatorAt by remember { mutableStateOf<Int?>(null) }
    var editingNote by remember { mutableStateOf<SetlistEntry?>(null) }
    var choosingVersion by remember { mutableStateOf<Pair<SetlistEntry, List<com.augusto.cifras.domain.model.SongSummary>>?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var dating by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var showingQr by remember { mutableStateOf(false) }
    if (showingQr) SetlistQrDialog(setlistId, state.name, onDismiss = { showingQr = false })
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val narrow = isNarrow()
    LaunchedEffect(state.notFound) { if (state.notFound) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
                actions = {
                    IconButton(onClick = { picking = true }) { Icon(Icons.Filled.Add, contentDescription = "Adicionar músicas") }
                    val hasItems = state.entries.any { !it.isSeparator }
                    val share = { scope.launch { shareSetlist(context, container.backupRepository, setlistId, state.name) }; Unit }
                    if (!narrow) {
                        IconButton(onClick = share, enabled = hasItems) { Icon(Icons.Filled.Share, contentDescription = "Compartilhar repertório") }
                        IconButton(onClick = { exporting = true }, enabled = hasItems) { Icon(Icons.Filled.PictureAsPdf, contentDescription = "Exportar PDF") }
                    }
                    Box {
                        IconButton(onClick = { moreMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções") }
                        DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                            if (narrow) {
                                DropdownMenuItem(
                                    text = { Text("Compartilhar") },
                                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                    enabled = hasItems,
                                    onClick = { moreMenu = false; share() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Exportar PDF") },
                                    leadingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                                    enabled = hasItems,
                                    onClick = { moreMenu = false; exporting = true },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Passar por QR code") },
                                leadingIcon = { Icon(Icons.Filled.QrCode, contentDescription = null) },
                                enabled = hasItems,
                                onClick = { moreMenu = false; showingQr = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Renomear") },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = { moreMenu = false; renaming = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Excluir repertório") },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                                onClick = { moreMenu = false; deleting = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (state.isLoading) {
                CircularProgressIndicator(Modifier.padding(32.dp))
                return@Box
            }
            Column(Modifier.widthIn(max = 900.dp).fillMaxWidth()) {
                SetlistOverview(state, onPlay = if (isPresenter()) ({ state.entries.firstOrNull { !it.isSeparator }?.let { onPlay(it, 0) } }) else null, onDate = { dating = true }, rehearsals = rehearsals, onRehearsal = { editingRehearsal = it }, onNewRehearsal = {
                    editingRehearsal = com.augusto.cifras.data.entity.RehearsalEntity(
                        java.util.UUID.randomUUID().toString(),
                        // Sugere a véspera da tocada, ou hoje.
                        state.eventDate?.let { maxOf(it - 1, todayEpochDay()) } ?: todayEpochDay(),
                        setlistId = setlistId,
                    )
                })
                if (state.entries.isEmpty()) {
                    Text(
                        "Este repertório está vazio. Toque em \"Adicionar música\" para escolher cifras e partituras da biblioteca.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                val listState = rememberLazyListState()
                // Já começa com os itens: vazia no primeiro quadro, a lista perderia a rolagem ao voltar de uma música.
                val reorder = remember(listState, viewModel) { ReorderState(listState, viewModel::move).apply { sync(state.entries) } }
                LaunchedEffect(state.entries) { reorder.sync(state.entries) }
                val density = LocalDensity.current
                LaunchedEffect(reorder.dragging) {
                    with(density) { reorder.autoScroll(edgePx = 24.dp.toPx(), stepPx = 8.dp.toPx()) }
                }
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(reorder.order, key = { _, e -> e.entryId }) { index, entry ->
                        val isDragging = reorder.dragging == entry.entryId
                        val itemModifier = if (isDragging) {
                            Modifier.zIndex(1f).graphicsLayer { translationY = reorder.offsetOf(entry.entryId) }
                        } else Modifier.animateItem()
                        val handle: @Composable () -> Unit = {
                            DragHandle(
                                entry.entryId,
                                reorder,
                                onUp = if (index > 0) ({ viewModel.move(index, index - 1) }) else null,
                                onDown = if (index < reorder.order.lastIndex) ({ viewModel.move(index, index + 1) }) else null,
                            )
                        }
                        if (entry.isSeparator) {
                            SeparatorRow(
                                entry = entry,
                                onEdit = { editingSeparator = entry },
                                onRemove = { viewModel.remove(entry) },
                                handle = handle,
                                modifier = itemModifier,
                            )
                            return@itemsIndexed
                        }
                        // Número e posição ao tocar contam só músicas e partituras.
                        val playIndex = reorder.order.take(index).count { !it.isSeparator }
                        var menu by remember { mutableStateOf(false) }
                        val versions = entry.songId?.let { id ->
                            val root = state.library.firstOrNull { it.id == id }?.versionRoot
                            state.library.filter { root != null && it.versionRoot == root }
                        }.orEmpty()
                        val shownKey = entry.playedKey
                        val change = reorder.order.take(index).lastOrNull { !it.isSeparator }?.let(entry::changeFrom)
                        Surface(
                            onClick = { onPlay(entry, playIndex) },
                            shape = CardShape,
                            color = if (isDragging) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = if (isDragging) 8.dp else 0.dp,
                            modifier = itemModifier.fillMaxWidth(),
                        ) {
                        Row(
                            Modifier.padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${playIndex + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(if (narrow) 24.dp else 36.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = if (narrow) 2 else 1, overflow = TextOverflow.Ellipsis)
                                val version = state.library.firstOrNull { it.id == entry.songId }
                                    ?.takeIf { versions.size > 1 }
                                    ?.let { it.versionName ?: if (it.versionGroup == null) "Original" else "Versão" }
                                val sub = listOfNotNull(
                                    "Partitura".takeIf { entry.isScore },
                                    entry.artist.takeIf { it.isNotBlank() },
                                    version?.let { "versão: $it" },
                                    "tom só deste repertório".takeIf { shownKey != null && entry.transposeSteps != null },
                                    entry.playCapo?.takeIf { it > 0 }?.let { "capo ${it}ª" },
                                ).joinToString(" · ")
                                if (sub.isNotEmpty()) {
                                    Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                change?.let {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Muda da anterior:", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp))
                                    }
                                }
                                entry.note?.let { note ->
                                    Text(
                                        note,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (entry.isScore) KeyBadge("PDF", Modifier.padding(horizontal = 8.dp), muted = true)
                            else shownKey?.let { KeyBadge(it, Modifier.padding(horizontal = 8.dp)) }
                            handle()
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções do item") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(if (entry.note == null) "Escrever nota" else "Editar nota") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.StickyNote2, contentDescription = null) },
                                        onClick = { menu = false; editingNote = entry },
                                    )
                                    if (versions.size > 1) DropdownMenuItem(
                                        text = { Text("Trocar a versão") },
                                        leadingIcon = { Icon(Icons.Filled.Layers, contentDescription = null) },
                                        onClick = { menu = false; choosingVersion = entry to versions },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Separador antes deste") },
                                        leadingIcon = { Icon(Icons.Filled.HorizontalRule, contentDescription = null) },
                                        onClick = { menu = false; newSeparatorAt = index },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Tirar do repertório") },
                                        leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                                        onClick = { menu = false; viewModel.remove(entry) },
                                    )
                                }
                            }
                        }
                        }
                    }
                    item(key = "adicionar") {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = { picking = true }, shape = CardShape, modifier = Modifier.weight(1f).height(56.dp)) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Text("Adicionar música", modifier = Modifier.padding(start = 6.dp))
                            }
                            OutlinedButton(onClick = { newSeparatorAt = -1 }, shape = CardShape, modifier = Modifier.weight(1f).height(56.dp)) {
                                Icon(Icons.Filled.HorizontalRule, contentDescription = null)
                                Text("Separador", modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    editingSeparator?.let { entry ->
        SeparatorDialog(
            initialLabel = entry.separator.orEmpty(),
            initialColor = entry.color,
            onDismiss = { editingSeparator = null },
            onSave = { label, color -> viewModel.editSeparator(entry, label, color); editingSeparator = null },
        )
    }
    newSeparatorAt?.let { at ->
        SeparatorDialog(
            initialLabel = "",
            initialColor = null,
            onDismiss = { newSeparatorAt = null },
            onSave = { label, color ->
                viewModel.addSeparator(label, color, at.takeIf { it >= 0 })
                newSeparatorAt = null
            },
        )
    }
    editingNote?.let { entry ->
        com.augusto.cifras.presentation.viewer.EntryNoteDialog(
            current = entry.note,
            onSave = { viewModel.setNote(entry, it); editingNote = null },
            onDismiss = { editingNote = null },
        )
    }
    choosingVersion?.let { (entry, versions) ->
        AlertDialog(
            onDismissRequest = { choosingVersion = null },
            title = { Text("Versão neste repertório") },
            text = {
                Column {
                    versions.sortedBy { if (it.versionGroup == null) 0 else 1 }.forEach { v ->
                        TextButton(onClick = { viewModel.setVersion(entry, v.id); choosingVersion = null }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                (v.versionName ?: if (v.versionGroup == null) "Original" else "Versão") +
                                    (v.originalKey?.let { " · Tom $it" } ?: ""),
                                fontWeight = if (v.id == entry.songId) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingVersion = null }) { Text("Fechar") } },
        )
    }
    if (exporting) {
        ExportDialog(
            title = state.name,
            onDismiss = { exporting = false },
            build = { mode -> viewModel.exportJob(mode) },
        )
    }

    editingRehearsal?.let { r ->
        com.augusto.cifras.presentation.calendar.RehearsalDialog(
            initial = r,
            isNew = rehearsals.none { it.id == r.id },
            setlists = emptyList(),
            fixedSetlist = true,
            onDismiss = { editingRehearsal = null },
            onSave = { e -> rehearsalScope.launch { container.rehearsals.upsert(e) }; editingRehearsal = null },
            onDelete = { rehearsalScope.launch { container.deletions.deleteRehearsal(r.id) }; editingRehearsal = null },
        )
    }

    if (dating) {
        EventDateDialog(
            initial = state.eventDate,
            onDismiss = { dating = false },
            onPick = { day -> viewModel.setEventDate(day); dating = false },
        )
    }

    if (picking) {
        SongPickerDialog(
            library = state.library,
            scores = state.scores,
            already = remember(state.entries) { state.entries.mapNotNullTo(HashSet()) { it.songId ?: it.scoreId } },
            onDismiss = { picking = false },
            onConfirm = { songIds, scoreIds ->
                viewModel.add(songIds, scoreIds)
                picking = false
            },
        )
    }
    if (renaming) {
        SetlistNameDialog(
            title = "Renomear repertório",
            initial = state.name,
            onDismiss = { renaming = false },
            onConfirm = { viewModel.rename(it); renaming = false },
        )
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Excluir repertório?") },
            text = { Text("\"${state.name}\" será excluído e fica 30 dias na lixeira, nas Configurações. As músicas continuam na biblioteca.") },
            confirmButton = { TextButton(onClick = { deleting = false; viewModel.delete() }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancelar") } },
        )
    }
}

/**
 * Alça de arrastar um item do repertório. Para leitores de tela, que não arrastam, ela oferece as
 * ações de subir e descer.
 */
@Composable
private fun DragHandle(id: Long, reorder: ReorderState, onUp: (() -> Unit)?, onDown: (() -> Unit)?) {
    Box(
        Modifier
            .size(48.dp)
            .semantics {
                contentDescription = "Arrastar para mudar a ordem"
                customActions = listOfNotNull(
                    onUp?.let { CustomAccessibilityAction("Subir") { it(); true } },
                    onDown?.let { CustomAccessibilityAction("Descer") { it(); true } },
                )
            }
            .pointerInput(id, reorder) {
                detectDragGestures(
                    onDragStart = { reorder.start(id) },
                    onDragEnd = { reorder.end() },
                    onDragCancel = { reorder.cancel() },
                    onDrag = { change, amount -> change.consume(); reorder.dragBy(amount.y) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.DragHandle, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
    }
}

/** Separador do repertório: uma faixa colorida com o título ("Louvor", "Intervalo"). */
@Composable
private fun SeparatorRow(
    entry: SetlistEntry,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    handle: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = entry.color?.let { androidx.compose.ui.graphics.Color(it) } ?: MaterialTheme.colorScheme.secondary
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(start = 8.dp, end = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(6.dp)
                .height(28.dp)
                .background(color, MaterialTheme.shapes.small)
        )
        Text(
            entry.separator.orEmpty().uppercase(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp).weight(1f),
        )
        handle()
        IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = "Tirar o separador") }
    }
}

private val SEPARATOR_SUGGESTIONS = listOf("Abertura", "Louvor", "Adoração", "Ofertório", "Comunhão", "Intervalo", "Bis", "Encerramento")

/** Criar ou editar um separador: título (com sugestões) e cor. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SeparatorDialog(
    initialLabel: String,
    initialColor: Long?,
    onDismiss: () -> Unit,
    onSave: (String, Long?) -> Unit,
) {
    var label by remember { mutableStateOf(initialLabel) }
    var color by remember { mutableStateOf(initialColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialLabel.isEmpty()) "Novo separador" else "Separador") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(40) },
                    singleLine = true,
                    label = { Text("Título") },
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SEPARATOR_SUGGESTIONS.forEach { s ->
                        AssistChip(onClick = { label = s }, label = { Text(s) })
                    }
                }
                ColorChooser(
                    selected = color,
                    presets = com.augusto.cifras.presentation.library.FOLDER_COLORS.map { ColorOption(it) },
                    onSelect = { color = it },
                    swatchSize = 32,
                )
            }
        },
        confirmButton = { Button(enabled = label.isNotBlank(), onClick = { onSave(label.trim(), color) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/**
 * Topo do repertório num bloco só: data do evento, quanto falta, número de músicas, ensaios e o
 * botão de tocar em sequência.
 */
@Composable
private fun SetlistOverview(
    state: SetlistDetailUiState,
    /** Nulo no modo editor. */
    onPlay: (() -> Unit)?,
    onDate: () -> Unit,
    rehearsals: List<com.augusto.cifras.data.entity.RehearsalEntity>,
    onRehearsal: (com.augusto.cifras.data.entity.RehearsalEntity) -> Unit,
    onNewRehearsal: () -> Unit,
) {
    val count = state.entries.count { !it.isSeparator }
    val today = todayEpochDay()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .background(highlightBrush(), RoundedCornerShape(24.dp))
            .padding(start = 12.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val onCard = MaterialTheme.colorScheme.onPrimaryContainer
        Column(Modifier.weight(1f)) {
            TextButton(onClick = onDate, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Filled.Event, contentDescription = null, tint = onCard, modifier = Modifier.size(22.dp))
                Text(
                    state.eventDate?.let { eventDateText(it, today) } ?: "Definir data",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = onCard,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            val details = listOfNotNull(
                state.eventDate?.let { SetlistGroups.countdown(it, today) },
                when (count) { 0 -> null; 1 -> "1 música"; else -> "$count músicas" },
            ).joinToString(" · ")
            if (details.isNotEmpty()) {
                Text(details, style = MaterialTheme.typography.bodyLarge, color = onCard, modifier = Modifier.padding(horizontal = 8.dp))
            }
            // Ensaios deste repertório (os já passados somem daqui, mas ficam no calendário).
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                rehearsals.filter { it.day >= today }.forEach { r ->
                    AssistChip(
                        onClick = { onRehearsal(r) },
                        label = { Text("Ensaio · " + eventDateText(r.day, today) + (r.title.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), color = onCard) },
                        leadingIcon = { Icon(Icons.Filled.Groups, contentDescription = null, tint = onCard, modifier = Modifier.size(18.dp)) },
                    )
                }
                AssistChip(
                    onClick = onNewRehearsal,
                    label = { Text("Marcar ensaio", color = onCard) },
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, tint = onCard, modifier = Modifier.size(18.dp)) },
                )
            }
        }
        if (onPlay != null && isNarrow()) FilledIconButton(onClick = onPlay, enabled = count > 0, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Tocar")
        } else if (onPlay != null) Button(onClick = onPlay, enabled = count > 0, contentPadding = PaddingValues(horizontal = 24.dp), modifier = Modifier.height(60.dp)) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(28.dp))
            Text("Tocar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
        }
    }
}
