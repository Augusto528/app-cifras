package com.augusto.cifras.presentation.chords

import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import com.augusto.cifras.presentation.components.SettingsAction
import com.augusto.cifras.presentation.components.CardShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.augusto.cifras.domain.chords.ChordBuilder
import com.augusto.cifras.domain.chords.ChordBuilder.Alteration
import com.augusto.cifras.domain.chords.ChordBuilder.Quality
import com.augusto.cifras.domain.chords.ChordBuilder.Seventh
import com.augusto.cifras.domain.music.ChordParser
import com.augusto.cifras.domain.music.capitalizeFirst
import com.augusto.cifras.settings.AppSettings
import kotlinx.coroutines.launch

private val ROOTS = listOf("C", "C#", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")

/**
 * Consulta de qualquer acorde. Os intervalos se somam: tocar em 7 acrescenta a sétima, tocar de
 * novo tira. Também dá para digitar o nome do acorde.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChordDictionaryScreen(onBack: () -> Unit, onOpenSettings: () -> Unit = {}) {
    var tuning by remember { mutableStateOf(false) }
    if (tuning) TunerDialog(onDismiss = { tuning = false })
    val repo = LocalContext.current.appContainer.settingsRepository
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    var builder by remember { mutableStateOf(ChordBuilder()) }
    // Texto digitado; nulo enquanto o acorde vem dos botões.
    var typed by rememberSaveable { mutableStateOf<String?>(null) }
    fun update(b: ChordBuilder) { builder = b; typed = null }

    val symbol = typed ?: builder.symbol
    val parsed = ChordParser.parse(symbol.trim())

    Scaffold(
        topBar = {
            TopAppBar(
                // É uma aba da barra de baixo: sem seta de voltar.
                title = { Text("Acordes", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) },
                actions = {
                    TextButton(onClick = { tuning = true }) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null)
                        Text("Afinador", modifier = Modifier.padding(start = 6.dp))
                    }
                    SettingsAction(onOpenSettings)
                },
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            val wide = maxWidth >= 840.dp
            val controls: @Composable (Modifier) -> Unit = { modifier ->
                Column(
                    modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    InstrumentSelector(settings.chordInstrument, { scope.launch { repo.setChordInstrument(it) } }, Modifier.fillMaxWidth())
                    Builder(builder, onChange = ::update)
                    OutlinedTextField(
                        value = typed ?: "",
                        onValueChange = { typed = it.capitalizeFirst().ifEmpty { null } },
                        label = { Text("Ou digite um acorde") },
                        placeholder = { Text("Ex.: D7(9), G7M, F#m7(b5), D/F#") },
                        singleLine = true,
                        shape = CardShape,
                        isError = typed != null && parsed == null,
                        supportingText = {
                            if (typed != null && parsed == null) Text("Não reconheci este acorde.")
                        },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            val result: @Composable (Modifier) -> Unit = { modifier ->
                Column(
                    modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        parsed?.toString() ?: symbol,
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (parsed != null) {
                        ChordDiagram(parsed.toString(), settings.chordInstrument, Modifier.widthIn(max = 640.dp).fillMaxWidth(), large = true)
                    }
                }
            }
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    controls(Modifier.weight(1f).verticalScroll(rememberScrollState()))
                    VerticalDivider()
                    result(Modifier.weight(1f).verticalScroll(rememberScrollState()))
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    result(Modifier.fillMaxWidth())
                    controls(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Builder(b: ChordBuilder, onChange: (ChordBuilder) -> Unit) {
    ChoiceGrid(
        "Nota", 7,
        ROOTS.map { r -> Choice(r, r == b.root) { onChange(b.copy(root = r, bass = b.bass?.takeIf { it != r })) } },
    )
    fun quality(label: String, q: Quality) = Choice(label, b.quality == q) { onChange(b.withQuality(q)) }
    ChoiceGrid("Terça", 2, listOf(quality("Maior", Quality.MAIOR), quality("Menor", Quality.MENOR)))
    ChoiceGrid(
        "Intervalos (toque de novo para tirar)", 5,
        listOf(
            Choice("6", b.sixth) { onChange(b.toggleSixth()) },
            Choice("7", b.seventh == Seventh.MENOR) { onChange(b.toggleSeventh(Seventh.MENOR)) },
            Choice("7M", b.seventh == Seventh.MAIOR) { onChange(b.toggleSeventh(Seventh.MAIOR)) },
            Choice("9", b.ninth == Alteration.JUSTA) { onChange(b.toggleNinth(Alteration.JUSTA)) },
            Choice("9-", b.ninth == Alteration.BEMOL) { onChange(b.toggleNinth(Alteration.BEMOL)) },
            Choice("9+", b.ninth == Alteration.SUSTENIDO) { onChange(b.toggleNinth(Alteration.SUSTENIDO)) },
            Choice("11", b.eleventh == Alteration.JUSTA) { onChange(b.toggleEleventh(Alteration.JUSTA)) },
            Choice("11+", b.eleventh == Alteration.SUSTENIDO) { onChange(b.toggleEleventh(Alteration.SUSTENIDO)) },
            Choice("13", b.thirteenth == Alteration.JUSTA) { onChange(b.toggleThirteenth(Alteration.JUSTA)) },
            Choice("13-", b.thirteenth == Alteration.BEMOL) { onChange(b.toggleThirteenth(Alteration.BEMOL)) },
        ),
    )
    ChoiceGrid(
        "Outros", 2,
        listOf(
            quality("º  diminuto", Quality.DIMINUTO),
            quality("ø  meio-diminuto", Quality.MEIO_DIMINUTO),
            quality("5+  aumentado", Quality.AUMENTADO),
            quality("4  suspenso", Quality.SUS4),
            quality("sus2", Quality.SUS2),
        ),
    )
    BassPicker(b.bass, b.root) { onChange(b.withBass(it)) }
}

private class Choice(val label: String, val selected: Boolean, val onClick: () -> Unit)

/** Botões do mesmo tamanho, alinhados em [columns] colunas. */
@Composable
private fun ChoiceGrid(title: String, columns: Int, choices: List<Choice>) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        choices.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { c ->
                    Surface(
                        selected = c.selected,
                        onClick = c.onClick,
                        shape = RoundedCornerShape(12.dp),
                        color = if (c.selected) scheme.primary else scheme.surfaceContainerHigh,
                        contentColor = if (c.selected) scheme.onPrimary else scheme.onSurface,
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(c.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun BassPicker(bass: String?, root: String, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) {
            Text(if (bass == null) "Baixo: o próprio acorde" else "Baixo: $bass")
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("O próprio acorde") }, onClick = { open = false; onPick(null) })
            ROOTS.filter { it != root }.forEach { n ->
                DropdownMenuItem(text = { Text("/$n") }, onClick = { open = false; onPick(n) })
            }
        }
    }
}
