package com.augusto.cifras.presentation.setlists

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.domain.repository.SetlistRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Itens que iam para um repertório onde alguns já estão. */
data class PendingAdd(
    val setlistId: String,
    val setlistName: String,
    val songIds: List<String>,
    val scoreIds: List<String>,
    val repeated: Set<String>,
) {
    val total get() = songIds.size + scoreIds.size
    val allRepeated get() = repeated.size >= total
}

/**
 * Adiciona a um repertório avisando quando algo já está nele: dá para pôr de novo assim
 * mesmo (a mesma música tocada duas vezes), pular as repetidas ou desistir.
 */
class SetlistAdder(
    private val setlists: SetlistRepository,
    private val scope: CoroutineScope,
    private val onAdded: (setlistName: String, count: Int) -> Unit = { _, _ -> },
) {
    private val _pending = MutableStateFlow<PendingAdd?>(null)
    val pending: StateFlow<PendingAdd?> = _pending.asStateFlow()

    fun add(setlistId: String, songIds: List<String>, scoreIds: List<String>) {
        if (songIds.isEmpty() && scoreIds.isEmpty()) return
        scope.launch {
            val present = setlists.itemIds(setlistId)
            val repeated = (songIds + scoreIds).filter { it in present }.toSet()
            if (repeated.isEmpty()) {
                write(setlistId, songIds, scoreIds)
                onAdded(setlists.nameOf(setlistId).orEmpty(), songIds.size + scoreIds.size)
            } else {
                _pending.value = PendingAdd(setlistId, setlists.nameOf(setlistId).orEmpty(), songIds, scoreIds, repeated)
            }
        }
    }

    /** [includeRepeated]: põe também as que já estavam (ficam duas vezes). */
    fun confirm(includeRepeated: Boolean) {
        val p = _pending.value ?: return
        _pending.value = null
        val songs = if (includeRepeated) p.songIds else p.songIds.filter { it !in p.repeated }
        val scores = if (includeRepeated) p.scoreIds else p.scoreIds.filter { it !in p.repeated }
        scope.launch {
            write(p.setlistId, songs, scores)
            if (songs.size + scores.size > 0) onAdded(p.setlistName, songs.size + scores.size)
        }
    }

    fun cancel() {
        _pending.value = null
    }

    private suspend fun write(setlistId: String, songIds: List<String>, scoreIds: List<String>) {
        if (songIds.isNotEmpty()) setlists.addSongs(setlistId, songIds)
        if (scoreIds.isNotEmpty()) setlists.addScores(setlistId, scoreIds)
    }
}

@Composable
fun DuplicateAddDialog(adder: SetlistAdder) {
    val pending by adder.pending.collectAsStateWithLifecycle()
    val p = pending ?: return
    val name = p.setlistName.ifBlank { "o repertório" }
    val text = when {
        p.total == 1 -> "Essa música já está em \"$name\". Quer colocar de novo, para tocar mais uma vez?"
        p.allRepeated -> "Todas as ${p.total} já estão em \"$name\". Quer colocar de novo assim mesmo?"
        p.repeated.size == 1 -> "Uma das ${p.total} já está em \"$name\"."
        else -> "${p.repeated.size} das ${p.total} já estão em \"$name\"."
    }
    AlertDialog(
        onDismissRequest = adder::cancel,
        title = { Text("Já está no repertório") },
        text = { Text(text) },
        confirmButton = {
            Column {
                TextButton(onClick = { adder.confirm(includeRepeated = true) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (p.total == 1) "Colocar de novo" else "Colocar todas, repetindo")
                }
                if (!p.allRepeated) {
                    TextButton(onClick = { adder.confirm(includeRepeated = false) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Só as que faltam")
                    }
                }
                TextButton(onClick = adder::cancel, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
            }
        },
    )
}
