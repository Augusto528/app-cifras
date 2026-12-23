package com.augusto.cifras.presentation.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.augusto.cifras.data.export.ExportJob
import com.augusto.cifras.data.export.PdfExporter
import com.augusto.cifras.domain.export.ExportLayout
import com.augusto.cifras.domain.export.ExportMode
import kotlinx.coroutines.launch
import java.io.File

/**
 * Exportar em PDF: escolher entre a cifra completa e só a letra, e então salvar num arquivo
 * ou compartilhar direto (WhatsApp, e-mail...).
 */
@Composable
fun ExportDialog(
    title: String,
    onDismiss: () -> Unit,
    build: suspend (ExportMode) -> ExportJob?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableStateOf(ExportMode.CHORDS) }
    var includeScores by rememberSaveable { mutableStateOf(true) }
    val hasScores by produceState(false) { value = runCatching { build(mode)?.hasScores }.getOrNull() ?: false }
    var busy by remember { mutableStateOf(false) }

    fun fail() = Toast.makeText(context, "Não foi possível gerar o PDF", Toast.LENGTH_SHORT).show()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val ok = runCatching {
                val job = build(mode) ?: error("vazio")
                context.contentResolver.openOutputStream(uri)?.use { PdfExporter.write(job, mode, includeScores, it) } ?: error("sem arquivo")
            }.isSuccess
            busy = false
            if (ok) {
                Toast.makeText(context, "PDF salvo", Toast.LENGTH_SHORT).show()
                onDismiss()
            } else fail()
        }
    }

    fun share() {
        busy = true
        scope.launch {
            val file = runCatching {
                val job = build(mode) ?: error("vazio")
                val dir = File(context.cacheDir, "exports").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                File(dir, ExportLayout.fileName(job.title, mode)).also { f -> f.outputStream().use { PdfExporter.write(job, mode, includeScores, it) } }
            }.getOrNull()
            busy = false
            if (file == null) { fail(); return@launch }
            val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
            val send = Intent(Intent.ACTION_SEND)
                .setType("application/pdf")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(send, "Compartilhar PDF"))
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Exportar PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("O que vai no PDF de \"$title\"?", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportMode.entries.forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) })
                    }
                }
                Text(
                    when (mode) {
                        ExportMode.CHORDS -> "Acordes sobre a letra, no tom e no capo em que você toca."
                        ExportMode.LYRICS -> "Só a letra, maior e sem acordes, para quem canta."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (hasScores) Row(
                    Modifier.fillMaxWidth().toggleable(includeScores, role = Role.Checkbox, onValueChange = { includeScores = it }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(checked = includeScores, onCheckedChange = null)
                    Text("Incluir partituras (PDF)")
                }
                if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Gerando o PDF...")
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(enabled = !busy, onClick = { save.launch(ExportLayout.fileName(title, mode)) }) { Text("Salvar") }
                Button(enabled = !busy, onClick = { share() }, modifier = Modifier.padding(start = 8.dp)) { Text("Compartilhar") }
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancelar") } },
    )
}
