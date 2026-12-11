package com.augusto.cifras.presentation.viewer

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.isActive

/** Velocidade em dp por segundo para cada nível (1 a 20). */
fun scrollDpPerSecond(level: Float): Float = level * 6f

/**
 * Rola [scrollState] continuamente enquanto [running] for verdadeiro, quadro a quadro,
 * independente da taxa de atualização da tela. Chama [onReachedEnd] ao chegar ao fim.
 * Mudanças de velocidade valem na hora, sem reiniciar a rolagem.
 */
@Composable
fun AutoScrollEffect(
    scrollState: ScrollState,
    running: Boolean,
    speedLevel: Float,
    onReachedEnd: () -> Unit,
    /** Com a duração da música, a velocidade é a necessária para chegar ao fim nesse tempo. */
    durationSeconds: Int? = null,
) {
    val density = LocalDensity.current
    val pxPerSecond by rememberUpdatedState(with(density) { scrollDpPerSecond(speedLevel).dp.toPx() })
    val reachedEnd by rememberUpdatedState(onReachedEnd)
    val duration by rememberUpdatedState(durationSeconds)

    LaunchedEffect(running, scrollState) {
        if (!running) return@LaunchedEffect
        if (scrollState.value >= scrollState.maxValue) {
            reachedEnd()
            return@LaunchedEffect
        }
        var last = withFrameNanos { it }
        var pending = 0f
        while (isActive) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1_000_000_000f
            last = now
            val speed = duration?.let { scrollState.maxValue.toFloat() / it } ?: pxPerSecond
            pending += speed * seconds
            if (pending >= 1f) {
                val consumed = scrollState.scrollBy(pending)
                pending -= consumed
                if (consumed == 0f || scrollState.value >= scrollState.maxValue) {
                    reachedEnd()
                    break
                }
            }
        }
    }
}

/** Mantém a tela ligada enquanto [enabled] for verdadeiro. */
@Composable
fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

/** Esconde as barras do sistema (tela cheia) enquanto [enabled] for verdadeiro. */
@Composable
fun ImmersiveMode(enabled: Boolean) {
    val activity: Activity? = LocalActivity.current
    val view = LocalView.current
    DisposableEffect(enabled, activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (enabled && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
