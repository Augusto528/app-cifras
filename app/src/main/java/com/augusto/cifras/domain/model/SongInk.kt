package com.augusto.cifras.domain.model

import kotlinx.serialization.Serializable

/**
 * Anotações à mão (S Pen) sobre a cifra. As coordenadas ficam em "em" (múltiplos do tamanho da
 * fonte), então o desenho acompanha a cifra quando a fonte muda. Cada número de colunas tem o
 * seu desenho, porque a posição das linhas muda entre 1, 2 e 3 colunas.
 */
@Serializable
data class SongInk(val layouts: Map<String, List<InkStroke>> = emptyMap()) {
    fun strokes(columns: Int): List<InkStroke> = layouts[columns.toString()].orEmpty()
    fun with(columns: Int, strokes: List<InkStroke>): SongInk =
        copy(layouts = if (strokes.isEmpty()) layouts - columns.toString() else layouts + (columns.toString() to strokes))
    val isEmpty: Boolean get() = layouts.values.all { it.isEmpty() }

    companion object {
        val EMPTY = SongInk()

        /** Largura da página de uma partitura, em "em": as anotações dela não dependem do tamanho na tela. */
        const val PAGE_EM = 40f
    }
}

/** Um traço: cor ARGB, espessura em "em" e pontos (x, y) intercalados, em "em". */
@Serializable
data class InkStroke(
    val color: Long,
    val width: Float,
    val points: List<Float>,
    /** Marca-texto: desenhado semitransparente, por baixo da leitura. */
    val highlighter: Boolean = false,
)
