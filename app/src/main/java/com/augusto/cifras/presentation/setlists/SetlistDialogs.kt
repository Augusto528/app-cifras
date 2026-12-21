package com.augusto.cifras.presentation.setlists

import com.augusto.cifras.domain.model.FolderTree
import com.augusto.cifras.domain.model.FolderLinks
import com.augusto.cifras.appContainer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Folder
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.domain.model.Setlist
import com.augusto.cifras.domain.model.SetlistGroups
import com.augusto.cifras.domain.music.capitalizeFirst
import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.presentation.library.LibraryFilters
import com.augusto.cifras.presentation.library.LibrarySearch

/** Diálogo simples para dar nome a um repertório (criar ou renomear). */
@Composable
fun SetlistNameDialog(
    title: String,
    initial: String = "",
    confirmLabel: String = "Salvar",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.capitalizeFirst() },
                label = { Text("Nome do repertório") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Escolha de cifras e partituras da biblioteca para adicionar a um repertório. */
@Composable
fun SongPickerDialog(
    library: List<SongSummary>,
    onDismiss: () -> Unit,
    onConfirm: (songIds: List<String>, scoreIds: List<String>) -> Unit,
    scores: List<Score> = emptyList(),
    title: String = "Adicionar ao repertório",
) {
    var query by remember { mutableStateOf("") }
    var showScores by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    val selectedScores = remember { mutableStateListOf<String>() }
    // Pastas: tocar numa mostra só o que está nela (e nas subpastas); a pesquisa vale junto.
    val container = LocalContext.current.appContainer
    val folderList by remember { container.folderRepository.observeAll() }.collectAsState(initial = emptyList())
    val links by remember { container.folderRepository.observeLinks() }.collectAsState(initial = FolderLinks())
    val tree = remember(folderList) { FolderTree(folderList) }
    val folders = remember(tree) { tree.flattened() }
    var folderId by remember { mutableStateOf<String?>(null) }
    val folder = tree[folderId]
    val folderSongs = remember(folder, links, tree) { folder?.let { links.songsUnder(tree, it.id) } }
    val folderScores = remember(folder, links, tree) { folder?.let { links.scoresUnder(tree, it.id) } }
    val visible = LibrarySearch.filter(library, LibraryFilters(query = query))
        .filter { folderSongs == null || it.id in folderSongs }
    val visibleScores = scores.filter { matchesScore(it, query) && (folderScores == null || it.id in folderScores) }
    val total = selected.size + selectedScores.size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (scores.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                        FilterChip(
                            selected = !showScores,
                            onClick = { showScores = false },
                            label = { Text(if (selected.isEmpty()) "Cifras" else "Cifras (${selected.size})") },
                        )
                        FilterChip(
                            selected = showScores,
                            onClick = { showScores = true },
                            label = { Text(if (selectedScores.isEmpty()) "Partituras" else "Partituras (${selectedScores.size})") },
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Pesquisar") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (folders.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = folder == null,
                            onClick = { folderId = null },
                            label = { Text("Todas") },
                        )
                        folders.forEach { f ->
                            val tint = f.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
                            val on = f.id == folderId
                            FilterChip(
                                selected = on,
                                onClick = { folderId = if (on) null else f.id },
                                label = { Text(f.name, maxLines = 1) },
                                leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null, tint = if (on) MaterialTheme.colorScheme.onPrimaryContainer else tint, modifier = Modifier.size(18.dp)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tint.copy(alpha = 0.35f),
                                ),
                            )
                        }
                    }
                }
                if (folder != null) {
                    val inFolder = library.filter { it.id in folderSongs.orEmpty() }.map { it.id }
                    val scoresInFolder = scores.filter { it.id in folderScores.orEmpty() }.map { it.id }
                    val count = inFolder.size + scoresInFolder.size
                    TextButton(
                        onClick = {
                            onConfirm(
                                (selected + inFolder).distinct(),
                                (selectedScores + scoresInFolder).distinct(),
                            )
                        },
                        enabled = count > 0,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            if (count == 0) "Pasta vazia" else "Adicionar a pasta inteira ($count)",
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                if (!showScores && library.isEmpty()) {
                    Text("Sua biblioteca ainda não tem músicas.", modifier = Modifier.padding(top = 16.dp))
                }
                if (folder != null && (if (showScores) visibleScores.isEmpty() else visible.isEmpty())) {
                    Text(
                        if (query.isBlank()) "Nada desta pasta aqui." else "Nada desta pasta com essa pesquisa.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                LazyColumn(Modifier.heightIn(max = 420.dp).padding(top = 8.dp)) {
                    if (showScores) {
                        items(visibleScores, key = { "score-" + it.id }) { score ->
                            val checked = score.id in selectedScores
                            PickerRow(score.title, score.artist.ifBlank { "${score.pageCount} página(s)" }, checked) {
                                if (checked) selectedScores.remove(score.id) else selectedScores.add(score.id)
                            }
                        }
                    } else {
                        items(visible, key = { it.id }) { song ->
                            val checked = song.id in selected
                            PickerRow(song.title, song.artist, checked) {
                                if (checked) selected.remove(song.id) else selected.add(song.id)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected.toList(), selectedScores.toList()) }, enabled = total > 0) {
                Text(if (total == 0) "Adicionar" else "Adicionar ($total)")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun matchesScore(score: Score, query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return score.title.contains(q, ignoreCase = true) || score.artist.contains(q, ignoreCase = true)
}

@Composable
private fun PickerRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.padding(start = 8.dp)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Escolha de um repertório para receber uma música, com opção de criar um novo. */
@Composable
fun AddToSetlistDialog(
    setlists: List<Setlist>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
    onCreate: (String) -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        SetlistNameDialog(
            title = "Novo repertório",
            confirmLabel = "Criar e adicionar",
            onDismiss = { creating = false },
            onConfirm = { onCreate(it) },
        )
        return
    }
    // Só os ativos: com data de hoje em diante (por data) e os sem data; os de data passada ficam de fora.
    val today = remember { todayEpochDay() }
    val active = remember(setlists, today) { SetlistGroups.of(setlists, today).let { it.upcoming + it.undated } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar ao repertório") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(active, key = { it.id }) { setlist ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(setlist.id) }
                            .padding(vertical = 10.dp),
                    ) {
                        Text("${setlist.name}  (${setlist.songCount})", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            setlist.eventDate?.let { eventDateText(it, today) } ?: "Sem data",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (setlist.eventDate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    TextButton(onClick = { creating = true }) { Text("+ Novo repertório") }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
