package com.augusto.cifras.presentation.viewer

import androidx.compose.material3.Button
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.augusto.cifras.domain.model.Song
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Abre o link de "Ouvir" no app que souber abrir (YouTube, navegador...). */
fun openListenUrl(context: Context, url: String) {
    val fixed = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fixed)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Nenhum app abre este link", Toast.LENGTH_SHORT).show()
    }
}

/** Lembrete do item no repertório, logo acima da cifra. */
@Composable
fun EntryNoteBanner(note: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.StickyNote2, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
            Text(note, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
        }
    }
}

/** "A seguir: ..." no fim da cifra, para já saber qual é a próxima. */
@Composable
fun NextUp(next: NextItem, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(Modifier.padding(bottom = 12.dp))
        Text("A seguir", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(next.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        next.change?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
    }
}

/** Relógio e tempo desde que o modo palco abriu. */
@Composable
fun StageClock(startedAt: Long, modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val clock = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val elapsed = ((now - startedAt) / 1000).coerceAtLeast(0)
    val elapsedText = if (elapsed >= 3600) {
        "%d:%02d:%02d".format(elapsed / 3600, elapsed / 60 % 60, elapsed % 60)
    } else {
        "%d:%02d".format(elapsed / 60, elapsed % 60)
    }
    Text(
        "${clock.format(Date(now))} · $elapsedText",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** Lembrete deste item no repertório ("entrar só no refrão"). */
@Composable
fun EntryNoteDialog(current: String?, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nota neste repertório") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Aparece só quando a música é tocada neste repertório.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(200) },
                    placeholder = { Text("Ex.: começar só no refrão") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(text.trim().ifEmpty { null }) }) { Text("Salvar") } },
        dismissButton = {
            Row {
                if (!current.isNullOrBlank()) TextButton(onClick = { onSave(null) }) { Text("Apagar") }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        },
    )
}

/**
 * Versões da música: abrir outra, criar uma cópia para fazer um arranjo próprio, dar nome
 * e escolher qual aparece na biblioteca.
 */
@Composable
fun VersionsDialog(
    versions: List<Song>,
    current: Song,
    inSetlist: Boolean,
    onOpen: (String) -> Unit,
    onCreate: (String) -> Unit,
    onRename: (String, String?) -> Unit,
    onMakeMain: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Song?>(null) }
    val list = versions.ifEmpty { listOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Versões") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (inSetlist) "Escolha a versão que este repertório vai tocar."
                    else "Cada versão tem letra, acordes, tom e notas próprios. Só a principal aparece na biblioteca; a pesquisa mostra todas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(list, key = { it.id }) { v ->
                        val selected = v.id == current.id
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { onOpen(v.id) }, modifier = Modifier.weight(1f)) {
                                Column(Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (selected) Icon(Icons.Filled.Check, contentDescription = "Aberta", modifier = Modifier.padding(end = 6.dp))
                                        Text(
                                            versionLabel(v),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        listOfNotNull(
                                            v.originalKey?.let { "Tom $it" },
                                            if (v.versionGroup == null) "principal" else null,
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(onClick = { renaming = v }) { Icon(Icons.Filled.Edit, contentDescription = "Dar nome à versão") }
                            if (v.versionGroup != null) {
                                IconButton(onClick = { onMakeMain(v.id) }) {
                                    Icon(Icons.Filled.Star, contentDescription = "Tornar a principal")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { creating = true }) { Text("Nova versão") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
    if (creating) {
        NameDialog(
            title = "Nova versão",
            hint = "Uma cópia de \"${versionLabel(current)}\" para você mudar à vontade.",
            initial = "",
            placeholder = "Ex.: Acústica, Meu arranjo, Tom do coral",
            onSave = { name -> onCreate(name.orEmpty()); creating = false },
            onDismiss = { creating = false },
        )
    }
    renaming?.let { v ->
        NameDialog(
            title = "Nome da versão",
            hint = null,
            initial = v.versionName.orEmpty(),
            placeholder = if (v.versionGroup == null) "Original" else "Ex.: Acústica",
            onSave = { name -> onRename(v.id, name); renaming = null },
            onDismiss = { renaming = null },
        )
    }
}

fun versionLabel(song: Song): String = song.versionName ?: if (song.versionGroup == null) "Original" else "Versão"

@Composable
private fun NameDialog(
    title: String,
    hint: String?,
    initial: String,
    placeholder: String,
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(40) },
                    singleLine = true,
                    placeholder = { Text(placeholder) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(text.trim().ifEmpty { null }) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
