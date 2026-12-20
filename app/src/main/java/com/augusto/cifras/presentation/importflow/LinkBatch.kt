package com.augusto.cifras.presentation.importflow

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.augusto.cifras.importer.source.SourceRegistry
import com.augusto.cifras.importer.web.PageTextExtractor
import kotlinx.coroutines.delay

/** Tempo máximo para uma página carregar antes de desistir dela. */
private const val PAGE_TIMEOUT_MS = 30_000L

/**
 * Lê os links um por vez num navegador invisível: carrega a página do leitor do site, roda o
 * script dele e devolve o texto da cifra (ou nulo se não deu).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LinkFetcher(item: LinkItem?, onResult: (url: String, text: String?) -> Unit) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    val result by rememberUpdatedState(onResult)
    // Link sendo lido agora; respostas atrasadas de um link anterior são ignoradas.
    var current by remember { mutableStateOf<String?>(null) }

    fun finish(url: String, text: String?) {
        if (current != url) return
        current = null
        result(url, text)
    }

    LaunchedEffect(item?.match?.url, webView) {
        val wv = webView ?: return@LaunchedEffect
        val match = item?.match ?: return@LaunchedEffect
        current = match.url
        wv.tag = match
        wv.loadUrl(match.pageUrl)
        delay(PAGE_TIMEOUT_MS)
        finish(match.url, null)
    }

    AndroidView(
        modifier = Modifier.size(1.dp).alpha(0f),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        val match = view.tag as? com.augusto.cifras.importer.source.UrlMatch ?: return
                        if (current != match.url) return
                        // Tenta de novo até achar a cifra: a página pode ainda estar montando ou
                        // passando por uma verificação antirrobô que recarrega sozinha.
                        fun attempt() {
                            if (current != match.url) return
                            view.evaluateJavascript(match.source.pageScript) { raw ->
                                val text = PageTextExtractor.toImportText(raw)
                                if (text != null) finish(match.url, text) else view.postDelayed({ attempt() }, 1500)
                            }
                        }
                        view.postDelayed({ attempt() }, 800)
                    }

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val scheme = request.url.scheme.orEmpty()
                        return scheme != "http" && scheme != "https"
                    }
                }
                webView = this
            }
        },
        onRelease = { it.destroy() },
    )
}

/** Campo para colar um ou mais links, com o site reconhecido de cada um. */
@Composable
fun LinkInput(state: ImportUiState, viewModel: ImportViewModel, readClipboard: () -> String?) {
    Text(
        "Cole um ou mais links de músicas (um por linha). O app reconhece o site de cada link, " +
            "lê as cifras pela internet e mostra uma por vez para você conferir antes de salvar.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedButton(onClick = {
        val pasted = readClipboard().orEmpty().trim()
        if (pasted.isNotEmpty()) viewModel.onUrlChange(listOf(state.url.trim(), pasted).filter { it.isNotEmpty() }.joinToString("\n"))
    }) {
        Icon(Icons.Filled.ContentPaste, contentDescription = null)
        Text("Colar da área de transferência", modifier = Modifier.padding(start = 6.dp))
    }
    OutlinedTextField(
        value = state.url,
        onValueChange = viewModel::onUrlChange,
        label = { Text("Links das músicas") },
        placeholder = { Text("https://www.cifraclub.com.br/artista/musica/") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
        minLines = 4,
    )
    val matches = SourceRegistry.findUrls(state.url).mapNotNull(SourceRegistry::match)
    if (state.url.isNotBlank() && matches.isEmpty()) Text("Nenhum link encontrado. Confira se começa com https://")
    matches.forEach { m ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(m.source.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Text(
                m.draft.title.ifBlank { m.url },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    Button(onClick = viewModel::startBatch, enabled = matches.isNotEmpty()) {
        Icon(Icons.Filled.Download, contentDescription = null)
        Text(
            if (matches.size == 1) "Importar música" else "Importar ${matches.size} músicas",
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

/** Lista dos links com a situação de cada um: lendo, lido, salvo, pulado ou com erro. */
@Composable
fun BatchStatus(state: ImportUiState, onFinish: () -> Unit) {
    Column(
        Modifier.widthIn(max = 1000.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val read = state.links.count { it.status != LinkStatus.WAITING }
        if (!state.batchDone) {
            Text("Lendo $read de ${state.links.size} links…", style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(progress = { read.toFloat() / state.links.size }, modifier = Modifier.fillMaxWidth())
        } else {
            val saved = state.links.count { it.status == LinkStatus.SAVED }
            Text(
                if (saved == 1) "1 música salva" else "$saved músicas salvas",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        state.links.forEach { item ->
            val (icon, label) = when (item.status) {
                LinkStatus.WAITING -> Icons.Filled.HourglassEmpty to "Aguardando"
                LinkStatus.READY -> Icons.Filled.CheckCircle to "Lida"
                LinkStatus.SAVED -> Icons.Filled.CheckCircle to "Salva"
                LinkStatus.SKIPPED -> Icons.Filled.Remove to "Pulada"
                LinkStatus.DUPLICATE -> Icons.Filled.Remove to "Já estava na biblioteca, não salva"
                LinkStatus.FAILED -> Icons.Filled.ErrorOutline to "Não encontrei a cifra nessa página"
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    icon, contentDescription = null,
                    tint = if (item.status == LinkStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
                Column(Modifier.weight(1f)) {
                    val name = item.draft?.title?.ifBlank { null } ?: item.match.draft.title.ifBlank { item.match.url }
                    Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${item.match.source.name} · $label",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (state.batchDone) Button(onClick = onFinish) { Text("Concluir") }
    }
}
