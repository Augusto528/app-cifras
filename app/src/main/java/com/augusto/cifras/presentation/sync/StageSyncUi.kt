package com.augusto.cifras.presentation.sync

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.augusto.cifras.appContainer
import com.augusto.cifras.data.sync.StageSync
import com.augusto.cifras.data.sync.SyncRole
import com.augusto.cifras.domain.export.ExportLayout
import com.augusto.cifras.domain.music.TextNormalizer
import com.augusto.cifras.presentation.components.ChordSheet
import com.augusto.cifras.presentation.viewer.KeepScreenOn

/**
 * Liga o palco sincronizado: conduzir (os outros seguem este aparelho) ou seguir outro.
 * Sem [onFollow] (dentro de uma música), só a opção de conduzir aparece.
 */
@Composable
fun StageSyncDialog(onFollow: (() -> Unit)?, onDismiss: () -> Unit) {
    val sync = LocalContext.current.appContainer.stageSync
    val role by sync.role.collectAsState()
    val followers by sync.followers.collectAsState()
    val address by sync.address.collectAsState()
    val status by sync.status.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Wifi, contentDescription = null) },
        title = { Text("Palco sincronizado") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (role) {
                    SyncRole.LEADING -> {
                        Text(
                            "Este aparelho está conduzindo. Tudo o que você abrir (música, tom, rolagem, página da partitura) " +
                                "aparece nos aparelhos que seguem.",
                        )
                        Text(if (followers == 1) "1 aparelho seguindo." else "$followers aparelhos seguindo.", fontWeight = FontWeight.SemiBold)
                        address?.let { Text("Se o outro aparelho não achar este sozinho, digite lá: $it") }
                    }
                    SyncRole.FOLLOWING -> Text("Este aparelho está seguindo outro.")
                    SyncRole.IDLE -> {
                        Text(
                            "Os aparelhos precisam estar na mesma rede Wi-Fi (não precisa de internet). Um conduz e os outros " +
                                "acompanham a música, o tom e a rolagem. A cifra vai inteira, então quem segue não precisa tê-la salva.",
                        )
                        Button(onClick = { sync.startLeading() }, modifier = Modifier.fillMaxWidth()) { Text("Conduzir com este aparelho") }
                        if (onFollow != null) {
                            OutlinedButton(onClick = onFollow, modifier = Modifier.fillMaxWidth()) { Text("Seguir outro aparelho") }
                        }
                    }
                }
                status?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            when (role) {
                SyncRole.IDLE -> TextButton(onClick = onDismiss) { Text("Fechar") }
                SyncRole.FOLLOWING -> Row {
                    if (onFollow != null) TextButton(onClick = onFollow) { Text("Abrir") }
                    TextButton(onClick = { sync.stop() }) { Text("Parar") }
                }
                SyncRole.LEADING -> TextButton(onClick = onDismiss) { Text("OK") }
            }
        },
        dismissButton = if (role == SyncRole.LEADING) ({ TextButton(onClick = { sync.stop() }) { Text("Parar de conduzir") } }) else null,
    )
}

