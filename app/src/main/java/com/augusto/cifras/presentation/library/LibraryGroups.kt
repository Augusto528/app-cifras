package com.augusto.cifras.presentation.library

import androidx.compose.material3.Button
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.augusto.cifras.domain.model.LibraryGroup

/** Escolha do separador da tela inicial (ao importar): nenhum, um existente ou um novo. */
@Composable
fun GroupPicker(
    groups: List<LibraryGroup>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onCreate: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    val name = groups.firstOrNull { it.id == selected }?.name
    Box {
        FilterChip(
            selected = name != null,
            onClick = { menu = true },
            label = { Text(name?.let { "Separador: $it" } ?: "Separador na tela inicial: nenhum") },
            leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
        )
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Nenhum") }, onClick = { onSelect(null); menu = false })
            groups.forEach { g ->
                DropdownMenuItem(
                    text = { Text(g.name) },
                    leadingIcon = if (g.id == selected) ({ Icon(Icons.Filled.Check, contentDescription = null) }) else null,
                    onClick = { onSelect(g.id); menu = false },
                )
            }
            DropdownMenuItem(
                text = { Text("Novo separador…") },
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                onClick = { menu = false; creating = true },
            )
        }
    }
    if (creating) {
        GroupNameDialog("Novo separador", "", onDismiss = { creating = false }) { onCreate(it); creating = false }
    }
}

/** Título de um separador na tela inicial. Tocar recolhe ou mostra as músicas dele. */
@Composable
fun GroupHeader(group: LibraryGroup, count: Int, collapsed: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClickLabel = if (collapsed) "Mostrar" else "Recolher", onClick = onToggle)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.rotate(if (collapsed) -90f else 0f),
            )
            Text(
                group.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp).weight(1f, fill = false),
            )
            Text(
                "  $count",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider()
    }
}

/** Tela dos separadores (aberta pelo botão +): criar, renomear, mudar a ordem e excluir. */
@Composable
fun ManageGroupsDialog(
    groups: List<LibraryGroup>,
    onCreate: (String) -> Unit,
    onRename: (LibraryGroup) -> Unit,
    onMove: (LibraryGroup, Int) -> Unit,
    onDelete: (LibraryGroup) -> Unit,
    onDismiss: () -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Separadores") },
        text = {
            if (groups.isEmpty()) {
                Text(
                    "Separadores dividem a tela inicial em blocos com nome, que abrem e fecham. Crie um e depois " +
                        "escolha o separador de cada música no menu dela, ao selecionar várias ou ao importar.",
                )
            } else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(groups, key = { it.id }) { g ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            g.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                        IconButton(onClick = { onMove(g, -1) }, enabled = g != groups.first()) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Subir ${g.name}")
                        }
                        IconButton(onClick = { onMove(g, 1) }, enabled = g != groups.last()) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Descer ${g.name}")
                        }
                        IconButton(onClick = { onRename(g) }) { Icon(Icons.Filled.Edit, contentDescription = "Renomear ${g.name}") }
                        IconButton(onClick = { onDelete(g) }) { Icon(Icons.Filled.Delete, contentDescription = "Excluir ${g.name}") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { creating = true }) { Text("Novo separador") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
    if (creating) {
        GroupNameDialog("Novo separador", "", onDismiss = { creating = false }) { onCreate(it); creating = false }
    }
}

/** Pôr uma ou várias cifras num separador (ou tirar de todos). */
@Composable
fun MoveToGroupDialog(
    groups: List<LibraryGroup>,
    current: String?,
    count: Int,
    onPick: (String?) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (count == 1) "Separador da música" else "Separador de $count músicas") },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                item {
                    GroupRow("Nenhum (fica no fim, sem separador)", current == null && count == 1) { onPick(null) }
                }
                items(groups, key = { it.id }) { g -> GroupRow(g.name, g.id == current && count == 1) { onPick(g.id) } }
            }
        },
        confirmButton = { TextButton(onClick = { creating = true }) { Text("Novo separador") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
    if (creating) {
        GroupNameDialog("Novo separador", "", onDismiss = { creating = false }) { onCreate(it); creating = false }
    }
}

@Composable
private fun GroupRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            if (selected) Icons.Filled.Check else Icons.Filled.Bookmark,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
fun GroupNameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(40) },
                singleLine = true,
                placeholder = { Text("Ex.: Louvor, Natal, Ensaio") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { Button(onClick = { onSave(text.trim()) }, enabled = text.isNotBlank()) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Traço curto que separa o último separador das músicas sem separador, no fim da lista. */
@Composable
fun UngroupedDivider() {
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(width = 96.dp, height = 3.dp)
                .background(MaterialTheme.colorScheme.outlineVariant, androidx.compose.foundation.shape.CircleShape)
        )
    }
}
