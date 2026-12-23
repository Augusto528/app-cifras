package com.augusto.cifras.presentation.library

import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.Button
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.augusto.cifras.domain.model.LibraryGroup

/** Escolha da categoria (ao importar): nenhuma, uma existente ou uma nova. */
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
            label = { Text(name?.let { "Categoria: $it" } ?: "Categoria: nenhuma") },
            leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
        )
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Nenhuma") }, onClick = { onSelect(null); menu = false })
            groups.forEach { g ->
                DropdownMenuItem(
                    text = { Text(g.name) },
                    leadingIcon = if (g.id == selected) ({ Icon(Icons.Filled.Check, contentDescription = null) }) else null,
                    onClick = { onSelect(g.id); menu = false },
                )
            }
            DropdownMenuItem(
                text = { Text("Nova categoria…") },
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                onClick = { menu = false; creating = true },
            )
        }
    }
    if (creating) {
        GroupNameDialog("Nova categoria", "", onDismiss = { creating = false }) { onCreate(it); creating = false }
    }
}

/**
 * Abas de categoria em cima da lista: Todas, cada categoria e "Sem categoria", com quantos itens
 * há em cada uma. O lápis no fim abre a tela de editar as categorias.
 */
@Composable
fun <T> GroupTabs(
    items: List<T>,
    groups: List<LibraryGroup>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onManage: () -> Unit,
    groupOf: (T) -> String?,
) {
    val sections = LibrarySearch.grouped(items, groups, groupOf)
    if (sections.none { it.first != null }) return
    val tabs = listOf(Triple<String?, String, Int>(null, "Todas", items.size)) +
        sections.map { (g, list) -> Triple(g?.id ?: NO_GROUP, g?.name ?: "Sem categoria", list.size) }
    // Uma categoria que ficou sem itens volta para "Todas", como a lista.
    val current = selected.takeIf { id -> tabs.any { it.first == id } }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(tabs, key = { it.first ?: "todas" }) { (id, name, count) ->
            val on = id == current
            FilterChip(
                selected = on,
                onClick = { onSelect(id) },
                shape = CircleShape,
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary,
                ),
                label = {
                    Text(
                        name,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                },
                trailingIcon = { Text(count.toString(), style = MaterialTheme.typography.labelMedium) },
            )
        }
        item(key = "editar") {
            IconButton(onClick = onManage) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "Editar categorias",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** Tela das categorias (aberta pelo botão +): criar, renomear, mudar a ordem e excluir. */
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
        title = { Text("Categorias") },
        text = {
            if (groups.isEmpty()) {
                Text(
                    "As categorias viram abas em cima da lista de cifras e de partituras. Crie uma e depois " +
                        "escolha a categoria de cada música no menu dela, ao selecionar várias ou ao importar.",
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
        confirmButton = { TextButton(onClick = { creating = true }) { Text("Nova categoria") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
    if (creating) {
        GroupNameDialog("Nova categoria", "", onDismiss = { creating = false }) { onCreate(it); creating = false }
    }
}

/** Pôr uma ou várias cifras numa categoria (ou tirar de todas). */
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
        title = { Text(if (count == 1) "Categoria da música" else "Categoria de $count músicas") },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                item {
                    GroupRow("Sem categoria", current == null && count == 1) { onPick(null) }
                }
                items(groups, key = { it.id }) { g -> GroupRow(g.name, g.id == current && count == 1) { onPick(g.id) } }
            }
        },
        confirmButton = { TextButton(onClick = { creating = true }) { Text("Nova categoria") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
    if (creating) {
        GroupNameDialog("Nova categoria", "", onDismiss = { creating = false }) { onCreate(it); creating = false }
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
