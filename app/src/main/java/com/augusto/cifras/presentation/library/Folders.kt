package com.augusto.cifras.presentation.library

import androidx.compose.material3.Button
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.augusto.cifras.presentation.components.ColorOption
import com.augusto.cifras.presentation.components.ColorChooser
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.FloatingActionButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.augusto.cifras.domain.model.Folder
import com.augusto.cifras.domain.model.FolderTree

/** Pasta com o número de itens que estão direto nela (cifras, partituras e subpastas). */
data class FolderItem(val folder: Folder, val count: Int)

/** Ações sobre uma pasta, abertas pelo menu dela. */
class FolderActions(
    val open: (String) -> Unit,
    val rename: (Folder) -> Unit,
    val move: (Folder) -> Unit,
    val delete: (Folder) -> Unit,
    /** Abre a tela de mudar a ordem das pastas deste nível. */
    val arrange: () -> Unit = {},
)

/** Quantas pastas cabem lado a lado, no mínimo. */
private const val VISIBLE_FOLDERS = 5

/**
 * Linha de pastas no topo da biblioteca, como no Drive: uma fileira só, com pelo menos cinco
 * pastas do mesmo tamanho à vista. Se houver mais, a fileira rola para o lado e o botão
 * "Ver mais", no fim da linha, mostra todas.
 */
@Composable
fun FolderRow(
    folders: List<FolderItem>,
    actions: FolderActions,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (folders.isEmpty()) return
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        val gap = 8.dp
        val showMore = folders.size > VISIBLE_FOLDERS
        val moreWidth = if (showMore) 104.dp else 0.dp
        val rowWidth = maxWidth - moreWidth - (if (showMore) gap else 0.dp)
        val cardWidth = ((rowWidth - gap * (VISIBLE_FOLDERS - 1)) / VISIBLE_FOLDERS).coerceAtLeast(132.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            LazyRow(
                modifier = Modifier.width(rowWidth),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                items(folders, key = { it.folder.id }) { item ->
                    FolderCard(item, actions, Modifier.width(cardWidth))
                }
            }
            if (showMore) {
                TextButton(
                    onClick = onSeeAll,
                    modifier = Modifier.padding(start = gap).width(moreWidth),
                ) { Text("Ver mais", maxLines = 1) }
            }
        }
    }
}

/**
 * Pastas numa fileira que rola para o lado, acima da lista. As bordas esmaecem quando há mais
 * pastas para aquele lado, deixando um pedaço da próxima à vista.
 */
@Composable
fun ScrollingFolderRow(
    folders: List<FolderItem>,
    actions: FolderActions,
    modifier: Modifier = Modifier,
    /** Falso durante a seleção de itens: as pastas ficam no lugar, mas não abrem. */
    enabled: Boolean = true,
) {
    if (folders.isEmpty()) return
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val fade = 40.dp
    LazyRow(
        state = list,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val edge = fade.toPx() / size.width
                val left = if (list.canScrollBackward) 0f else 1f
                val right = if (list.canScrollForward) 0f else 1f
                drawRect(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = left),
                        edge to Color.Black,
                        1f - edge to Color.Black,
                        1f to Color.Black.copy(alpha = right),
                    ),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
            },
    ) {
        items(folders, key = { it.folder.id }) { item ->
            FolderCard(item, actions, Modifier.widthIn(min = 120.dp, max = 200.dp), highlighted = true, enabled = enabled)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderCard(item: FolderItem, actions: FolderActions, modifier: Modifier = Modifier, highlighted: Boolean = false, enabled: Boolean = true) {
    var menu by remember { mutableStateOf(false) }
    // Pílula de uma linha: ícone, nome e o número de itens.
    Surface(
        shape = CircleShape,
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(if (highlighted) 48.dp else 40.dp),
    ) {
        Row(
            Modifier
                .combinedClickable(enabled = enabled, onClick = { actions.open(item.folder.id) }, onLongClick = { menu = true })
                .padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Folder, contentDescription = null, tint = folderTint(item.folder), modifier = Modifier.size(20.dp))
            Text(
                item.folder.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            Text(
                item.count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = if (item.count == 1) "1 item" else "${item.count} itens" },
            )
            Box {
                IconButton(onClick = { menu = true }, enabled = enabled, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Opções da pasta", modifier = Modifier.size(18.dp))
                }
                FolderMenu(menu, { menu = false }, item.folder, actions)
            }
        }
    }
}

@Composable
private fun FolderMenu(expanded: Boolean, onDismiss: () -> Unit, folder: Folder, actions: FolderActions) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Renomear") }, onClick = { onDismiss(); actions.rename(folder) })
        DropdownMenuItem(text = { Text("Mover para…") }, onClick = { onDismiss(); actions.move(folder) })
        DropdownMenuItem(text = { Text("Mudar a ordem das pastas") }, onClick = { onDismiss(); actions.arrange() })
        DropdownMenuItem(text = { Text("Excluir pasta") }, onClick = { onDismiss(); actions.delete(folder) })
    }
}

