package com.augusto.cifras.presentation.chords

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.augusto.cifras.domain.music.GuitarString
import com.augusto.cifras.domain.music.Pitch
import com.augusto.cifras.domain.music.Tuning
import com.augusto.cifras.presentation.viewer.KeepScreenOn
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** Diferença, em centésimos de semitom, que o ouvido já aceita como afinada. */
private const val IN_TUNE = 5f

/** Afinador pelo microfone: mostra a nota tocada e para que lado falta afinar. */
@Composable
fun TunerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var allowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    var hz by remember { mutableStateOf<Float?>(null) }
    var failed by remember { mutableStateOf(false) }
    var string by remember { mutableStateOf<GuitarString?>(null) }
    KeepScreenOn(enabled = true)
    LaunchedEffect(allowed) { if (allowed) listen().collect { heard -> if (heard == null) failed = true else hz = heard.takeIf { it > 0f } } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Afinador") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!allowed) {
                    Text("O afinador escuta o instrumento pelo microfone. Nada é gravado.")
                    Button(onClick = { ask.launch(Manifest.permission.RECORD_AUDIO) }) { Text("Permitir o microfone") }
                } else if (failed) {
                    Text("Não foi possível usar o microfone. Feche outros apps que estejam gravando e abra o afinador de novo.")
                } else {
                    TunerGauge(hz?.let { Pitch.tuning(it, string) }, string, onString = { string = it })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TunerGauge(tuning: Tuning?, string: GuitarString?, onString: (GuitarString?) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val good = tuning != null && abs(tuning.cents) <= IN_TUNE
    Text(
        tuning?.note ?: "–",
        style = MaterialTheme.typography.displayLarge,
        fontWeight = FontWeight.Bold,
        color = if (good) scheme.primary else scheme.onSurface,
    )
    val needle by animateFloatAsState((tuning?.cents ?: 0f).coerceIn(-50f, 50f) / 50f, label = "agulha")
    Canvas(Modifier.fillMaxWidth().height(48.dp)) {
        val middle = size.width / 2
        val y = size.height / 2
        drawLine(scheme.outlineVariant, Offset(0f, y), Offset(size.width, y), 4.dp.toPx(), StrokeCap.Round)
        drawLine(scheme.outline, Offset(middle, y - 16.dp.toPx()), Offset(middle, y + 16.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
        if (tuning != null) drawCircle(if (good) scheme.primary else scheme.error, 10.dp.toPx(), Offset(middle + needle * (middle - 12.dp.toPx()), y))
    }
    Text(
        when {
            tuning == null -> "Toque uma corda."
            good -> "Afinada"
            tuning.cents < 0 -> "Grave demais: aperte a corda"
            else -> "Aguda demais: afrouxe a corda"
        },
        style = MaterialTheme.typography.titleMedium,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        FilterChip(string == null, { onString(null) }, { Text("Qualquer nota") })
        GuitarString.entries.forEach { s -> FilterChip(string == s, { onString(s) }, { Text(s.label) }) }
    }
}

/** Altura do que o microfone escuta, várias vezes por segundo; 0 = sem nota, nulo = microfone indisponível. */
@SuppressLint("MissingPermission")
private fun listen(): Flow<Float?> = flow {
    val rate = 44_100
    val bytes = maxOf(AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), Pitch.WINDOW * 4)
    val mic = runCatching {
        // Esta fonte vem com menos tratamento de voz, que atrapalha as notas longas.
        AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bytes)
    }.getOrNull()
    if (mic?.state != AudioRecord.STATE_INITIALIZED) {
        mic?.release()
        emit(null)
        return@flow
    }
    try {
        mic.startRecording()
        val hop = ShortArray(Pitch.WINDOW / 2)
        val window = FloatArray(Pitch.WINDOW)
        val last = ArrayDeque<Float>()
        var silent = 0
        while (true) {
            var got = 0
            while (got < hop.size) {
                val n = mic.read(hop, got, hop.size - got)
                if (n <= 0) { emit(null); return@flow }
                got += n
            }
            window.copyInto(window, 0, hop.size)
            for (i in hop.indices) window[hop.size + i] = hop[i] / 32768f
            val hz = Pitch.detect(window, rate)
            if (hz == null) {
                // A nota some da tela só depois de um tempinho em silêncio.
                if (++silent == SILENT_HOPS) { last.clear(); emit(0f) }
                continue
            }
            silent = 0
            last.addLast(hz)
            if (last.size > 5) last.removeFirst()
            // A do meio das últimas medidas: um erro isolado não mexe a agulha.
            emit(last.sorted()[last.size / 2])
        }
    } finally {
        runCatching { mic.stop() }
        mic.release()
    }
}.flowOn(Dispatchers.Default)

private const val SILENT_HOPS = 30
