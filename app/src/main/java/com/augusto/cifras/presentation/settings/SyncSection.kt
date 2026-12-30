package com.augusto.cifras.presentation.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.appContainer
import com.augusto.cifras.data.sync.DriveSync
import com.augusto.cifras.data.sync.DriveSyncStatus
import com.augusto.cifras.data.sync.NeedsConsentException
import com.augusto.cifras.settings.DriveSyncConfig
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/** Liga a sincronização pelo Google Drive e mostra a situação. */
@Composable
fun SyncSection() {
    val container = LocalContext.current.appContainer
    val sync = container.driveSync
    val config by container.settingsRepository.driveSync.collectAsStateWithLifecycle(initialValue = null)
    val status by sync.status.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var connecting by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        scope.launch {
            problem = if (result.resultCode != Activity.RESULT_OK && result.data == null) "Autorização cancelada."
            else runCatching { sync.finishConsent(result.data) }.exceptionOrNull()?.let(DriveSync::message)
            connecting = false
        }
    }
    val connect: () -> Unit = {
        connecting = true
        problem = null
        scope.launch {
            val error = runCatching { sync.connect() }.exceptionOrNull()
            val screen = (error as? NeedsConsentException)?.intent
            if (screen != null) {
                consent.launch(IntentSenderRequest.Builder(screen).build())
            } else {
                problem = error?.let(DriveSync::message)
                connecting = false
            }
        }
    }

    SyncContent(
        config = config ?: return,
        status = status,
        connecting = connecting,
        problem = problem,
        onConnect = connect,
        onSyncNow = sync::syncNow,
        onDisconnect = { scope.launch { sync.disconnect() } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SyncContent(
    config: DriveSyncConfig,
    status: DriveSyncStatus,
    connecting: Boolean,
    problem: String?,
    onConnect: () -> Unit,
    onSyncNow: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Deixa cifras, partituras, repertórios, pastas, ensaios e gravações iguais nos seus aparelhos, pelo seu Google Drive. " +
                "Ligue nos dois com a mesma conta. Sem internet o app funciona igual e junta tudo depois.",
            style = MaterialTheme.typography.bodyMedium,
            color = quiet,
        )
        if (!config.enabled) {
            Button(onClick = onConnect, enabled = !connecting) {
                Text(if (connecting) "Conectando…" else "Conectar ao Google Drive")
            }
        } else Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ligada", style = MaterialTheme.typography.titleMedium)
                config.email?.let { Text("Conta: $it", style = MaterialTheme.typography.bodyMedium) }
                Text(
                    config.lastSuccess?.let {
                        "Última sincronização: " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))
                    } ?: "Ainda não sincronizou",
                    style = MaterialTheme.typography.bodyMedium,
                    color = quiet,
                )
                if (status.pendingFiles > 0) Text(
                    (if (status.pendingFiles == 1) "1 arquivo espera" else "${status.pendingFiles} arquivos esperam") +
                        " o Wi-Fi. \"Sincronizar agora\" usa os dados móveis.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                status.error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
                if (status.running) LinearProgressIndicator(Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (status.needsConsent) Button(onClick = onConnect, enabled = !connecting) { Text("Autorizar de novo") }
                    else Button(onClick = onSyncNow, enabled = !status.running) { Text("Sincronizar agora") }
                    OutlinedButton(onClick = onDisconnect, enabled = !status.running) { Text("Desconectar") }
                }
            }
        }
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
    }
}