/** Tela de quem segue: mostra o que o aparelho que conduz está mostrando. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowStageScreen(onBack: () -> Unit) {
    val container = LocalContext.current.appContainer
    val sync = container.stageSync
    val role by sync.role.collectAsState()
    val message by sync.received.collectAsState()
    val status by sync.status.collectAsState()
    val settings by container.settingsRepository.settings.collectAsState(initial = null)
    var lyricsOnly by rememberSaveable { mutableStateOf(false) }
    val leave = { sync.stop(); onBack() }
    BackHandler(onBack = leave)
    KeepScreenOn(enabled = true)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(message?.let { it.title.ifBlank { it.scoreTitle } } ?: "Seguir o palco", fontWeight = FontWeight.SemiBold)
                        val sub = listOfNotNull(message?.artist?.ifBlank { null }, message?.key?.let { "Tom $it" }, message?.info, message?.position)
                        if (sub.isNotEmpty()) Text(sub.joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Parar de seguir") } },
                actions = {
                    if (role == SyncRole.FOLLOWING) IconButton(onClick = { lyricsOnly = !lyricsOnly }) {
                        Icon(
                            Icons.Filled.Lyrics,
                            contentDescription = if (lyricsOnly) "Mostrar acordes" else "Só a letra",
                            tint = if (lyricsOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (role != SyncRole.FOLLOWING) {
                LeaderPicker(sync)
                return@Box
            }
            val msg = message
            when {
                msg == null -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(status ?: "Esperando o aparelho que conduz abrir uma música…", modifier = Modifier.padding(16.dp), textAlign = TextAlign.Center)
                }
                msg.content != null -> {
                    val scroll = rememberScrollState()
                    // Acompanha a rolagem de quem conduz.
                    LaunchedEffect(msg.scroll, scroll.maxValue) {
                        scroll.animateScrollTo((msg.scroll * scroll.maxValue).toInt())
                    }
                    val content = remember(msg.content, lyricsOnly) { if (lyricsOnly) ExportLayout.lyricsContent(msg.content) else msg.content }
                    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 32.dp, vertical = 16.dp)) {
                        ChordSheet(content = content, fontSize = settings?.sheetFontSize ?: 18f, modifier = Modifier.padding(bottom = 320.dp))
                    }
                }
                else -> ScorePage(msg.scoreTitle.orEmpty(), msg.page ?: 0)
            }
            status?.let {
                if (msg != null) Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
            }
        }
    }
}

@Composable
private fun LeaderPicker(sync: StageSync) {
    val leaders by sync.leaders.collectAsState()
    val status by sync.status.collectAsState()
    var manual by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { sync.startDiscovery() }
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Aparelhos conduzindo nesta rede", style = MaterialTheme.typography.titleMedium)
        if (leaders.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.padding(end = 12.dp))
                Text("Procurando… No outro aparelho, toque no ícone de Wi-Fi da tela inicial e em \"Conduzir\".")
            }
        }
        leaders.forEach { leader ->
            Button(onClick = { sync.follow(leader) }, modifier = Modifier.fillMaxWidth()) { Text(leader.name) }
        }
        Text("Ou digite o endereço que aparece no aparelho que conduz:", modifier = Modifier.padding(top = 16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = manual,
                onValueChange = { manual = it.filter { c -> c.isDigit() || c == '.' || c == ':' }.take(21) },
                placeholder = { Text("192.168.0.12:41234") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            val parsed = StageSync.parseAddress(manual)
            Button(onClick = { parsed?.let { (h, p) -> sync.follow(h, p) } }, enabled = parsed != null) { Text("Seguir") }
        }
        status?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

/** Página da partitura de quem conduz, se este aparelho tiver uma partitura com o mesmo título. */
@Composable
private fun ScorePage(title: String, page: Int) {
    val repo = LocalContext.current.appContainer.scoreRepository
    val scores by repo.observeAll().collectAsState(initial = emptyList())
    val score = remember(scores, title) { scores.firstOrNull { TextNormalizer.normalize(it.title) == TextNormalizer.normalize(title) } }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (score == null) {
            Text(
                "Partitura \"$title\", página ${page + 1}.\nEla não está neste aparelho; importe o mesmo PDF com o mesmo nome para ver a página aqui.",
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(32.dp),
            )
            return@BoxWithConstraints
        }
        val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        val bitmap by produceState<android.graphics.Bitmap?>(null, score.id, page, widthPx) {
            value = repo.renderPage(score, page.coerceIn(0, (score.pageCount - 1).coerceAtLeast(0)), widthPx)
        }
        bitmap?.let { Image(it.asImageBitmap(), contentDescription = "Página ${page + 1}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
            ?: CircularProgressIndicator()
    }
}
