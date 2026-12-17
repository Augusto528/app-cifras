package com.augusto.cifras.importer.scan

import kotlin.math.roundToInt

/** Uma palavra lida na imagem, com a caixa onde ela está (em pixels). */
data class OcrWord(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val height: Int get() = bottom - top
    val centerY: Float get() = (top + bottom) / 2f
}

/**
 * Remonta o texto de uma foto de cifra mantendo os acordes sobre a sílaba certa: as palavras
 * da mesma altura viram uma linha, e cada palavra é posta na coluna que corresponde à posição
 * dela na imagem (como numa fonte monoespaçada). O texto sai pronto para o leitor de cifras.
 */
object OcrLayout {

    fun toText(words: List<OcrWord>): String {
        val clean = words.filter { it.text.isNotBlank() && it.height > 0 && it.right > it.left }
        if (clean.isEmpty()) return ""
        val lineHeight = median(clean.map { it.height.toFloat() })
        // Largura de um caractere: mediana entre as palavras maiores (letra), mais estável.
        val charSamples = clean.filter { it.text.length >= 3 }.ifEmpty { clean }
            .map { (it.right - it.left).toFloat() / it.text.length }
        val charWidth = median(charSamples).coerceAtLeast(1f)
        val left = clean.minOf { it.left }

        val rows = ArrayList<MutableList<OcrWord>>()
        for (w in clean.sortedBy { it.centerY }) {
            val row = rows.lastOrNull()
            if (row != null && kotlin.math.abs(row.map { it.centerY }.average() - w.centerY) < lineHeight * 0.5f) row += w
            else rows += mutableListOf(w)
        }

        val out = StringBuilder()
        var lastBottom: Int? = null
        for (row in rows) {
            val top = row.minOf { it.top }
            // Espaço grande entre linhas: linha em branco (troca de parte).
            if (lastBottom != null && top - lastBottom > lineHeight * 1.2f) out.append('\n')
            val line = StringBuilder()
            for (w in row.sortedBy { it.left }) {
                val col = ((w.left - left) / charWidth).roundToInt()
                val min = if (line.isEmpty()) 0 else line.length + 1
                repeat(maxOf(col, min) - line.length) { line.append(' ') }
                line.append(w.text)
            }
            out.append(line.toString().trimEnd()).append('\n')
            lastBottom = row.maxOf { it.bottom }
        }
        return out.toString().trimEnd()
    }

    private fun median(values: List<Float>): Float {
        val sorted = values.sorted()
        return if (sorted.isEmpty()) 0f else sorted[sorted.size / 2]
    }
}