/** Caminho da pasta aberta: Início › Pasta › Subpasta. Cada parte leva até ela. */
@Composable
fun FolderBreadcrumb(path: List<Folder>, onOpen: (String?) -> Unit, trailing: @Composable () -> Unit = {}) {
    if (path.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Row(
        Modifier
            .weight(1f)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onOpen(path.getOrNull(path.size - 2)?.id) }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar para a pasta de cima")
        }
        TextButton(onClick = { onOpen(null) }) {
            Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Início", modifier = Modifier.padding(start = 4.dp))
        }
        path.forEachIndexed { i, folder ->
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
            val last = i == path.lastIndex
            TextButton(onClick = { onOpen(folder.id) }, enabled = !last) {
                Text(
                    folder.name,
                    fontWeight = if (last) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (last) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
    }
    trailing()
    }
}

/** Todas as subpastas da pasta aberta, em grade ("Ver mais"). */
@Composable
fun AllFoldersDialog(folders: List<FolderItem>, actions: FolderActions, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pastas (${folders.size})") },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 180.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 520.dp),
            ) {
                items(folders, key = { it.folder.id }) { item ->
                    FolderCard(
                        item,
                        FolderActions(
                            open = { onDismiss(); actions.open(it) },
                            rename = actions.rename,
                            move = actions.move,
                            delete = actions.delete,
                            arrange = { onDismiss(); actions.arrange() },
                        ),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        dismissButton = { TextButton(onClick = { onDismiss(); actions.arrange() }) { Text("Mudar a ordem") } },
    )
}

/**
 * Ordem das pastas: segure e arraste uma pasta para cima ou para baixo (ou use as setas).
 * A ordem vale para a linha de pastas da biblioteca.
 */
@Composable
fun ReorderFoldersDialog(folders: List<Folder>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    val order = remember(folders) { mutableStateListOf(*folders.toTypedArray()) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val rowHeight = 56.dp
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    fun move(from: Int, to: Int) {
        if (from == to || from !in order.indices || to !in order.indices) return
        order.add(to, order.removeAt(from))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ordem das pastas") },
        text = {
            Column {
                Text(
                    "Segure uma pasta e arraste para mudar o lugar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    order.forEachIndexed { index, folder ->
                        key(folder.id) {
                            val isDragging = dragging == folder.id
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (isDragging) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shadowElevation = if (isDragging) 6.dp else 0.dp,
                                modifier = Modifier
                                    .padding(vertical = 3.dp)
                                    .fillMaxWidth()
                                    .height(rowHeight - 6.dp)
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .graphicsLayer { translationY = if (isDragging) dragOffset else 0f }
                                    .pointerInput(folder.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { dragging = folder.id; dragOffset = 0f },
                                            onDragEnd = { dragging = null; dragOffset = 0f },
                                            onDragCancel = { dragging = null; dragOffset = 0f },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dragOffset += amount.y
                                                val i = order.indexOfFirst { it.id == folder.id }
                                                if (dragOffset > rowPx / 2 && i < order.lastIndex) {
                                                    move(i, i + 1); dragOffset -= rowPx
                                                } else if (dragOffset < -rowPx / 2 && i > 0) {
                                                    move(i, i - 1); dragOffset += rowPx
                                                }
                                            },
                                        )
                                    },
                            ) {
                                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.DragHandle, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                                    Icon(Icons.Filled.Folder, contentDescription = null, tint = folderTint(folder), modifier = Modifier.padding(start = 8.dp))
                                    Text(
                                        folder.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(start = 10.dp),
                                    )
                                    IconButton(onClick = { move(index, index - 1) }, enabled = index > 0) {
                                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Subir")
                                    }
                                    IconButton(onClick = { move(index, index + 1) }, enabled = index < order.lastIndex) {
                                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Descer")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(order.map { it.id }) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Nome de uma pasta nova ou renomeada. */
@Composable
fun FolderNameDialog(title: String, initial: String, confirmLabel: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome da pasta") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { Button(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/**
 * Escolha da pasta de destino, navegando pela árvore. [blocked] são pastas onde não se pode
 * entrar (ao mover uma pasta: ela mesma e as subpastas dela).
 */
@Composable
fun FolderPickerDialog(
    tree: FolderTree,
    title: String,
    startFolderId: String?,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit,
    blocked: Set<String> = emptySet(),
    onCreateFolder: ((name: String, parentId: String?) -> Unit)? = null,
    confirmLabel: String = "Mover para cá",
    /** Se dá para escolher o início (fora de qualquer pasta). */
    allowRoot: Boolean = true,
    /** Pastas onde o item já está, marcadas na lista. */
    marked: Set<String> = emptySet(),
) {
    var current by remember { mutableStateOf(tree.existing(startFolderId)?.takeIf { it !in blocked }) }
    var creating by remember { mutableStateOf(false) }
    val path = tree.path(current)
    val children = tree.children(current).filter { it.id !in blocked }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (current != null) {
                        IconButton(onClick = { current = path.getOrNull(path.size - 2)?.id }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Pasta de cima")
                        }
                    }
                    Text(
                        (listOf("Início") + path.map { it.name }).joinToString(" › "),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                    )
                    if (onCreateFolder != null) {
                        IconButton(onClick = { creating = true }) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = "Nova pasta aqui")
                        }
                    }
                }
                HorizontalDivider()
                if (children.isEmpty()) {
                    Text(
                        "Nenhuma subpasta aqui.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(children, key = { it.id }) { folder ->
                        Surface(onClick = { current = folder.id }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Folder, contentDescription = null, tint = folderTint(folder))
                                Text(folder.name, modifier = Modifier.weight(1f).padding(start = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (folder.id in marked) {
                                    Text(
                                        "já está aqui",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = 4.dp),
                                    )
                                }
                                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onPick(current) }, enabled = allowRoot || current != null) {
                Text(if (!allowRoot && current == null) "Escolha uma pasta" else confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
    if (creating && onCreateFolder != null) {
        FolderNameDialog("Nova pasta", "", "Criar", onDismiss = { creating = false }) { name ->
            onCreateFolder(name, current)
            creating = false
        }
    }
}

/** Confirmação para excluir uma pasta; o conteúdo dela não é apagado. */
@Composable
fun DeleteFolderDialog(folder: Folder, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Excluir a pasta?") },
        text = {
            Text(
                "A pasta \"${folder.name}\" será excluída. As cifras e partituras dela continuam na " +
                    "biblioteca, e as subpastas passam para a pasta de cima."
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Excluir pasta") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Cores para as pastas. */
val FOLDER_COLORS: List<Long> = listOf(
    0xFF1E6FD9, 0xFF2E8B57, 0xFFD32F2F, 0xFFF57C00, 0xFFF9A825,
    0xFF8E24AA, 0xFFD81B60, 0xFF00897B, 0xFF6D4C41, 0xFF546E7A,
)

@Composable
fun folderTint(folder: Folder): Color = folder.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primary

/** Escolha da cor da pasta. */
@Composable
fun FolderColorDialog(folder: Folder, onDismiss: () -> Unit, onPick: (Long?) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cor da pasta") },
        text = {
            ColorChooser(
                selected = folder.color,
                presets = FOLDER_COLORS.map { ColorOption(it) },
                onSelect = { onPick(it) },
                swatchSize = 44,
            )
        },
        confirmButton = { TextButton(onClick = { onPick(null) }) { Text("Cor padrão") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/**
 * Botões redondos dentro de uma pasta, como os da tela inicial: em cima, virar repertório; no
 * meio, editar a pasta; embaixo, adicionar itens a ela.
 */
@Composable
fun FolderFabs(
    folder: Folder,
    onToSetlist: () -> Unit,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onColor: () -> Unit,
    onNewSubfolder: () -> Unit,
    onMoveFolder: () -> Unit,
    onDeleteFolder: () -> Unit,
    onAddExisting: () -> Unit,
    onNewSong: () -> Unit,
    onImportSong: () -> Unit,
    onImportPdf: () -> Unit,
) {
    var editMenu by remember { mutableStateOf(false) }
    var addMenu by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FloatingActionButton(
            onClick = onPlay,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
        ) { Icon(Icons.Filled.PlayArrow, contentDescription = "Tocar a pasta em sequência") }
        FloatingActionButton(
            onClick = onToSetlist,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
        ) { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Virar repertório") }
        Box {
            FloatingActionButton(
                onClick = { editMenu = true },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = folderTint(folder),
            ) { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Editar pasta") }
            DropdownMenu(expanded = editMenu, onDismissRequest = { editMenu = false }) {
                DropdownMenuItem(
                    text = { Text("Renomear pasta") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = { editMenu = false; onRename() },
                )
                DropdownMenuItem(
                    text = { Text("Mudar a cor") },
                    leadingIcon = { Icon(Icons.Filled.Palette, contentDescription = null) },
                    onClick = { editMenu = false; onColor() },
                )
                DropdownMenuItem(
                    text = { Text("Nova subpasta") },
                    leadingIcon = { Icon(Icons.Filled.CreateNewFolder, contentDescription = null) },
                    onClick = { editMenu = false; onNewSubfolder() },
                )
                DropdownMenuItem(
                    text = { Text("Mover pasta") },
                    leadingIcon = { Icon(Icons.Filled.DriveFileMove, contentDescription = null) },
                    onClick = { editMenu = false; onMoveFolder() },
                )
                DropdownMenuItem(
                    text = { Text("Excluir pasta") },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                    onClick = { editMenu = false; onDeleteFolder() },
                )
            }
        }
        Box {
            FloatingActionButton(
                onClick = { addMenu = true },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Icon(Icons.Filled.Add, contentDescription = "Adicionar à pasta") }
            DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                DropdownMenuItem(
                    text = { Text("Adicionar da biblioteca") },
                    leadingIcon = { Icon(Icons.Filled.LibraryAdd, contentDescription = null) },
                    onClick = { addMenu = false; onAddExisting() },
                )
                DropdownMenuItem(
                    text = { Text("Nova música aqui") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = { addMenu = false; onNewSong() },
                )
                DropdownMenuItem(
                    text = { Text("Importar música aqui") },
                    leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                    onClick = { addMenu = false; onImportSong() },
                )
                DropdownMenuItem(
                    text = { Text("Importar partitura (PDF) aqui") },
                    leadingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                    onClick = { addMenu = false; onImportPdf() },
                )
            }
        }
    }
}
