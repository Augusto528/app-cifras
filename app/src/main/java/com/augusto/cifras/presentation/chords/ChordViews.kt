package com.augusto.cifras.presentation.chords

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.augusto.cifras.domain.chords.ChordFormulas
import com.augusto.cifras.domain.chords.GuitarVoicer
import com.augusto.cifras.domain.chords.KeyboardVoicer
import com.augusto.cifras.domain.music.Accidental
import com.augusto.cifras.domain.music.ChordParser
import com.augusto.cifras.domain.music.Note
import com.augusto.cifras.settings.ChordInstrument

/**
 * Faixa com os acordes da música; um toque abre o diagrama. Um botão discreto no começo recolhe
 * ou mostra a faixa.
 */
@Composable
fun ChordStrip(
    chords: List<String>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onChordClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    startPadding: Dp = 16.dp,
    /** Falso no modo palco, onde o botão fica no canto do cabeçalho. */
    showToggle: Boolean = true,
) {
    if (chords.isEmpty()) return
    if (!showToggle) {
        if (expanded) ChordChips(chords, onChordClick, modifier.fillMaxWidth().padding(start = startPadding))
        return
    }
    Row(modifier.fillMaxWidth().padding(start = startPadding - 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = onToggle,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        ) {
            Text(
                "Acordes",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Recolher acordes" else "Mostrar acordes",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (expanded) ChordChips(chords, onChordClick, Modifier.weight(1f))
    }
}

@Composable
private fun ChordChips(chords: List<String>, onChordClick: (String) -> Unit, modifier: Modifier) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(chords) { symbol ->
            SuggestionChip(
                onClick = { onChordClick(symbol) },
                label = { Text(symbol, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
            )
        }
    }
}

/** Escolha do instrumento do dicionário. Nunca aparece no modo palco. */
@Composable
fun InstrumentSelector(selected: ChordInstrument, onSelect: (ChordInstrument) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier) {
        ChordInstrument.entries.forEachIndexed { i, instrument ->
            SegmentedButton(
                selected = instrument == selected,
                onClick = { onSelect(instrument) },
                shape = SegmentedButtonDefaults.itemShape(i, ChordInstrument.entries.size),
            ) { Text(instrument.label) }
        }
    }
}

/**
 * Diagrama de um acorde no instrumento escolhido. No violão, setas trocam entre os desenhos
 * gerados (do mais simples ao mais alto no braço).
 */
@Composable
fun ChordDiagram(
    symbol: String,
    instrument: ChordInstrument,
    modifier: Modifier = Modifier,
    /** Desenho maior, para a tela de acordes. */
    large: Boolean = false,
) {
    val chord = remember(symbol) { ChordParser.parse(symbol.trim()) }
    val formula = remember(chord) { chord?.let { ChordFormulas.of(it) } }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (chord == null || formula == null) {
            Text("Acorde não reconhecido.", color = MaterialTheme.colorScheme.error)
            return@Column
        }
        val flats = chord.root.accidental == Accidental.FLAT || chord.bass?.accidental == Accidental.FLAT ||
            chord.root.semitone == 5 || (chord.isMinor && chord.root.semitone in setOf(0, 2, 5, 7))
        val names = (listOfNotNull(formula.bass) + formula.intervals.map { (formula.root + it) % 12 })
            .distinct()
            .joinToString("  ") { Note.fromSemitone(it, flats).toString() }

        when (instrument) {
            ChordInstrument.VIOLAO -> {
                val voicings = remember(formula) { GuitarVoicer.voicings(formula) }
                var index by rememberSaveable(symbol) { mutableIntStateOf(0) }
                if (voicings.isEmpty()) {
                    Text("Não encontrei um desenho tocável para este acorde.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val v = voicings[index.coerceIn(voicings.indices)]
                    GuitarChordDiagram(v, Modifier.padding(horizontal = if (large) 0.dp else 24.dp), maxWidth = if (large) 460.dp else 260.dp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { index-- }, enabled = index > 0) {
                            Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "Desenho anterior")
                        }
                        Text("${index + 1} de ${voicings.size}", style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = { index++ }, enabled = index < voicings.lastIndex) {
                            Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Próximo desenho")
                        }
                    }
                }
            }
            ChordInstrument.TECLADO -> {
                val v = remember(formula) { KeyboardVoicer.voicing(formula) }
                KeyboardChordDiagram(v, Modifier.padding(vertical = 16.dp), tall = large)
                if (v.bassNote != null) {
                    Text(
                        "Baixo em destaque de outra cor (mão esquerda).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            "Notas: $names",
            style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/**
 * Janela com o diagrama de um acorde. [onInstrumentChange] nulo (modo palco) esconde a troca de
 * instrumento: o palco segue a escolha feita fora dele.
 */
@Composable
fun ChordDialog(
    symbol: String,
    instrument: ChordInstrument,
    onInstrumentChange: ((ChordInstrument) -> Unit)?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        title = {
            Text(symbol, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                if (onInstrumentChange != null) {
                    InstrumentSelector(instrument, onInstrumentChange, Modifier.padding(bottom = 16.dp))
                }
                ChordDiagram(symbol, instrument, Modifier.fillMaxWidth())
            }
        },
    )
}
