package com.augusto.cifras.presentation.settings

import androidx.compose.runtime.LaunchedEffect
import com.augusto.cifras.data.backup.AutoBackup
import com.augusto.cifras.settings.AutoBackupInterval
import com.augusto.cifras.settings.AutoBackupConfig
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Card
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

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            message = runCatching {
                val out = withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt") }
                    ?: error("sem acesso")
                out.use { backup.exportTo(it) }
                "Backup salvo com sucesso."
            }.getOrElse { "Não foi possível salvar o backup." }
            busy = false
        }
    }

    var loadLocal by remember { mutableStateOf<((() -> java.io.InputStream?) -> Unit)?>(null) }
    val restore = rememberRestorePicker(
        onBusy = { busy = it },
        onMessage = { message = it },
        resultTitle = "Backup restaurado",
        onLoader = { loadLocal = it },
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Salve todas as músicas, partituras, repertórios e ajustes de cada cifra num arquivo .zip. Guarde-o onde quiser " +
                "(pasta do aparelho, Google Drive, pen drive) e use-o para restaurar ou passar para outro aparelho.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { exportLauncher.launch("cifras-backup-${LocalDate.now()}.zip") }, enabled = !busy) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Text("Fazer backup", modifier = Modifier.padding(start = 6.dp))
            }
            OutlinedButton(onClick = restore, enabled = !busy) {
                Icon(Icons.Filled.Restore, contentDescription = null)
                Text("Restaurar backup", modifier = Modifier.padding(start = 6.dp))
            }
            if (busy) CircularProgressIndicator(Modifier.padding(start = 8.dp))
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        AutoBackupCard()
        LocalCopiesCard(enabled = !busy) { file -> loadLocal?.invoke { file.inputStream() } }
    }

}

/**
 * Abre um arquivo do app (backup ou repertório compartilhado), mostra o que vai entrar e importa.
 * Devolve a ação que abre o seletor de arquivos.
 */
@Composable
fun rememberRestorePicker(
    onBusy: (Boolean) -> Unit,
    onMessage: (String?) -> Unit,
    resultTitle: String = "Arquivo importado",
    /** Recebe a função que restaura de outra origem (as cópias guardadas no tablet). */
    onLoader: ((((() -> java.io.InputStream?) -> Unit)) -> Unit)? = null,
): () -> Unit {
    val context = LocalContext.current
    val backup = context.appContainer.backupRepository
    val scope = rememberCoroutineScope()
    var pendingPlan by remember { mutableStateOf<RestorePlan?>(null) }
    var result by remember { mutableStateOf<RestoreResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(busy) { onBusy(busy) }
    LaunchedEffect(message) { onMessage(message) }

    val load: (() -> java.io.InputStream?) -> Unit = remember { { open ->
        busy = true
        scope.launch {
            try {
                val input = withContext(Dispatchers.IO) { open() }
                    ?: throw BackupException("Não foi possível ler o arquivo.")
                val file = input.use { backup.read(it) }
                pendingPlan = backup.analyze(file)
                message = null
            } catch (e: BackupException) {
                message = e.message
            } catch (e: Exception) {
                message = "Não foi possível ler o arquivo."
            }
            busy = false
        }
    } }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) load { context.contentResolver.openInputStream(uri) }
    }
    LaunchedEffect(Unit) { onLoader?.invoke(load) }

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
            title = { Text(resultTitle) },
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
    return { importLauncher.launch(arrayOf("application/zip", "application/json", "text/plain", "application/octet-stream")) }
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

/**
 * Backup automático: o arquivo é escolhido uma vez (no Google Drive, por exemplo) e o app o
 * regrava sozinho ao sair, no intervalo escolhido.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoBackupCard() {
    val context = LocalContext.current
    val container = context.appContainer
    val config by container.settingsRepository.autoBackup.collectAsStateWithLifecycle(initialValue = AutoBackupConfig())
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }
    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch { container.autoBackup.setTarget(uri); busy = false }
    }
    Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    "Backup automático",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 10.dp).weight(1f),
                )
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { on -> if (on) chooser.launch("cifras-backup-automatico.zip") else confirmOff = true },
                    enabled = !busy,
                )
            }
            if (!config.enabled) {
                Text(
                    "Ligue e, na tela que abrir, toque no menu (☰) e escolha Google Drive e a pasta onde o " +
                        "backup vai ficar. O app regrava esse arquivo sozinho sempre que você sai dele, no " +
                        "intervalo escolhido abaixo. O próprio Drive guarda as versões anteriores.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val last = config.lastSuccess?.let {
                    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                        .format(java.util.Date(it))
                } ?: "ainda não feito"
                Text(
                    "Salvando em ${AutoBackup.placeOf(config.uri)}. Último backup: $last.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                config.lastError?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AutoBackupInterval.entries.forEach { interval ->
                    FilterChip(
                        selected = config.interval == interval,
                        onClick = { scope.launch { container.settingsRepository.setAutoBackupInterval(interval) } },
                        label = { Text(interval.label) },
                    )
                }
            }
            if (config.enabled) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { busy = true; scope.launch { container.autoBackup.runNow(); busy = false } },
                        enabled = !busy,
                    ) { Text("Fazer agora") }
                    TextButton(onClick = { chooser.launch("cifras-backup-automatico.zip") }, enabled = !busy) {
                        Text("Trocar o arquivo")
                    }
                    if (busy) CircularProgressIndicator(Modifier.padding(start = 8.dp))
                }
            }
        }
    }
    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("Desligar o backup automático?") },
            text = { Text("O arquivo que já está no Drive continua lá; o app só para de atualizá-lo.") },
            confirmButton = {
                TextButton(onClick = { confirmOff = false; scope.launch { container.autoBackup.disable() } }) { Text("Desligar") }
            },
            dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("Cancelar") } },
        )
    }
}

/** As últimas cópias que o app guarda sozinho no tablet, uma por dia. */
@Composable
private fun LocalCopiesCard(enabled: Boolean, onRestore: (java.io.File) -> Unit) {
    val container = LocalContext.current.appContainer
    val copies = remember { container.autoBackup.localCopies() }
    Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Cópias no aparelho", style = MaterialTheme.typography.titleMedium)
            Text(
                "O app guarda sozinho uma cópia por dia das últimas ${AutoBackup.LOCAL_KEEP} vezes que foi usado. " +
                    "Elas somem se o app for desinstalado; para isso existe o backup no Drive.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (copies.isEmpty()) Text("Nenhuma cópia ainda.", style = MaterialTheme.typography.bodyMedium)
            val format = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
            copies.forEach { file ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(format.format(java.util.Date(file.lastModified())), modifier = Modifier.weight(1f))
                    TextButton(onClick = { onRestore(file) }, enabled = enabled) { Text("Restaurar") }
                }
            }
        }
    }
}
