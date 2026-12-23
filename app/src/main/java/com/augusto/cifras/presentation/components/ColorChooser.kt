package com.augusto.cifras.presentation.components

import androidx.compose.material3.Button
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.appContainer
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Uma cor pronta para escolher, com nome opcional embaixo. */
data class ColorOption(val argb: Long, val label: String? = null)

/**
 * Escolha de cor usada no app inteiro: primeiro as 3 cores usadas por último (para repetir a
 * mesma cor em outro lugar sem adivinhar), depois as cores padrão e, no fim, a roda de cores
 * para qualquer outra.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorChooser(
    selected: Long?,
    presets: List<ColorOption>,
    onSelect: (Long) -> Unit,
    swatchSize: Int = 40,
    /** Desenho da cor no tema atual (por exemplo, mais clara no escuro). */
    shade: (Long) -> Color = { Color(it) },
) {
    val container = LocalContext.current.appContainer
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    // Uma recente que já é cor padrão não se repete (apareceria marcada duas vezes).
    val recent = settings?.recentColors.orEmpty().filter { c -> presets.none { it.argb == c } }
    var wheel by remember { mutableStateOf(false) }
    val pick: (Long) -> Unit = { c ->
        onSelect(c)
        scope.launch { container.settingsRepository.rememberColor(c) }
    }
    val known = (recent + presets.map { it.argb }).toSet()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (recent.isNotEmpty()) {
                recent.forEach { c -> Swatch(shade(c), c == selected, swatchSize, "Recente") { pick(c) } }
                Box(Modifier.width(1.dp).height(swatchSize.dp).background(MaterialTheme.colorScheme.outlineVariant))
            }
            presets.forEach { o -> Swatch(shade(o.argb), o.argb == selected, swatchSize, o.label) { pick(o.argb) } }
            // Cor escolhida na roda que não está entre as de cima.
            if (selected != null && selected !in known) Swatch(shade(selected), true, swatchSize, "Sua cor") {}
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(swatchSize.dp)
                        .background(Brush.sweepGradient(HUES), CircleShape)
                        .clickable { wheel = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Palette, contentDescription = "Roda de cores", tint = Color.White)
                }
                Text("Outra", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    if (wheel) {
        ColorWheelDialog(
            initial = selected ?: presets.firstOrNull()?.argb ?: 0xFFE8590C,
            onDismiss = { wheel = false },
            onPick = { c -> wheel = false; pick(c) },
        )
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean, size: Int, label: String?, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size.dp)
                .background(color, CircleShape)
                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape) else Modifier)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = if (lum(color) > 0.6f) Color.Black else Color.White)
        }
        if (label != null) Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

private val HUES = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)

private fun lum(c: Color) = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue

/** Roda de cores: o ângulo escolhe o tom, a distância do centro a intensidade e a barra o brilho. */
@Composable
fun ColorWheelDialog(initial: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val hsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2].coerceAtLeast(0.2f)) }
    val color = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    var hex by remember(color) { mutableStateOf(hexOf(color)) }

    fun select(pos: Offset, w: Float, h: Float) {
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(cx, cy)
        val dx = pos.x - cx
        val dy = pos.y - cy
        hue = ((Math.toDegrees(atan2(dy, dx).toDouble()) + 360) % 360).toFloat()
        sat = (hypot(dx, dy) / r).coerceIn(0f, 1f)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escolher cor") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Canvas(
                    Modifier
                        .size(240.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { select(it, size.width.toFloat(), size.height.toFloat()) }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                select(change.position, size.width.toFloat(), size.height.toFloat())
                            }
                        }
                ) {
                    val r = size.minDimension / 2f
                    // Tons em volta e branco no centro, como no Photoshop.
                    drawCircle(Brush.sweepGradient(HUES), r)
                    drawCircle(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), center, r), r)
                    // Escurece tudo conforme o brilho escolhido.
                    drawCircle(Color.Black.copy(alpha = 1f - value), r)
                    val a = Math.toRadians(hue.toDouble())
                    val marker = Offset(center.x + (cos(a) * sat * r).toFloat(), center.y + (sin(a) * sat * r).toFloat())
                    drawCircle(Color.White, 11.dp.toPx(), marker, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.Black, 13.dp.toPx(), marker, style = Stroke(1.dp.toPx()))
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Brilho", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 8.dp))
                    Slider(value = value, onValueChange = { value = it }, valueRange = 0.15f..1f, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).background(color, CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { t ->
                            hex = t.take(7)
                            parseHex(t)?.let { c ->
                                val out = FloatArray(3)
                                android.graphics.Color.colorToHSV(c.toArgb(), out)
                                hue = out[0]; sat = out[1]; value = out[2].coerceAtLeast(0.15f)
                            }
                        },
                        label = { Text("Código") },
                        singleLine = true,
                        modifier = Modifier.width(140.dp),
                    )
                }
            }
        },
        confirmButton = { Button(onClick = { onPick(color.toArgb().toLong() and 0xFFFFFFFFL) }) { Text("Usar esta cor") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun hexOf(c: Color): String = "#%06X".format(c.toArgb() and 0xFFFFFF)

private fun parseHex(text: String): Color? {
    val t = text.trim().removePrefix("#")
    if (t.length != 6) return null
    val v = t.toLongOrNull(16) ?: return null
    return Color(0xFF000000L or v)
}
