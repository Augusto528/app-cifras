package com.augusto.cifras.presentation.update

import androidx.compose.ui.text.font.FontWeight
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.appContainer
import java.io.File

/** Aparece ao abrir o app quando há versão nova. No Wi-Fi, já começa a baixar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val updater = LocalContext.current.appContainer.updater
    val state by updater.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.prompt) {
        updater.promptShown()
        if (updater.onFreeNetwork()) updater.download()
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Atualização do app", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                UpdateSection()
                TextButton(onClick = onBack) { Text("Agora não") }
            }
        }
    }
}

/** Situação da atualização e o botão do próximo passo; usada também em Configurações. */
@Composable
fun UpdateSection() {
    val context = LocalContext.current
    val updater = context.appContainer.updater
    val state by updater.state.collectAsStateWithLifecycle()
    val update = state.update
    val file = state.file
    val progress = state.progress

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val ready = updater.state.value.file
        if (ready != null && context.packageManager.canRequestPackageInstalls()) install(context, ready)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (update != null) Text("Versão ${update.version} disponível", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Versão instalada: ${updater.currentVersion}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.message?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        when {
            update == null -> OutlinedButton(onClick = { updater.check() }, enabled = !state.checking) {
                Text(if (state.checking) "Procurando…" else "Procurar atualização")
            }
            file != null -> {
                Text(
                    "Tudo pronto. A versão nova instala por cima desta e mantém suas músicas.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (!context.packageManager.canRequestPackageInstalls()) Text(
                    "Na primeira vez, o Android abre uma tela para você permitir que o Cifras instale apps. " +
                        "Ative a opção e volte. Se o app fechar, abra de novo: o download fica guardado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = {
                    if (context.packageManager.canRequestPackageInstalls()) install(context, file)
                    else askPermission.launch(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    )
                }) { Text("Instalar") }
            }
            progress != null -> {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text("Baixando… ${(progress * 100).toInt()}% de ${megabytes(update.size)}", style = MaterialTheme.typography.bodyMedium)
            }
            else -> Button(onClick = { updater.download() }, enabled = !state.checking) {
                Text("Baixar (${megabytes(update.size)})")
            }
        }
    }
}

private fun megabytes(bytes: Long) = "${bytes / 1_000_000} MB"

/** Abre o instalador do Android, que pede a confirmação e recusa APK com outra assinatura. */
private fun install(context: Context, apk: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }.onFailure { Toast.makeText(context, "Não deu para abrir o instalador", Toast.LENGTH_LONG).show() }
}
