package com.augusto.cifras.presentation.viewer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.appContainer
import com.augusto.cifras.data.audio.Memo
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

/**
 * Painel de ensaio, acima dos controles da música: o áudio escolhido no aparelho (com repetição
 * de um trecho A–B e velocidade) e as gravações de trechos cantados ou tocados.
 */
@Composable
fun RehearsalPanel(songId: String, audioUri: String?, onAudioChange: (String?) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            // Guarda a permissão para o áudio continuar abrindo depois de reiniciar o tablet.
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onAudioChange(uri.toString())
        }
    }
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ensaio", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Fechar o ensaio") }
        }
        if (audioUri == null) {
            OutlinedButton(onClick = { pick.launch(arrayOf("audio/*")) }) {
                Icon(Icons.Filled.AudioFile, contentDescription = null)
                Text("Escolher o áudio da música (MP3)", modifier = Modifier.padding(start = 6.dp))
            }
        } else {
            AudioPlayer(audioUri, onChange = { pick.launch(arrayOf("audio/*")) }, onRemove = { onAudioChange(null) })
        }
        HorizontalDivider()
        MemoRecorder(songId)
    }
}

/** Toca o áudio com repetição A–B e velocidade de 50% a 100%. */
@Composable
private fun AudioPlayer(uri: String, onChange: () -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(0) }
    var loopA by remember(uri) { mutableStateOf<Int?>(null) }
    var loopB by remember(uri) { mutableStateOf<Int?>(null) }
    var speed by remember { mutableFloatStateOf(1f) }
    var error by remember(uri) { mutableStateOf(false) }
    DisposableEffect(uri) {
        val p = runCatching { MediaPlayer.create(context, Uri.parse(uri)) }.getOrNull()
        player = p
        error = p == null
        duration = p?.duration ?: 0
        p?.setOnCompletionListener { playing = false }
        onDispose { p?.release(); player = null; playing = false }
    }
    // Posição na tela e volta ao ponto A ao passar do B.
    LaunchedEffect(playing, player) {
        val p = player ?: return@LaunchedEffect
        while (playing) {
            position = runCatching { p.currentPosition }.getOrDefault(position)
            val a = loopA
            val b = loopB
            if (a != null && b != null && b > a && position >= b) p.seekTo(a)
            delay(100)
        }
    }
    val p = player
    if (error || p == null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Não consegui abrir o áudio. Ele pode ter sido apagado ou movido.", color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
            TextButton(onClick = onChange) { Text("Escolher outro") }
            TextButton(onClick = onRemove) { Text("Remover") }
        }
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {
            if (playing) { p.pause(); playing = false }
            else {
                runCatching { p.playbackParams = p.playbackParams.setSpeed(speed) }
                p.start(); playing = true
            }
        }) { Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = if (playing) "Pausar" else "Tocar") }
        Text(clock(position), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(48.dp))
        Slider(
            value = position.toFloat(),
            onValueChange = { position = it.toInt(); p.seekTo(it.toInt()) },
            valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
            modifier = Modifier.weight(1f),
        )
        Text(clock(duration), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
    }
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Toque em A e B nos pontos do trecho; tocando de novo, o ponto é apagado.
        FilterChip(selected = loopA != null, onClick = { loopA = if (loopA == null) position else null }, label = { Text(loopA?.let { "A ${clock(it)}" } ?: "Marcar A") })
        FilterChip(selected = loopB != null, onClick = { loopB = if (loopB == null) position else null }, label = { Text(loopB?.let { "B ${clock(it)}" } ?: "Marcar B") })
        val a = loopA
        val b = loopB
        if (a != null && b != null && b <= a) Text("B precisa vir depois de A", color = MaterialTheme.colorScheme.error)
        listOf(0.5f, 0.75f, 1f).forEach { v ->
            FilterChip(
                selected = speed == v,
                onClick = {
                    speed = v
                    if (playing) runCatching { p.playbackParams = p.playbackParams.setSpeed(v) }
                },
                label = { Text("${(v * 100).toInt()}%") },
            )
        }
        TextButton(onClick = onChange) { Text("Trocar áudio") }
        TextButton(onClick = onRemove) { Text("Remover") }
    }
}

/** Grava um trecho (cantado ou tocado) e lista as gravações para ouvir de volta. */
@Composable
private fun MemoRecorder(songId: String) {
    val context = LocalContext.current
    val store = context.appContainer.memos
    // Gravações que chegam de outro aparelho com a tela aberta aparecem na hora.
    val arrivals by context.appContainer.driveSync.arrivals.collectAsStateWithLifecycle()
    var memos by remember(songId, arrivals) { mutableStateOf(store.list(songId)) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingSince by remember { mutableStateOf<Long?>(null) }
    var playingMemo by remember { mutableStateOf<Memo?>(null) }
    var memoPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    fun stopRecording() {
        recorder?.let { r -> runCatching { r.stop() }; r.release() }
        recorder = null
        recordingSince = null
        memos = store.list(songId)
    }
    fun startRecording() {
        val file = store.newFile(songId)
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        val ok = runCatching {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
        }.isSuccess
        if (ok) {
            recorder = r
            recordingSince = System.currentTimeMillis()
        } else {
            r.release()
            file.delete()
            Toast.makeText(context, "Não foi possível gravar", Toast.LENGTH_SHORT).show()
        }
    }
    fun stopMemo() {
        memoPlayer?.release()
        memoPlayer = null
        playingMemo = null
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else Toast.makeText(context, "Sem acesso ao microfone, não dá para gravar", Toast.LENGTH_LONG).show()
    }
    DisposableEffect(songId) {
        onDispose {
            recorder?.let { r -> runCatching { r.stop() }; r.release() }
            memoPlayer?.release()
        }
    }
    LaunchedEffect(recordingSince) {
        while (recordingSince != null) { now = System.currentTimeMillis(); delay(250) }
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val since = recordingSince
        if (since == null) {
            OutlinedButton(onClick = {
                stopMemo()
                val has = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (has) startRecording() else askMic.launch(Manifest.permission.RECORD_AUDIO)
            }) {
                Icon(Icons.Filled.FiberManualRecord, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text("Gravar um trecho", modifier = Modifier.padding(start = 6.dp))
            }
            Text(
                if (memos.isEmpty()) "Cante ou toque um pedaço para lembrar depois." else "Gravações desta música:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            OutlinedButton(onClick = ::stopRecording) {
                Icon(Icons.Filled.Stop, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text("Parar · ${clock((now - since).toInt())}", modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        memos.forEach { memo ->
            val isPlaying = playingMemo == memo
            Row(
                Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    if (isPlaying) stopMemo() else {
                        stopMemo()
                        val mp = runCatching { MediaPlayer.create(context, Uri.fromFile(memo.file)) }.getOrNull()
                        if (mp != null) {
                            mp.setOnCompletionListener { stopMemo() }
                            mp.start()
                            memoPlayer = mp
                            playingMemo = memo
                        }
                    }
                }) { Icon(if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = if (isPlaying) "Parar" else "Ouvir") }
                Text(dateFormat.format(Date(memo.createdAt)), style = MaterialTheme.typography.labelLarge)
                IconButton(onClick = {
                    if (isPlaying) stopMemo()
                    store.delete(memo)
                    memos = store.list(songId)
                }) { Icon(Icons.Filled.Delete, contentDescription = "Apagar gravação") }
            }
        }
    }
}

private fun clock(ms: Int): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
