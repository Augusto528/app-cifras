package com.augusto.cifras.presentation.viewer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.augusto.cifras.domain.music.AccidentalPreference
import com.augusto.cifras.domain.music.Transposer

/** Uma opção do seletor: o tom exibido e quantos semitons isso representa (de -5 a +6). */
internal data class KeyOption(val label: String, val steps: Int, val pitch: Int)

/** Os 12 tons possíveis a partir do tom de referência, em ordem cromática a partir de Dó. */
internal fun keyOptions(baseKey: String?, preference: AccidentalPreference): List<KeyOption> {
    val base = Transposer.parseKey(baseKey)
    return (0 until 12).map { s ->
        val steps = Transposer.normalizeSteps(s)
        val label = Transposer.transposeKey(baseKey, s, preference)
            ?: if (steps == 0) "Original" else if (steps > 0) "+$steps" else "$steps"
        val pitch = if (base != null) Math.floorMod(base.first.semitone + s, 12) else s
        KeyOption(label, steps, pitch)
    }.let { list -> if (base != null) list.sortedBy { it.pitch } else list.sortedBy { it.steps } }
}

/** Escolha direta do tom, sem passar meio tom por meio tom. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyPickerDialog(
    baseKey: String?,
    currentSteps: Int,
    preference: AccidentalPreference,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    /** Tocando num repertório: o tom escolhido vale só para ele. */
    setlistNote: String? = null,
    onUseSongKey: (() -> Unit)? = null,
) {
    val options = keyOptions(baseKey, preference)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escolher tom") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    options.forEach { o ->
                        FilterChip(
                            selected = o.steps == currentSteps,
                            onClick = { onPick(o.steps) },
                            label = {
                                Text(
                                    o.label,
                                    fontWeight = if (o.steps == 0) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.widthIn(min = 36.dp),
                                )
                            },
                        )
                    }
                }
                setlistNote?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                onUseSongKey?.let { use ->
                    TextButton(onClick = use) { Text("Usar o tom e o capo salvos na música") }
                }
                if (baseKey != null) {
                    Text(
                        "Tom original: $baseKey (em negrito)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(0) }, enabled = currentSteps != 0) { Text("Voltar ao original") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
