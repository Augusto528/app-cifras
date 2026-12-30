package com.augusto.cifras.presentation.library

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.augusto.cifras.appContainer
import com.augusto.cifras.domain.music.Transposer
import com.augusto.cifras.presentation.components.ChordSheet

/** O que está na prévia: "song:<id>" ou "score:<id>". */
fun songPreview(id: String) = "song:$id"
fun scorePreview(id: String) = "score:$id"

/**
 * Biblioteca com a tela deitada: a lista ocupa tudo até tocar numa cifra ou partitura; aí a
 * prévia aparece à direita (cifra no tom salvo, partitura com as páginas). "Abrir" leva para a
 * tela completa. A lista fica sempre no mesmo lugar, para não perder a rolagem.
 */
@Composable
fun LibrarySplit(
    preview: String?,
    onOpenSong: (String) -> Unit,
    onOpenScore: (String) -> Unit,
    onClose: () -> Unit,
    list: @Composable (Modifier) -> Unit,
) {
    Row(Modifier.fillMaxSize()) {
        list(Modifier.weight(if (preview == null) 1f else 0.46f).fillMaxHeight())
        if (preview != null) {
            VerticalDivider()
            Box(Modifier.weight(0.54f).fillMaxHeight()) {
                when {
                    preview.startsWith("song:") -> SongPreview(preview.removePrefix("song:"), onOpenSong, onClose)
                    preview.startsWith("score:") -> ScorePreview(preview.removePrefix("score:"), onOpenScore, onClose)
                }
            }
        }
    }
}

@Composable
private fun ScorePreview(id: String, onOpen: (String) -> Unit, onClose: () -> Unit) {
    val container = LocalContext.current.appContainer
    val flow = remember(id) { container.scoreRepository.observe(id) }
    LaunchedEffect(flow) { flow.collect { if (it == null) onClose() } } // Excluída com a prévia aberta.
    val score by flow.collectAsState(initial = null)
    val s = score ?: return
    Column(Modifier.fillMaxSize()) {
        PreviewHeader(
            title = s.title,
            subtitle = listOfNotNull(
                s.artist.ifBlank { null },
                if (s.pageCount == 1) "1 página" else "${s.pageCount} páginas",
            ).joinToString(" · "),
            onOpen = { onOpen(s.id) },
            onClose = onClose,
        )
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val widthPx = with(LocalDensity.current) { (maxWidth - 32.dp).roundToPx() }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(s.pageCount.coerceAtLeast(1)) { page ->
                    val bitmap by produceState<android.graphics.Bitmap?>(null, s.id, s.updatedAt, page, widthPx) {
                        value = container.scoreRepository.renderPage(s, page, widthPx)
                    }
                    val bmp = bitmap
                    if (bmp == null) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(0.707f)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        )
                    } else {
                        Image(
                            bmp.asImageBitmap(),
                            contentDescription = "Página ${page + 1}",
                            modifier = Modifier.fillMaxWidth().aspectRatio(bmp.width / bmp.height.toFloat()),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewHeader(title: String, subtitle: String, onOpen: () -> Unit, onClose: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Button(onClick = onOpen) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                Text("Abrir", modifier = Modifier.padding(start = 6.dp))
            }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Fechar a prévia") }
        }
    }
}

@Composable
private fun SongPreview(id: String, onOpen: (String) -> Unit, onClose: () -> Unit) {
    val container = LocalContext.current.appContainer
    val flow = remember(id) { container.songRepository.observeSong(id) }
    LaunchedEffect(flow) { flow.collect { if (it == null) onClose() } } // Excluída com a prévia aberta.
    val song by flow.collectAsState(initial = null)
    val settings by container.settingsRepository.settings.collectAsState(initial = null)
    val s = song ?: return
    val pref = settings?.accidentalPreference ?: com.augusto.cifras.domain.music.AccidentalPreference.AUTO
    val content = remember(s, pref) {
        val shown = Transposer.normalizeSteps(s.transposeSteps + s.capo - s.effectivePlayCapo)
        Transposer.transposeContent(s.content, shown, Transposer.preferFlatsFor(s.originalKey, shown, pref))
    }
    Column(Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val key = Transposer.transposeKey(s.originalKey, s.transposeSteps, pref) ?: s.originalKey
                    Text(
                        listOfNotNull(s.artist.ifBlank { null }, key?.let { "Tom $it" }, s.effectivePlayCapo.takeIf { it > 0 }?.let { "capo $it" })
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Button(onClick = { onOpen(s.id) }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                    Text("Abrir", modifier = Modifier.padding(start = 6.dp))
                }
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Fechar a prévia") }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            ChordSheet(content = content, fontSize = ((settings?.sheetFontSize ?: 18f) * 0.85f).coerceAtLeast(12f))
        }
    }
}
