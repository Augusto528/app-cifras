package com.augusto.cifras.presentation.setlists

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import com.augusto.cifras.presentation.components.CardShape
import com.augusto.cifras.presentation.components.KeyBadge
import com.augusto.cifras.presentation.components.SearchField
import androidx.compose.material3.Button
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
            Button(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text(confirmLabel) }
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
    /** Cifras e partituras que já estão no repertório: aparecem marcadas com "já está". */
    already: Set<String> = emptySet(),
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
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(16.dp).widthIn(max = 780.dp).fillMaxWidth().fillMaxHeight(0.92f),
        ) {
            Column {
                Row(Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Fechar") }
                }
                SearchField(query, { query = it }, "Pesquisar", Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                if (scores.isNotEmpty()) SingleChoiceSegmentedButtonRow(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                ) {
                    SegmentedButton(!showScores, { showScores = false }, SegmentedButtonDefaults.itemShape(0, 2)) {
                        Text(if (selected.isEmpty()) "Cifras" else "Cifras (${selected.size})")
                    }
                    SegmentedButton(showScores, { showScores = true }, SegmentedButtonDefaults.itemShape(1, 2)) {
                        Text(if (selectedScores.isEmpty()) "Partituras" else "Partituras (${selectedScores.size})")
                    }
                }
                if (folders.isNotEmpty()) Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = folder == null,
                        onClick = { folderId = null },
                        shape = CircleShape,
                        label = { Text("Todas") },
                    )
                    folders.forEach { f ->
                        val tint = f.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
                        val on = f.id == folderId
                        FilterChip(
                            selected = on,
                            onClick = { folderId = if (on) null else f.id },
                            shape = CircleShape,
                            label = { Text(f.name, maxLines = 1) },
                            leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tint.copy(alpha = 0.3f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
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
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            if (count == 0) "Pasta vazia" else "Adicionar a pasta inteira ($count)",
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                if (if (showScores) visibleScores.isEmpty() else visible.isEmpty()) Text(
                    when {
                        !showScores && library.isEmpty() -> "Sua biblioteca ainda não tem músicas."
                        query.isNotBlank() -> "Nada encontrado com essa pesquisa."
                        else -> "Nada desta pasta aqui."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 300.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (showScores) {
                        items(visibleScores, key = { "score-" + it.id }) { score ->
                            val pages = if (score.pageCount == 1) "1 página" else "${score.pageCount} páginas"
                            PickerCard(
                                score.title, score.artist.ifBlank { pages }, score.id in selectedScores, score.id in already,
                                onToggle = { if (it) selectedScores.add(score.id) else selectedScores.remove(score.id) },
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else {
                        items(visible, key = { it.id }) { song ->
                            PickerCard(
                                song.title, song.artist, song.id in selected, song.id in already,
                                onToggle = { if (it) selected.add(song.id) else selected.remove(song.id) },
                            ) {
                                val key = song.originalKey?.takeIf { it.isNotBlank() }
                                KeyBadge(key ?: "–", muted = key == null)
                            }
                        }
                    }
                }
                // Rodapé fixo: quantas foram escolhidas e o botão de adicionar.
                Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when (total) {
                                0 -> "Toque nas músicas para escolher"
                                1 -> "1 escolhida"
                                else -> "$total escolhidas"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { onConfirm(selected.toList(), selectedScores.toList()) },
                            enabled = total > 0,
                            modifier = Modifier.height(48.dp),
                        ) { Text(if (total == 0) "Adicionar" else "Adicionar ($total)") }
                    }
                }
            }
        }
    }
}

private fun matchesScore(score: Score, query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return score.title.contains(q, ignoreCase = true) || score.artist.contains(q, ignoreCase = true)
}

/** Cartão de uma música na janela de adicionar; o cartão inteiro marca e desmarca. */
@Composable
private fun PickerCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    already: Boolean,
    onToggle: (Boolean) -> Unit,
    leading: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        checked = checked,
        onCheckedChange = onToggle,
        shape = CardShape,
        color = if (checked) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        contentColor = if (checked) scheme.onSecondaryContainer else scheme.onSurface,
        border = if (checked) BorderStroke(2.dp, scheme.primary) else null,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val details = listOf(if (already) "Já está no repertório" else "", subtitle).filter { it.isNotBlank() }
                if (details.isNotEmpty()) Text(
                    details.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (already) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                if (checked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (checked) scheme.primary else scheme.outline,
            )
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
