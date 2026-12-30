package com.augusto.cifras.presentation.setlists

import androidx.compose.material3.Button
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.augusto.cifras.data.backup.BackupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DAY_MS = 86_400_000L

fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

/** "hoje", "amanhã", "sáb., 20 de dez." (com o ano quando não é o atual). */
fun eventDateText(day: Long, today: Long = todayEpochDay()): String {
    val date = LocalDate.ofEpochDay(day)
    val br = Locale.forLanguageTag("pt-BR")
    val base = date.format(
        DateTimeFormatter.ofPattern(if (date.year == LocalDate.ofEpochDay(today).year) "EEE, d 'de' MMM" else "EEE, d 'de' MMM 'de' yyyy", br)
    )
    return when (day - today) {
        0L -> "Hoje · $base"
        1L -> "Amanhã · $base"
        else -> base
    }
}

/** Escolha do dia do evento; "Sem data" tira a data. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDateDialog(initial: Long?, onDismiss: () -> Unit, onPick: (Long?) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = (initial ?: todayEpochDay()) * DAY_MS)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = { onPick(state.selectedDateMillis?.let { Math.floorDiv(it, DAY_MS) }) }, enabled = state.selectedDateMillis != null) { Text("OK") }
        },
        dismissButton = {
            Row {
                if (initial != null) TextButton(onClick = { onPick(null) }) { Text("Sem data") }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        },
    ) {
        DatePicker(state = state, title = { Text("Data do evento", modifier = androidx.compose.ui.Modifier.padding(start = 24.dp, top = 16.dp)) })
    }
}

/**
 * Manda o repertório para outra pessoa: um .zip no formato do backup, só com este repertório,
 * as cifras e as partituras dele. No outro aparelho, "Importar" na tela de repertórios abre o arquivo.
 */
suspend fun shareSetlist(context: Context, backup: BackupRepository, setlistId: String, name: String) {
    val file = setlistFile(context, backup, setlistId, name)
    if (file == null) {
        Toast.makeText(context, "Não foi possível preparar o arquivo.", Toast.LENGTH_SHORT).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/zip")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, "Repertório: $name")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, "Compartilhar repertório"))
}

/** O .zip do repertório, na pasta temporária; nulo se não deu para gravar. */
internal suspend fun setlistFile(context: Context, backup: BackupRepository, setlistId: String, name: String): File? = runCatching {
    withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val safe = name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "repertorio" }
        File(dir, "Repertório - $safe.zip").also { f -> f.outputStream().use { backup.exportTo(it, onlySetlist = setlistId) } }
    }
}.getOrNull()
