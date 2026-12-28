package com.augusto.cifras.presentation.importflow

import com.augusto.cifras.presentation.components.isNarrow
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.augusto.cifras.importer.source.CifraClubImport
import com.augusto.cifras.importer.source.SourceRegistry
import com.augusto.cifras.importer.web.PageTextExtractor

const val CIFRA_CLUB_HOME = "https://www.cifraclub.com.br/"

/**
 * Navegador simples dentro do app. O usuário navega no site normalmente; só quando ele toca
 * em "Importar esta cifra" o app lê o texto da página que está aberta, como se ele tivesse
 * selecionado e copiado. Nada é baixado em segundo plano.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebImportScreen(
    startUrl: String,
    onClose: () -> Unit,
    onImported: (String) -> Unit,
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var title by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    // Importação pedida numa página de música: espera a versão para impressão carregar.
    var importOnLoad by remember { mutableStateOf(false) }

    fun extract(wv: WebView) {
        reading = true
        val script = wv.url?.let(SourceRegistry::match)?.source?.pageScript ?: PageTextExtractor.SCRIPT
        wv.evaluateJavascript(script) { raw ->
            reading = false
            val text = PageTextExtractor.toImportText(raw)
            if (text == null) {
                Toast.makeText(context, "Abra a página de uma música para importar.", Toast.LENGTH_LONG).show()
            } else {
                onImported(text)
            }
        }
    }

    val narrow = isNarrow()
    BackHandler(enabled = canGoBack) { webView?.goBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // No celular, o botão de importar ocupa o lugar do título.
                    if (!narrow) Text(title.ifBlank { "Cifra Club" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = { if (canGoBack) webView?.goBack() else onClose() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    Button(
                        enabled = !loading && !reading,
                        onClick = {
                            val wv = webView ?: return@Button
                            // No Cifra Club, a versão para impressão traz a cifra inteira, sem
                            // anúncios e sem as quebras de linha da tela estreita.
                            val printUrl = CifraClubImport.printUrlFor(wv.url)
                            if (printUrl != null) {
                                importOnLoad = true
                                reading = true
                                wv.loadUrl(printUrl)
                            } else {
                                extract(wv)
                            }
                        },
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Text("Importar esta cifra", modifier = Modifier.padding(start = 6.dp))
                    }
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Fechar") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                "Abra a música desejada e toque em \"Importar esta cifra\".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                loading = true
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                                if (importOnLoad) {
                                    importOnLoad = false
                                    // Dá um instante para a página terminar de montar a cifra.
                                    view.postDelayed({ extract(view) }, 400)
                                }
                                title = view.title.orEmpty()
                                canGoBack = view.canGoBack()
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                canGoBack = view.canGoBack()
                            }

                            // Links para outros apps (intent://, market://) não abrem aqui.
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val scheme = request.url.scheme.orEmpty()
                                return scheme != "http" && scheme != "https"
                            }
                        }
                        loadUrl(startUrl)
                        webView = this
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}
