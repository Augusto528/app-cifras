package com.augusto.cifras.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.appContainer
import com.augusto.cifras.data.entity.TrashRow
import com.augusto.cifras.data.repository.Deletions
import com.augusto.cifras.presentation.components.CardShape
import kotlinx.coroutines.launch

/** Itens excluídos nos últimos 30 dias, para restaurar ou apagar de vez. */
@Composable
internal fun TrashSection() {
    val container = LocalContext.current.appContainer
    val trash = remember { container.deletions.trash }
    val items by trash.collectAsStateWithLifecycle(initialValue = null)
    // Um item, ou a lixeira inteira (id nulo), esperando confirmação.
    var confirming by remember { mutableStateOf<Pair<Long?, String>?>(null) }
    val scope = container.applicationScope

    Text(
        "O que você exclui fica aqui por ${Deletions.TRASH_DAYS} dias, só neste aparelho.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val list = items ?: return
    if (list.isEmpty()) {
        Text("A lixeira está vazia.", style = MaterialTheme.typography.bodyLarge)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        list.forEach { item ->
            Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${item.kind.label} · ${daysLeft(item)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = {
                        scope.launch {
                            container.deletions.notice(
                                if (runCatching { container.deletions.restore(item.id) }.isSuccess) "\"${item.title}\" de volta à biblioteca"
                                else "Não foi possível restaurar."
                            )
                        }
                    }) { Text("Restaurar") }
                    IconButton(onClick = { confirming = item.id to "\"${item.title}\" será apagado de vez." }) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = "Apagar de vez")
                    }
                }
            }
        }
    }
    OutlinedButton(onClick = { confirming = null to "Tudo o que está na lixeira será apagado de vez." }) { Text("Esvaziar a lixeira") }

    confirming?.let { (id, message) ->
        AlertDialog(
            onDismissRequest = { confirming = null },
            title = { Text("Apagar de vez?") },
            text = { Text("$message Não dá para desfazer.") },
            confirmButton = {
                TextButton(onClick = {
                    confirming = null
                    scope.launch { if (id == null) container.deletions.emptyTrash(days = 0) else container.deletions.deleteForever(id) }
                }) { Text("Apagar") }
            },
            dismissButton = { TextButton(onClick = { confirming = null }) { Text("Cancelar") } },
        )
    }
}

private fun daysLeft(item: TrashRow): String {
    val passed = (System.currentTimeMillis() - item.deletedAt) / Deletions.DAY_MS
    val left = (Deletions.TRASH_DAYS - passed).coerceAtLeast(1)
    return if (left == 1L) "resta 1 dia" else "restam $left dias"
}
