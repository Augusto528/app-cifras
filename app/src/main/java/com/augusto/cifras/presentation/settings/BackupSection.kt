package com.augusto.cifras.presentation.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.augusto.cifras.appContainer
import com.augusto.cifras.data.backup.BackupException
import com.augusto.cifras.data.backup.RestoreResult
import com.augusto.cifras.domain.backup.ConflictStrategy
import com.augusto.cifras.domain.backup.RestorePlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Exportar e restaurar a biblioteca usando o seletor de arquivos do Android (sem login). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupSection() {
    val context = LocalContext.current
    val backup = context.appContainer.backupRepository
    val scope = rememberCoroutineScope()

    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingPlan by remember { mutableStateOf<RestorePlan?>(null) }
    var result by remember { mutableStateOf<RestoreResult?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            message = runCatching {
                val text = backup.export()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
                        ?: error("sem acesso")
                }
                "Backup salvo com sucesso."
            }.getOrElse { "Não foi possível salvar o backup." }
            busy = false
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                } ?: throw BackupException("Não foi possível ler o arquivo.")
                pendingPlan = backup.analyze(backup.parse(text))
                message = null
            } catch (e: BackupException) {
                message = e.message
            } catch (e: Exception) {
                message = "Não foi possível ler o arquivo."
            }
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Salve todas as músicas, repertórios e ajustes de cada cifra num arquivo. Guarde-o onde quiser " +
                "(pasta do tablet, Google Drive, pen drive) e use-o para restaurar ou passar para outro aparelho.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { exportLauncher.launch("cifras-backup-${LocalDate.now()}.json") }, enabled = !busy) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Text("Fazer backup", modifier = Modifier.padding(start = 6.dp))
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !busy) {
                Icon(Icons.Filled.Restore, contentDescription = null)
                Text("Restaurar backup", modifier = Modifier.padding(start = 6.dp))
            }
            if (busy) CircularProgressIndicator(Modifier.padding(start = 8.dp))
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }

    pendingPlan?.let { plan ->
        RestoreDialog(
            plan = plan,
            onDismiss = { pendingPlan = null },
            onConfirm = { strategy ->
                pendingPlan = null
                busy = true
                scope.launch {
                    runCatching { backup.restore(plan, strategy) }
                        .onSuccess { result = it }
                        .onFailure { message = "Não foi possível restaurar o backup. Nada foi alterado." }
                    busy = false
                }
            },
        )
    }

    result?.let { r ->
        AlertDialog(
            onDismissRequest = { result = null },
            title = { Text("Backup restaurado") },
            text = {
                Text(
                    listOf(
                        "${r.added} música(s) adicionada(s)",
                        "${r.replaced} substituída(s)",
                        "${r.skipped} já estava(m) na biblioteca",
                        "${r.setlists} repertório(s) restaurado(s)",
                    ).joinToString("\n")
                )
            },
            confirmButton = { TextButton(onClick = { result = null }) { Text("OK") } },
        )
    }
}

@Composable
private fun RestoreDialog(plan: RestorePlan, onDismiss: () -> Unit, onConfirm: (ConflictStrategy) -> Unit) {
    var strategy by remember { mutableStateOf(ConflictStrategy.SKIP) }
    var confirmReplace by remember { mutableStateOf(false) }

    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("Substituir ${plan.conflicts.size} música(s)?") },
            text = { Text("As versões da biblioteca serão trocadas pelas do backup. Isso não pode ser desfeito.") },
            confirmButton = { TextButton(onClick = { onConfirm(ConflictStrategy.REPLACE) }) { Text("Substituir") } },
            dismissButton = { TextButton(onClick = { confirmReplace = false }) { Text("Voltar") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restaurar backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${plan.newSongs.size} música(s) nova(s) serão adicionadas.")
                if (plan.identical.isNotEmpty()) Text("${plan.identical.size} já estão iguais na biblioteca e serão ignoradas.")
                if (plan.setlists.isNotEmpty()) Text("${plan.setlists.size} repertório(s) no arquivo.")
                if (plan.conflicts.isNotEmpty()) {
                    Text(
                        "${plan.conflicts.size} música(s) já existem com outra versão. O que fazer com elas?",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    StrategyOption("Manter as da biblioteca", strategy == ConflictStrategy.SKIP) { strategy = ConflictStrategy.SKIP }
                    StrategyOption("Substituir pelas do backup", strategy == ConflictStrategy.REPLACE) { strategy = ConflictStrategy.REPLACE }
                    StrategyOption("Manter as duas versões", strategy == ConflictStrategy.KEEP_BOTH) { strategy = ConflictStrategy.KEEP_BOTH }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (strategy == ConflictStrategy.REPLACE && plan.conflicts.isNotEmpty()) confirmReplace = true
                else onConfirm(strategy)
            }) { Text("Restaurar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun StrategyOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}
