package com.augusto.cifras.presentation.chords

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.appContainer
import com.augusto.cifras.domain.music.ChordParser
import com.augusto.cifras.domain.music.capitalizeFirst
import com.augusto.cifras.settings.AppSettings
import kotlinx.coroutines.launch

private val ROOTS = listOf("C", "C#", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
private val TYPES = listOf(
    "" to "maior", "m" to "menor", "7" to "7", "m7" to "m7", "7M" to "7M", "m7M" to "m7M",
    "6" to "6", "m6" to "m6", "7(9)" to "7(9)", "m7(9)" to "m7(9)", "7M(9)" to "7M(9)", "(9)" to "(9)",
    "6(9)" to "6(9)", "7(9-)" to "7(9-)", "7(#9)" to "7(#9)", "7(13)" to "7(13)", "7(b13)" to "7(b13)",
    "4" to "4", "7(4)" to "7(4)", "m7(b5)" to "m7(b5)", "º" to "º", "º7" to "º7", "5+" to "5+",
    "7(#11)" to "7(#11)", "5" to "5",
)

/** Consulta de qualquer acorde, no instrumento escolhido. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChordDictionaryScreen(onBack: () -> Unit) {
    val repo = LocalContext.current.appContainer.settingsRepository
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("C") }

    val parsed = ChordParser.parse(text.trim())
    val root = parsed?.root?.toString()
    val suffix = parsed?.suffix
    val bass = parsed?.bass?.let { "/$it" }.orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dicionário de acordes") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            InstrumentSelector(settings.chordInstrument, { scope.launch { repo.setChordInstrument(it) } }, Modifier.fillMaxWidth())

            OutlinedTextField(
                value = text,
                onValueChange = { text = it.capitalizeFirst() },
                label = { Text("Acorde") },
                placeholder = { Text("Ex.: D7(9), G7M, F#m7(b5), D/F#") },
                singleLine = true,
                isError = text.isNotBlank() && parsed == null,
                supportingText = {
                    if (text.isNotBlank() && parsed == null) Text("Não reconheci este acorde.")
                    else Text("Aceita notação brasileira: 7M, (9), (9-), 4, º, ø, baixo com /")
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Nota", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ROOTS.forEach { r ->
                    FilterChip(
                        selected = r == root,
                        onClick = { text = r + (suffix ?: "") + bass },
                        label = { Text(r, fontWeight = FontWeight.Bold) },
                    )
                }
            }
            Text("Tipo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TYPES.forEach { (s, label) ->
                    FilterChip(
                        selected = parsed != null && suffix == s,
                        onClick = { text = (root ?: "C") + s + bass },
                        label = { Text(label) },
                    )
                }
            }

            if (parsed != null) {
                Text(
                    parsed.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                ChordDiagram(
                    parsed.toString(),
                    settings.chordInstrument,
                    Modifier.widthIn(max = 640.dp).fillMaxWidth().align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}
