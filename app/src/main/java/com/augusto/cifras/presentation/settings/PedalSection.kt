package com.augusto.cifras.presentation.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.augusto.cifras.settings.PedalAction
import com.augusto.cifras.settings.PedalConfig
import com.augusto.cifras.settings.SettingsRepository
import kotlinx.coroutines.launch

/**
 * Configurações do pedal: o que cada botão faz, segurar para trocar de música, quanto a cifra
 * rola por página, meia página nas partituras, proteção contra toque duplo e um teste.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PedalSection(pedal: PedalConfig, repo: SettingsRepository) {
    val scope = rememberCoroutineScope()
    var learning by remember { mutableStateOf<PedalAction?>(null) }
    var testing by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            "Pedais Bluetooth funcionam como um teclado. Conecte o pedal nas configurações de Bluetooth " +
                "do tablet e ajuste aqui o que cada botão faz na cifra e na partitura.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Botões", style = MaterialTheme.typography.titleSmall)
            val actions = PedalAction.entries.filter { it != PedalAction.NONE }
            actions.forEach { action ->
                val keys = pedal.keys.filterValues { it == action }.keys.sorted()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(action.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    OutlinedButton(onClick = { learning = action }) { Text("Ensinar botão") }
                }
                if (keys.isEmpty()) {
                    Text("Nenhum botão", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        keys.forEach { code ->
                            FilterChip(
                                selected = true,
                                onClick = { scope.launch { repo.setPedalKeys(pedal.keys - code) } },
                                label = { Text(PedalConfig.keyName(code)) },
                                trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Tirar") },
                            )
                        }
                    }
                }
            }
            TextButton(onClick = { scope.launch { repo.setPedalKeys(PedalConfig.DEFAULT_KEYS) } }) {
                Text("Voltar aos botões padrão")
            }
        }

        SwitchRow(
            "Segurar para trocar de música",
            "Toque curto vira a página; segurar o botão passa para a próxima música (ou volta para a anterior).",
            pedal.holdChangesSong,
        ) { scope.launch { repo.setPedalHold(it) } }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Quanto a cifra anda a cada página", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PedalConfig.TURN_PERCENTS.forEach { p ->
                    FilterChip(
                        selected = pedal.turnPercent == p,
                        onClick = { scope.launch { repo.setPedalTurnPercent(p) } },
                        label = { Text(if (p == 100) "Tela inteira" else "$p% da tela") },
                    )
                }
            }
            Text(
                "Menos que a tela inteira deixa as últimas linhas visíveis no alto, para não se perder.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SwitchRow(
            "Meia página nas partituras",
            "Ao virar, a metade de cima já mostra o começo da próxima página enquanto você termina a de baixo. " +
                "Vale para o pedal, os toques nas laterais e o gesto.",
            pedal.scoreHalfTurn,
        ) { scope.launch { repo.setScoreHalfTurn(it) } }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Proteção contra toque duplo", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PedalConfig.DEBOUNCES.forEach { ms ->
                    FilterChip(
                        selected = pedal.debounceMs == ms,
                        onClick = { scope.launch { repo.setPedalDebounce(ms) } },
                        label = { Text(if (ms == 0) "Desligada" else "${ms} ms") },
                    )
                }
            }
            Text(
                "Ignora um segundo toque logo depois do primeiro, para não virar duas páginas sem querer.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        OutlinedButton(onClick = { testing = true }) { Text("Testar o pedal") }
    }

    learning?.let { action ->
        KeyCaptureDialog(
            title = "Ensinar: ${action.label}",
            text = "Aperte agora o botão do pedal que vai fazer \"${action.label}\".",
            onKey = { code ->
                scope.launch { repo.setPedalKeys(pedal.keys + (code to action)) }
                learning = null
            },
            onDismiss = { learning = null },
        )
    }
    if (testing) {
        var last by remember { mutableStateOf<String?>(null) }
        KeyCaptureDialog(
            title = "Testar o pedal",
            text = last ?: "Aperte os botões do pedal. O app mostra qual botão chegou e o que ele faz.",
            onKey = { code ->
                val action = pedal.actionFor(code)?.label ?: "nenhuma ação"
                last = "${PedalConfig.keyName(code)}: $action"
            },
            onDismiss = { testing = false },
            keepOpen = true,
        )
    }
}

@Composable
private fun SwitchRow(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Espera o próximo botão do pedal (ou do teclado) e devolve o código dele. */
@Composable
private fun KeyCaptureDialog(title: String, text: String, onKey: (Int) -> Unit, onDismiss: () -> Unit, keepOpen: Boolean = false) {
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                    .focusRequester(focus)
                    .focusable()
                    .onPreviewKeyEvent { e ->
                        if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                            val code = e.nativeKeyEvent.keyCode
                            // Voltar continua fechando a janela.
                            if (code == android.view.KeyEvent.KEYCODE_BACK) return@onPreviewKeyEvent false
                            onKey(code)
                        }
                        true
                    }
                    .padding(20.dp)
            ) { Text(text, style = MaterialTheme.typography.bodyLarge) }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(if (keepOpen) "Fechar" else "Cancelar") } },
    )
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
