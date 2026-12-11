package com.augusto.cifras.presentation.library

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
        val gap = 10.dp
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderCard(item: FolderItem, actions: FolderActions, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.heightIn(min = 56.dp),
    ) {
        Row(
            Modifier
                .combinedClickable(onClick = { actions.open(item.folder.id) }, onLongClick = { menu = true })
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Folder, contentDescription = null, tint = folderTint(item.folder))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    item.folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (item.count == 1) "1 item" else "${item.count} itens",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Opções da pasta", modifier = Modifier.size(20.dp))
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
                        ),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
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
        confirmButton = { TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text(confirmLabel) } },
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
            TextButton(onClick = { onPick(current) }, enabled = allowRoot || current != null) {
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FOLDER_COLORS.chunked(5).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { c ->
                            val selected = folder.color == c
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(c))
                                    .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    .clickable { onPick(c) }
                            ) {
                                if (selected) Icon(Icons.Filled.Check, contentDescription = "Cor atual", tint = Color.White, modifier = Modifier.align(Alignment.Center))
                            }
                        }
                    }
                }
            }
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
