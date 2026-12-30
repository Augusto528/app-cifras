package com.augusto.cifras.presentation.viewer

import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.augusto.cifras.presentation.components.isPresenter
import androidx.compose.runtime.collectAsState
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
import com.augusto.cifras.appContainer
import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.domain.model.SongHistoryItem
import com.augusto.cifras.domain.music.AccidentalPreference
import com.augusto.cifras.domain.music.formatDuration
import com.augusto.cifras.importer.text.ChordSheetFormatter
import java.text.DateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

/** Escolhe a partitura ligada a esta cifra (para alternar entre as duas no palco). */
@Composable
fun LinkScoreDialog(current: String?, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    val scores by LocalContext.current.appContainer.scoreRepository.observeAll().collectAsState(initial = emptyList())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Partitura ligada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Com uma partitura ligada, o botão \"Partitura\" (ou um botão do pedal, em Configurações → Pedal) troca entre as duas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (scores.isEmpty()) Text("Nenhuma partitura importada ainda.")
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(scores, key = { it.id }) { score ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(score.id) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (score.id == current) Icon(Icons.Filled.Check, contentDescription = "Ligada", modifier = Modifier.padding(end = 8.dp))
                            Column {
                                Text(score.title, fontWeight = if (score.id == current) FontWeight.SemiBold else FontWeight.Normal)
                                if (score.artist.isNotBlank()) Text(score.artist, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        dismissButton = if (current != null) ({ TextButton(onClick = { onPick(null) }) { Text("Desligar") } }) else null,
    )
}

/** Edições anteriores da cifra; tocar numa mostra como era e permite voltar a ela. */
@Composable
fun HistoryDialog(song: Song, onRestore: (Long) -> Unit, onDismiss: () -> Unit) {
    val repo = LocalContext.current.appContainer.songRepository
    val items by remember(song.id) { repo.observeHistory(song.id) }.collectAsState(initial = emptyList())
    var preview by remember { mutableStateOf<SongHistoryItem?>(null) }
    val format = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val open = preview
    if (open != null) {
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("Como era em ${format.format(Date(open.savedAt))}") },
            text = {
                Text(
                    listOfNotNull(open.title, open.artist.ifBlank { null }, open.originalKey?.let { "Tom $it" }).joinToString(" · ") +
                        "\n\n" + ChordSheetFormatter.format(open.content),
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { onRestore(open.id) }) { Text("Voltar para esta") } },
            dismissButton = { TextButton(onClick = { preview = null }) { Text("Voltar à lista") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Histórico de edições") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Antes de cada edição, o app guarda como a cifra estava (as últimas 20). Voltar a uma delas também " +
                        "guarda a atual aqui, então dá para desfazer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (items.isEmpty()) Text("Ainda não há edições anteriores desta música.")
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(items, key = { it.id }) { h ->
                        Column(Modifier.fillMaxWidth().clickable { preview = h }.padding(vertical = 10.dp)) {
                            Text(format.format(Date(h.savedAt)), fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(h.title, h.originalKey?.let { "Tom $it" }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

/** Repertórios com data em que a música (qualquer versão) entrou. */
@Composable
fun EventsDialog(song: Song, onDismiss: () -> Unit) {
    val repo = LocalContext.current.appContainer.setlistRepository
    val events by remember(song.versionRoot) { repo.observeSongEvents(song.versionRoot) }.collectAsState(initial = emptyList())
    val today = LocalDate.now().toEpochDay()
    val format = remember { DateTimeFormatter.ofPattern("d/M/yyyy", Locale.forLanguageTag("pt-BR")) }
    val past = events.filter { it.day <= today }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Em quais eventos foi tocada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    when {
                        events.isEmpty() -> "Ainda não entrou em nenhum repertório com data. Ponha a data do evento no repertório para ela aparecer aqui."
                        past.isEmpty() -> "Ainda não foi tocada em eventos passados."
                        else -> "Tocada em ${past.size} evento(s); a última vez há ${daysAgo(today - past.first().day)}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(events) { e ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(LocalDate.ofEpochDay(e.day).format(format), modifier = Modifier.padding(end = 12.dp), fontWeight = FontWeight.SemiBold)
                            Text(e.name + if (e.day > today) " (próximo)" else "", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

fun daysAgo(days: Long): String = when {
    days <= 0L -> "menos de um dia"
    days == 1L -> "1 dia"
    days < 14 -> "$days dias"
    days < 60 -> "${days / 7} semanas"
    else -> "${days / 30} meses"
}

/** Ajustes da música num painel só: tom, capo, grafia, fonte, colunas, andamento e só letra. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdjustmentsSheet(
    state: SongViewerUiState,
    onDismiss: () -> Unit,
    pickKey: () -> Unit,
    pickCapo: () -> Unit,
    cycleAccidentals: () -> Unit,
    fontSize: (Float) -> Unit,
    cycleColumns: () -> Unit,
    editBpm: () -> Unit,
    editDuration: () -> Unit,
    toggleLyrics: () -> Unit,
    toggleDegrees: () -> Unit,
    transpose: (Int) -> Unit,
    speed: (Float) -> Unit,
    metronomeOn: Boolean = false,
    /** Nulo fora do palco, onde o metrônomo já tem botão na barra. */
    toggleMetronome: (() -> Unit)? = null,
) {
    val song = state.song ?: return
    val settings = state.settings
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Group("Tom e capotraste") {
                OutlinedButton(onClick = { transpose(-1) }) { Text("−½ tom") }
                OutlinedButton(onClick = pickKey) { Text("Tom: ${state.displayedKey ?: "escolher"}") }
                OutlinedButton(onClick = { transpose(1) }) { Text("+½ tom") }
                OutlinedButton(onClick = pickCapo) { Text(if (state.playCapo > 0) "Capo ${state.playCapo}ª" else "Capotraste") }
                OutlinedButton(onClick = cycleAccidentals) {
                    Text(
                        when (settings.accidentalPreference) {
                            AccidentalPreference.AUTO -> "♯♭ automático"
                            AccidentalPreference.SHARPS -> "Sempre ♯"
                            AccidentalPreference.FLATS -> "Sempre ♭"
                        }
                    )
                }
            }
            Group("Leitura") {
                OutlinedButton(onClick = { fontSize(-2f) }) { Text("A−") }
                Text("Fonte ${settings.sheetFontSize.toInt()}", modifier = Modifier.align(Alignment.CenterVertically))
                OutlinedButton(onClick = { fontSize(2f) }) { Text("A+") }
                OutlinedButton(onClick = cycleColumns) { Text("Colunas: ${settings.sheetColumns}") }
                FilterChip(selected = settings.lyricsOnly, onClick = toggleLyrics, label = { Text("Só a letra") })
                FilterChip(selected = settings.showDegrees, onClick = toggleDegrees, label = { Text("Graus (I, IV, V)") })
            }
            Group("Andamento e rolagem") {
                if (song.durationSeconds == null && isPresenter()) {
                    OutlinedButton(onClick = { speed(-1f) }) { Text("Mais lenta") }
                    Text("Rolagem ${state.scrollSpeed.toInt()}", modifier = Modifier.align(Alignment.CenterVertically))
                    OutlinedButton(onClick = { speed(1f) }) { Text("Mais rápida") }
                }
                toggleMetronome?.let { FilterChip(selected = metronomeOn, onClick = it, label = { Text("Metrônomo") }) }
                OutlinedButton(onClick = editBpm) { Text("♩ ${song.bpm?.let { "$it BPM" } ?: "definir BPM"}") }
                OutlinedButton(onClick = editDuration) {
                    Text(song.durationSeconds?.let { "Duração ${formatDuration(it)}" } ?: "Duração da música")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Group(title: String, content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
