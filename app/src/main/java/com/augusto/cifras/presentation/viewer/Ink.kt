package com.augusto.cifras.presentation.viewer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.augusto.cifras.domain.model.InkStroke

/** Ferramenta de anotação à mão; nula quando não se está anotando. */
enum class InkTool { PEN, HIGHLIGHTER, ERASER }

/**
 * Camada de anotações sobre a cifra. Com [tool] ligada, só a caneta (S Pen) desenha: o dedo
 * continua rolando a cifra. O botão lateral da S Pen, ou a ponta de borracha, apaga.
 *
 * [emPx] é o tamanho da fonte em pixels; os traços são guardados nessa unidade para
 * acompanharem a cifra quando a fonte muda.
 */
@Composable
fun Modifier.inkLayer(
    strokes: List<InkStroke>,
    emPx: Float,
    tool: InkTool?,
    color: Color,
    onChange: (List<InkStroke>) -> Unit,
): Modifier {
    val current = remember { mutableStateListOf<Float>() }
    val latest by rememberUpdatedState(strokes)
    val change by rememberUpdatedState(onChange)

    val input = if (tool == null) Modifier else Modifier.pointerInput(tool, color, emPx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pen = down.type == PointerType.Stylus || down.type == PointerType.Eraser
            if (!pen) return@awaitEachGesture
            val erasing = tool == InkTool.ERASER || down.type == PointerType.Eraser ||
                currentEvent.buttons.isSecondaryPressed
            down.consume()
            var remaining = latest

            fun handle(p: Offset) {
                val x = p.x / emPx
                val y = p.y / emPx
                if (erasing) {
                    val before = remaining.size
                    remaining = remaining.filterNot { s -> touches(s, x, y, 0.6f) }
                    if (remaining.size != before) change(remaining)
                } else {
                    current += x
                    current += y
                }
            }
            handle(down.position)
            while (true) {
                val event = awaitPointerEvent()
                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) break
                c.consume()
                handle(c.position)
            }
            if (!erasing && current.size >= 4) {
                val highlighter = tool == InkTool.HIGHLIGHTER
                change(
                    latest + InkStroke(
                        color = color.toArgbLong(),
                        width = if (highlighter) 0.9f else 0.12f,
                        points = current.toList(),
                        highlighter = highlighter,
                    )
                )
            }
            current.clear()
        }
    }

    return this.then(input).drawWithContent {
        // Marca-texto por baixo do texto; caneta por cima.
        latest.filter { it.highlighter }.forEach { drawInk(it, emPx) }
        drawContent()
        latest.filter { !it.highlighter }.forEach { drawInk(it, emPx) }
        if (current.size >= 2) {
            val highlighter = tool == InkTool.HIGHLIGHTER
            drawInk(
                InkStroke(color.toArgbLong(), if (highlighter) 0.9f else 0.12f, current.toList(), highlighter),
                emPx,
            )
        }
    }
}

private fun Color.toArgbLong(): Long {
    val a = (alpha * 255).toInt()
    val r = (red * 255).toInt()
    val g = (green * 255).toInt()
    val b = (blue * 255).toInt()
    return ((a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
}

private fun touches(s: InkStroke, x: Float, y: Float, radius: Float): Boolean {
    val r = radius + s.width / 2
    var i = 0
    while (i + 1 < s.points.size) {
        val dx = s.points[i] - x
        val dy = s.points[i + 1] - y
        if (dx * dx + dy * dy <= r * r) return true
        i += 2
    }
    return false
}

private fun DrawScope.drawInk(s: InkStroke, emPx: Float) {
    if (s.points.size < 2) return
    val color = Color(s.color).let { if (s.highlighter) it.copy(alpha = 0.35f) else it }
    val width = s.width * emPx
    if (s.points.size == 2) {
        drawCircle(color, width / 2, Offset(s.points[0] * emPx, s.points[1] * emPx))
        return
    }
    val path = Path().apply {
        moveTo(s.points[0] * emPx, s.points[1] * emPx)
        var i = 2
        while (i + 1 < s.points.size) {
            lineTo(s.points[i] * emPx, s.points[i + 1] * emPx)
            i += 2
        }
    }
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
