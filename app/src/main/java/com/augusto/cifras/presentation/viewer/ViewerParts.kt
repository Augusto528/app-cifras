package com.augusto.cifras.presentation.viewer

import androidx.compose.material3.Button
import android.media.AudioManager
import android.media.ToneGenerator
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.augusto.cifras.domain.music.formatDuration
import com.augusto.cifras.domain.music.parseDuration
import kotlinx.coroutines.delay

/**
 * Botão compacto da barra da cifra: ícone ou valor curto. Segurar o toque mostra o que ele faz.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BarButton(
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val fg = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .heightIn(min = 44.dp)
            .widthIn(min = 44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (highlighted) MaterialTheme.colorScheme.primary else Color.Transparent)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                enabled = enabled,
                onClickLabel = hint,
                onClick = onClick,
                onLongClick = { Toast.makeText(context, hint, Toast.LENGTH_SHORT).show() },
            )
            .semantics { contentDescription = hint }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) fg else fg.copy(alpha = 0.38f)) {
            content()
        }
    }
}

/** Valor curto em negrito para os botões da barra. */
@Composable
fun BarValue(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
}

/** Escolha do capotraste usado para tocar, de 0 a 12. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CapoDialog(
    current: Int,
    writtenCapo: Int,
    realKey: String?,
    shapeKeyFor: (Int) -> String?,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    setlistNote: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Capotraste") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Os acordes viram as formas que você toca com o capo; o tom real não muda.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                setlistNote?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0..12).forEach { n ->
                        FilterChip(
                            selected = n == current,
                            onClick = { onPick(n) },
                            label = {
                                val shape = if (n > 0) shapeKeyFor(n)?.let { " · $it" }.orEmpty() else ""
                                Text(if (n == 0) "Sem capo" else "${n}ª$shape")
                            },
                        )
                    }
                }
                val info = buildList {
                    realKey?.let { add("Tom real: $it") }
                    if (writtenCapo > 0) add("A cifra foi escrita com capo na ${writtenCapo}ª casa")
                }
                if (info.isNotEmpty()) {
                    Text(
                        info.joinToString(". ") + ".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

/** Andamento da música, com "toque no ritmo" para descobrir o BPM. */
@Composable
fun BpmDialog(current: Int?, onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current?.toString().orEmpty()) }
    val taps = remember { mutableStateListOf<Long>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Andamento (BPM)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(3) },
                    label = { Text("Batidas por minuto") },
                    supportingText = { Text("De 20 a 300") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (taps.isNotEmpty() && now - taps.last() > 2_500) taps.clear()
                        taps += now
                        if (taps.size > 8) taps.removeAt(0)
                        if (taps.size >= 2) {
                            val avg = (taps.last() - taps.first()).toDouble() / (taps.size - 1)
                            text = (60_000 / avg).toInt().coerceIn(20, 300).toString()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Toque no ritmo") }
            }
        },
        confirmButton = {
            val bpm = text.toIntOrNull()?.takeIf { it in 20..300 }
            Button(onClick = { onSave(bpm) }, enabled = bpm != null || text.isEmpty()) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = { onSave(null) }) { Text("Remover") }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        },
    )
}

/** Duração da música: com ela, a rolagem automática chega ao fim nesse tempo. */
@Composable
fun DurationDialog(current: Int?, onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current?.let(::formatDuration).orEmpty()) }
    val parsed = parseDuration(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Duração da música") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "A rolagem automática calcula a velocidade para chegar ao fim nesse tempo.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() || it == ':' }.take(6) },
                    label = { Text("Minutos:segundos") },
                    placeholder = { Text("3:30") },
                    isError = text.isNotBlank() && parsed == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(parsed) }, enabled = parsed != null) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = { onSave(null) }) { Text("Usar velocidade") }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        },
    )
}

/**
 * Metrônomo: conta as batidas enquanto [running]; [beat] muda a cada batida (para o pulso
 * visual). Com [sound], toca um clique curto, mais forte no primeiro tempo de cada 4.
 */
@Composable
fun rememberMetronomeBeat(running: Boolean, bpm: Int?, sound: Boolean): Int {
    var beat by remember { mutableIntStateOf(0) }
    val withSound by rememberUpdatedState(sound)
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 70) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tone?.release() } }
    LaunchedEffect(running, bpm) {
        if (!running || bpm == null || bpm <= 0) return@LaunchedEffect
        beat = 0 // Ligar de novo começa pelo tempo forte.
        val interval = 60_000L / bpm
        var next = System.currentTimeMillis()
        while (true) {
            beat++
            if (withSound) {
                tone?.startTone(
                    if (beat % 4 == 1) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP,
                    40,
                )
            }
            next += interval
            delay((next - System.currentTimeMillis()).coerceAtLeast(1))
        }
    }
    return beat
}
