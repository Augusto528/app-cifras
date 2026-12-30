package com.augusto.cifras.presentation.calendar

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.augusto.cifras.domain.model.YearSummary
import com.augusto.cifras.settings.ReminderTime
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** Quando avisar das tocadas e dos ensaios; pede a permissão de notificação ao ligar. */
@Composable
internal fun ReminderDialog(current: ReminderTime, onPick: (ReminderTime) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lembretes") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Aviso neste aparelho das tocadas e dos ensaios marcados no calendário.", modifier = Modifier.padding(bottom = 8.dp))
                ReminderTime.entries.forEach { t ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = t == current, role = Role.RadioButton) {
                            onPick(t)
                            if (t != ReminderTime.OFF && !allowed && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = t == current, onClick = null)
                        Text(t.label, modifier = Modifier.padding(start = 12.dp))
                    }
                }
                if (current != ReminderTime.OFF && !allowed) {
                    Text("As notificações do app estão bloqueadas neste aparelho.", color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        }
                    }) { Text("Abrir as configurações do Android") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

/** O ano em números: tocadas, ensaios e as músicas mais tocadas. */
@Composable
internal fun YearSummaryDialog(thisYear: Int, load: suspend (Int) -> YearSummary, onDismiss: () -> Unit) {
    var year by remember { mutableIntStateOf(thisYear) }
    val summary by produceState<YearSummary?>(null, year) { value = load(year) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Resumo de $year", modifier = Modifier.weight(1f))
                IconButton(onClick = { year-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Ano anterior") }
                IconButton(onClick = { year++ }, enabled = year < thisYear) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próximo ano") }
            }
        },
        text = {
            val s = summary ?: return@AlertDialog
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    listOf(s.shows to "tocadas", s.rehearsals to "ensaios", s.songs to "músicas").forEach { (n, label) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$n", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                s.busiest?.let { (month, n) ->
                    val name = Month.of(month).getDisplayName(TextStyle.FULL, Locale.forLanguageTag("pt-BR"))
                    Text("Mês com mais tocadas: $name ($n)")
                }
                if (s.top.isEmpty()) {
                    Text("Nenhuma música tocada neste ano. O resumo conta os repertórios com data no calendário.")
                } else {
                    Text("Mais tocadas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    s.top.forEachIndexed { i, song ->
                        Row {
                            Text("${i + 1}. ${song.title}", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("${song.times}×", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}
