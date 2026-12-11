package com.augusto.cifras.presentation.viewer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Gesto de "virar a página" para trocar de música no repertório: arrastar o dedo para a
 * esquerda passa para a próxima, para a direita volta à anterior. O gesto só é observado
 * (não atrapalha a rolagem), e a caneta S Pen fica de fora para poder anotar.
 */
@Composable
fun Modifier.swipeToTurnSong(enabled: Boolean, onTurn: (Int) -> Unit): Modifier {
    val turn by rememberUpdatedState(onTurn)
    if (!enabled) return this
    return this.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.type == PointerType.Stylus || down.type == PointerType.Eraser) return@awaitEachGesture
            var dx = 0f
            var dy = 0f
            var pointers = 1
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                pointers = maxOf(pointers, event.changes.count { it.pressed })
                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) break
                dx += c.position.x - c.previousPosition.x
                dy += c.position.y - c.previousPosition.y
            }
            val elapsed = currentEvent.changes.firstOrNull()?.uptimeMillis?.minus(down.uptimeMillis) ?: Long.MAX_VALUE
            // Movimento claramente horizontal, longo e rápido, com um dedo só.
            if (pointers == 1 && elapsed < 600 && abs(dx) > 140.dp.toPx() && abs(dx) > 2.5f * abs(dy)) {
                turn(if (dx < 0) 1 else -1)
            }
        }
    }
}

/**
 * Animação de página virando ao trocar de música: a nova entra deslizando por cima, do lado
 * para onde se virou, e a anterior recua e some.
 */
@Composable
fun SongTurnAnimation(
    state: SongViewerUiState,
    direction: Int,
    content: @Composable (SongViewerUiState) -> Unit,
) {
    AnimatedContent(
        targetState = state,
        contentKey = { it.song?.id ?: it.score?.id },
        transitionSpec = {
            (slideInHorizontally(tween(380)) { w -> direction * w } + fadeIn(tween(200))) togetherWith
                (scaleOut(tween(380), targetScale = 0.92f) + fadeOut(tween(380)))
        },
        label = "virar-pagina",
    ) { s -> content(s) }
}
