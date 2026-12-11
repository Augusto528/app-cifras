package com.augusto.cifras.presentation.setlists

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
            initializer { SetlistDetailViewModel(setlistId, container.setlistRepository, container.songRepository, container.scoreRepository, container.deletions) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DuplicateAddDialog(viewModel.adder)
    var picking by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    LaunchedEffect(state.notFound) { if (state.notFound) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
                actions = {
                    IconButton(onClick = { renaming = true }) { Icon(Icons.Filled.Edit, contentDescription = "Renomear") }
                    IconButton(onClick = { deleting = true }) { Icon(Icons.Filled.Delete, contentDescription = "Excluir repertório") }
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
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { state.entries.firstOrNull()?.let { onPlay(it, 0) } },
                        enabled = state.entries.isNotEmpty(),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Text("Tocar em sequência", modifier = Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(onClick = { picking = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("Adicionar", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                if (state.entries.isEmpty()) {
                    Text(
                        "Este repertório está vazio. Toque em \"Adicionar\" para escolher cifras e partituras da biblioteca.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
                    itemsIndexed(state.entries, key = { _, e -> e.entryId }) { index, entry ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPlay(entry, index) }
                                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${index + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(36.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val sub = listOfNotNull(
                                    "Partitura (PDF)".takeIf { entry.isScore },
                                    entry.artist.takeIf { it.isNotBlank() },
                                    entry.originalKey?.takeIf { it.isNotBlank() }?.let { key ->
                                        val shown = entry.transposeSteps?.let {
                                            com.augusto.cifras.domain.music.Transposer.transposeKey(key, it, com.augusto.cifras.domain.music.AccidentalPreference.AUTO)
                                        }
                                        if (shown != null) "Tom $shown (neste repertório)" else "Tom $key"
                                    },
                                    entry.playCapo?.takeIf { it > 0 }?.let { "capo ${it}ª" },
                                ).joinToString(" · ")
                                if (sub.isNotEmpty()) {
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { viewModel.move(index, index - 1) }, enabled = index > 0) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Subir")
                            }
                            IconButton(onClick = { viewModel.move(index, index + 1) }, enabled = index < state.entries.lastIndex) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Descer")
                            }
                            IconButton(onClick = { viewModel.remove(entry) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Tirar do repertório")
                            }
                        }
                        HorizontalDivider(Modifier.padding(start = 52.dp))
                    }
                }
            }
        }
    }

    if (picking) {
        SongPickerDialog(
            library = state.library,
            scores = state.scores,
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
            text = { Text("\"${state.name}\" será excluído. As músicas continuam na biblioteca.") },
            confirmButton = { TextButton(onClick = { deleting = false; viewModel.delete() }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancelar") } },
        )
    }
}
