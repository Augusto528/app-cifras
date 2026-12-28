package com.augusto.cifras.importer.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordSheetWrapTest {
    private val chords = "G                D/F#            Em7"
    private val lyric = "Quando o sol nascer de novo na janela"

    @Test
    fun `linha que cabe fica igual`() {
        assertEquals(listOf(listOf(chords, lyric)), ChordSheetFormatter.wrap(listOf(chords, lyric), 40))
    }

    @Test
    fun `quebra entre palavras com o acorde sobre a mesma silaba`() {
        val pieces = ChordSheetFormatter.wrap(listOf(chords, lyric), 20)
        assertEquals(listOf("Quando o sol", "nascer de novo na", "janela"), pieces.map { it[1] })
        // Cada acorde continua em cima da letra em que estava.
        listOf("G", "D/F#", "Em7").forEach { c ->
            val piece = pieces.first { c in it[0].split(' ') }
            val before = lyric[chords.indexOf(c)]
            assertEquals(before, piece[1][piece[0].indexOf(c)])
        }
    }

    @Test
    fun `nunca corta um acorde nem perde texto`() {
        for (width in 6..36) {
            val pieces = ChordSheetFormatter.wrap(listOf(chords, lyric), width)
            assertTrue(pieces.all { p -> p.all { it.length <= width } })
            assertEquals(listOf("G", "D/F#", "Em7"), pieces.flatMap { it[0].split(' ') }.filter { it.isNotEmpty() })
            assertEquals(lyric.filter { it != ' ' }, pieces.joinToString("") { it[1] }.filter { it != ' ' })
        }
    }

    @Test
    fun `linha so de acordes e palavra sem espaco`() {
        assertEquals(listOf(listOf("G  D/F#"), listOf("Em7  C9")), ChordSheetFormatter.wrap(listOf("G  D/F#  Em7  C9"), 9))
        assertEquals(listOf(listOf("", "abcde"), listOf("", "fgh")), ChordSheetFormatter.wrap(listOf("", "abcdefgh"), 5))
    }
}
