package com.augusto.cifras.presentation.chords

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.augusto.cifras.domain.chords.GuitarVoicing
import com.augusto.cifras.domain.chords.KeyboardVoicer
import com.augusto.cifras.domain.chords.KeyboardVoicing

/** Diagrama de violão: cordas na vertical (6ª à esquerda), casas na horizontal. */
@Composable
fun GuitarChordDiagram(voicing: GuitarVoicing, modifier: Modifier = Modifier, maxWidth: Dp = 260.dp) {
    val line = MaterialTheme.colorScheme.onSurface
    val dot = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val frets = voicing.frets
    val maxFret = voicing.fretted.maxOrNull() ?: 0
    // Mostra a partir da 1ª casa quando o desenho cabe nas quatro primeiras.
    val first = if (maxFret <= 4) 1 else voicing.baseFret
    val rows = 4

    Canvas(modifier.widthIn(max = maxWidth).fillMaxWidth().aspectRatio(0.85f)) {
        val left = size.width * 0.18f
        val right = size.width * 0.92f
        val top = size.height * 0.16f
        val bottom = size.height * 0.96f
        val stringGap = (right - left) / 5
        val fretGap = (bottom - top) / rows
        val stroke = 1.5.dp.toPx()

        for (s in 0..5) {
            val x = left + s * stringGap
            drawLine(line, Offset(x, top), Offset(x, bottom), stroke)
        }
        for (r in 0..rows) {
            val y = top + r * fretGap
            val w = if (r == 0 && first == 1) 6.dp.toPx() else stroke
            drawLine(line, Offset(left - stroke / 2, y), Offset(right + stroke / 2, y), w)
        }
        if (first > 1) {
            val label = measurer.measure("${first}ª", TextStyle(fontSize = 14.sp, color = line, fontWeight = FontWeight.Bold))
            drawText(label, topLeft = Offset(left - label.size.width - 8.dp.toPx(), top + fretGap / 2 - label.size.height / 2))
        }
        val markerY = top - 14.dp.toPx()
        val r = minOf(stringGap, fretGap) * 0.32f
        frets.forEachIndexed { s, f ->
            val x = left + s * stringGap
            when {
                f < 0 -> {
                    val d = r * 0.7f
                    drawLine(muted, Offset(x - d, markerY - d), Offset(x + d, markerY + d), stroke * 1.4f)
                    drawLine(muted, Offset(x - d, markerY + d), Offset(x + d, markerY - d), stroke * 1.4f)
                }
                f == 0 -> drawCircle(line, r * 0.75f, Offset(x, markerY), style = Stroke(stroke * 1.4f))
            }
        }
        val barre = voicing.barre
        if (barre != null && voicing.baseFret >= first) {
            val y = top + (voicing.baseFret - first + 0.5f) * fretGap
            val x1 = left + barre.first * stringGap
            val x2 = left + barre.last * stringGap
            drawRoundRect(dot, Offset(x1 - r, y - r), Size(x2 - x1 + 2 * r, 2 * r), CornerRadius(r, r))
        }
        frets.forEachIndexed { s, f ->
            if (f <= 0) return@forEachIndexed
            val row = f - first
            if (row !in 0 until rows) return@forEachIndexed
            val c = Offset(left + s * stringGap, top + (row + 0.5f) * fretGap)
            drawCircle(dot, r, c)
        }
    }
}

/** Teclado com as notas do acorde destacadas; o baixo, quando diferente, em outra cor. */
@Composable
fun KeyboardChordDiagram(voicing: KeyboardVoicing, modifier: Modifier = Modifier, tall: Boolean = false) {
    val pressed = MaterialTheme.colorScheme.primary
    val bassColor = MaterialTheme.colorScheme.tertiary
    val outline = MaterialTheme.colorScheme.outline
    val white = Color(0xFFFDFDFD)
    val black = Color(0xFF1E1E1E)
    // Sempre as mesmas duas oitavas, para todos os diagramas terem o mesmo tamanho.
    val low = KeyboardVoicer.RANGE.first
    val high = KeyboardVoicer.RANGE.last
    val whites = (low..high).filter { !isBlack(it) }

    Canvas(modifier.fillMaxWidth().aspectRatio(whites.size / (if (tall) 6.5f else 4.2f))) {
        val keyW = size.width / whites.size
        val keyH = size.height
        val stroke = 1.dp.toPx()
        whites.forEachIndexed { i, note ->
            val color = when {
                note == voicing.bassNote -> bassColor
                note in voicing.notes -> pressed
                else -> white
            }
            drawRect(color, Offset(i * keyW, 0f), Size(keyW, keyH))
            drawRect(outline, Offset(i * keyW, 0f), Size(keyW, keyH), style = Stroke(stroke))
        }
        for (note in low..high) {
            if (!isBlack(note)) continue
            val leftWhite = whites.indexOf(note - 1)
            val x = (leftWhite + 1) * keyW - keyW * 0.3f
            val color = when {
                note == voicing.bassNote -> bassColor
                note in voicing.notes -> pressed
                else -> black
            }
            drawRect(color, Offset(x, 0f), Size(keyW * 0.6f, keyH * 0.62f))
            drawRect(outline, Offset(x, 0f), Size(keyW * 0.6f, keyH * 0.62f), style = Stroke(stroke))
        }
    }
}

private fun isBlack(midi: Int) = Math.floorMod(midi, 12) in setOf(1, 3, 6, 8, 10)
