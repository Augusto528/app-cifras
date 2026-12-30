package com.augusto.cifras.presentation.settings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.augusto.cifras.appContainer
import com.augusto.cifras.data.audio.Memo
import com.augusto.cifras.data.repository.Deletions.Companion.DAY_MS
import com.augusto.cifras.presentation.components.CardShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gravações de uma música. */
private data class SongMemos(val title: String, val memos: List<Memo>)

private data class Usage(val scores: Int, val scoreBytes: Long, val trashBytes: Long, val songs: List<SongMemos>) {
    val memos: List<Memo> get() = songs.flatMap { it.memos }
}

private fun List<Memo>.bytes() = sumOf { it.file.length() }

/** Quanto as partituras e as gravações ocupam, e limpeza das gravações antigas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StorageSection() {
    val context = LocalContext.current
    val container = context.appContainer
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    val usage by produceState<Usage?>(null, reload) {
        value = withContext(Dispatchers.IO) {
            val titles = container.songRepository.observeSummaries().first().associate { it.id to it.title }
            val scores = container.scoreRepository.folder.listFiles().orEmpty().filter { it.isFile }
            Usage(
                scores = scores.size,
                scoreBytes = scores.sumOf { it.length() },
                trashBytes = java.io.File(container.filesDir, "scores-trash").listFiles().orEmpty().sumOf { it.length() },
                songs = container.memos.all().map { (id, memos) -> SongMemos(titles[id] ?: "Música que não está mais na biblioteca", memos) }
                    .sortedByDescending { it.memos.bytes() },
            )
        }
    }
    // Gravações esperando a confirmação para apagar, e de onde são.
    var deleting by remember { mutableStateOf<Pair<List<Memo>, String>?>(null) }
    val size: (Long) -> String = { Formatter.formatShortFileSize(context, it) }
    val u = usage ?: return

    UsageRow("Partituras (${u.scores})", size(u.scoreBytes))
    UsageRow("Gravações de ensaio (${u.memos.size})", size(u.memos.bytes()))
    if (u.trashBytes > 0) UsageRow("Partituras na lixeira", size(u.trashBytes))

    Text("Limpar gravações", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    if (u.memos.isEmpty()) {
        Text("Não há gravações neste aparelho.", style = MaterialTheme.typography.bodyLarge)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(3 to "Com mais de 3 meses", 6 to "Com mais de 6 meses", 12 to "Com mais de 1 ano").forEach { (months, label) ->
            val old = u.memos.filter { it.createdAt < System.currentTimeMillis() - months * 30 * DAY_MS }
            OutlinedButton(onClick = { deleting = old to label.lowercase() }, enabled = old.isNotEmpty()) { Text("$label (${old.size})") }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        u.songs.forEach { song ->
            Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(song.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${count(song.memos.size)} · ${size(song.memos.bytes())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { deleting = song.memos to "de \"${song.title}\"" }) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = "Apagar as gravações de ${song.title}")
                    }
                }
            }
        }
    }

    deleting?.let { (memos, from) ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Apagar gravações?") },
            text = { Text("${count(memos.size)} $from, ${size(memos.bytes())} no total. Elas não vão para a lixeira e não dá para desfazer.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        withContext(Dispatchers.IO) { memos.forEach(container.memos::delete) }
                        reload++
                    }
                }) { Text("Apagar") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
}

private fun count(n: Int) = if (n == 1) "1 gravação" else "$n gravações"

@Composable
private fun UsageRow(label: String, size: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(size, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}
