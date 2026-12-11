package com.augusto.cifras.presentation.viewer

import android.os.SystemClock
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.augusto.cifras.settings.PedalAction
import com.augusto.cifras.settings.PedalConfig

/** Tempo segurando o botão para ele contar como "segurar" (troca de música). */
private const val HOLD_MS = 600L

/**
 * Pedal de virar página (Bluetooth, visto pelo Android como teclado). Cada tecla faz a ação
 * escolhida nas configurações; com "segurar troca de música", um toque curto vira a página e
 * segurar passa de música. Repetições muito rápidas são ignoradas.
 */
@Composable
internal fun Modifier.pedalKeys(config: PedalConfig, onAction: (PedalAction) -> Unit): Modifier {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val cfg by rememberUpdatedState(config)
    val act by rememberUpdatedState(onAction)
    val downAt = remember { HashMap<Int, Long>() }
    val last = remember { LongArray(1) }

    fun fire(action: PedalAction) {
        if (action == PedalAction.NONE) return
        val now = SystemClock.uptimeMillis()
        if (now - last[0] < cfg.debounceMs) return
        last[0] = now
        act(action)
    }

    return this
        .focusRequester(focus)
        .focusable()
        .onPreviewKeyEvent { e ->
            val native = e.nativeKeyEvent
            val action = cfg.actionFor(native.keyCode) ?: return@onPreviewKeyEvent false
            val isPage = action == PedalAction.NEXT_PAGE || action == PedalAction.PREV_PAGE
            if (cfg.holdChangesSong && isPage) {
                when (e.type) {
                    KeyEventType.KeyDown -> {
                        if (native.repeatCount == 0) downAt[native.keyCode] = native.eventTime
                    }
                    KeyEventType.KeyUp -> {
                        val start = downAt.remove(native.keyCode)
                        if (start != null) {
                            val held = native.eventTime - start >= HOLD_MS
                            fire(
                                when {
                                    !held -> action
                                    action == PedalAction.NEXT_PAGE -> PedalAction.NEXT_SONG
                                    else -> PedalAction.PREV_SONG
                                }
                            )
                        }
                    }
                }
            } else if (e.type == KeyEventType.KeyDown && native.repeatCount == 0) {
                fire(action)
            }
            true
        }
}
