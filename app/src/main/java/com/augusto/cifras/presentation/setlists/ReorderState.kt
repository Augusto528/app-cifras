package com.augusto.cifras.presentation.setlists

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.augusto.cifras.domain.model.SetlistEntry

/**
 * Arrastar para mudar a ordem do repertório. A lista na tela acompanha o dedo e a ordem nova só
 * é salva ao soltar. A chave de cada item na lista é o [SetlistEntry.entryId].
 */
@Stable
internal class ReorderState(private val list: LazyListState, private val onMove: (from: Int, to: Int) -> Unit) {
    /** Itens na ordem mostrada (durante o arraste, já com o item no lugar novo). */
    var order by mutableStateOf<List<SetlistEntry>>(emptyList())
        private set
    var dragging by mutableStateOf<Long?>(null)
        private set
    /** Topo do item arrastado, em pixels da lista: segue o dedo, não a posição do item. */
    private var top by mutableFloatStateOf(0f)
    /** Última ordem salva. */
    private var saved: List<SetlistEntry> = emptyList()

    fun sync(entries: List<SetlistEntry>) {
        saved = entries
        if (dragging == null) order = entries
    }

    private fun info(id: Long?): LazyListItemInfo? = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }

    /** Quanto desenhar o item fora do lugar dele na lista. */
    fun offsetOf(id: Long): Float = if (id == dragging) info(id)?.let { top - it.offset } ?: 0f else 0f

    fun start(id: Long) {
        top = (info(id) ?: return).offset.toFloat()
        dragging = id
    }

    fun dragBy(dy: Float) {
        if (dragging == null) return
        top += dy
        swap()
    }

    fun end() {
        val id = dragging ?: return
        dragging = null
        val from = saved.indexOfFirst { it.entryId == id }
        val to = order.indexOfFirst { it.entryId == id }
        if (from < 0 || to !in saved.indices || from == to) order = saved else onMove(from, to)
    }

    fun cancel() {
        dragging = null
        order = saved
    }

    private fun swap() {
        val current = info(dragging) ?: return
        val from = order.indexOfFirst { it.entryId == dragging }
        // A lista ainda não foi redesenhada depois da última troca: espera as posições novas.
        if (current.index != from) return
        val center = top + current.size / 2f
        val items = list.layoutInfo.visibleItemsInfo.filter { it.key is Long }
        fun LazyListItemInfo.middle() = offset + size / 2f
        val target = items.lastOrNull { it.index > from && center > it.middle() }
            ?: items.firstOrNull { it.index < from && center < it.middle() }
            ?: return
        order = order.toMutableList().apply { add(target.index, removeAt(from)) }
        // Sem isto, a lista rolaria junto quando o primeiro item visível troca de lugar.
        list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
    }

    /** Enquanto arrasta perto da borda de cima ou de baixo, rola a lista. */
    suspend fun autoScroll(edgePx: Float, stepPx: Float) {
        while (dragging != null) {
            withFrameNanos {}
            val size = info(dragging)?.size ?: continue
            val view = list.layoutInfo
            val step = when {
                top < view.viewportStartOffset + edgePx -> -stepPx
                top + size > view.viewportEndOffset - edgePx -> stepPx
                else -> 0f
            }
            if (step != 0f && list.scrollBy(step) != 0f) swap()
        }
    }
}
