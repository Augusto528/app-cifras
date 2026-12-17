package com.augusto.cifras.importer.scan

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrLayoutTest {
    // Caracteres de 10 px de largura e linhas de 20 px de altura.
    private fun word(text: String, col: Int, row: Int, y0: Int = 0) =
        OcrWord(text, 100 + col * 10, y0 + row * 30, 100 + (col + text.length) * 10, y0 + row * 30 + 20)

    @Test
    fun chordsStayOverTheirSyllables() {
        val words = listOf(
            word("G", 0, 0), word("D/F#", 9, 0),
            word("Quando", 0, 1), word("eu", 7, 1), word("cantar", 10, 1),
        )
        assertEquals("G        D/F#\nQuando eu cantar", OcrLayout.toText(words))
    }

    @Test
    fun bigGapBecomesBlankLine() {
        val words = listOf(word("Refrão", 0, 0), word("Aleluia", 0, 3))
        assertEquals("Refrão\n\nAleluia", OcrLayout.toText(words))
    }

    @Test
    fun wordsNeverTouch() {
        // Duas palavras que, pela posição, cairiam coladas, ficam com um espaço.
        val words = listOf(OcrWord("abc", 0, 0, 30, 20), OcrWord("def", 31, 0, 61, 20))
        assertEquals("abc def", OcrLayout.toText(words))
    }

    @Test
    fun emptyInput() = assertEquals("", OcrLayout.toText(emptyList()))
}
