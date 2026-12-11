package com.augusto.cifras.domain.model

import com.augusto.cifras.importer.text.ChordSheetTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetColumnsTest {

    private fun song(sections: Int, linesEach: Int): SongContent {
        val text = (1..sections).joinToString("\n\n") { s ->
            "[Parte $s]\n" + (1..linesEach).joinToString("\n") { "G        D\nletra $s-$it" }
        }
        return ChordSheetTextParser.parse(text).content
    }

    private fun lyrics(c: SongContent) = c.sections.flatMap { it.lines }
        .filterIsInstance<ChordLyricLine>().map { l -> l.segments.joinToString("") { it.lyric }.trim() }

    @Test
    fun `uma coluna devolve a cifra inteira`() {
        val c = song(3, 4)
        assertEquals(listOf(c), SheetColumns.split(c, 1))
    }

    @Test
    fun `divide entre secoes sem perder nem repetir linhas`() {
        val c = song(4, 4)
        val cols = SheetColumns.split(c, 2)
        assertEquals(2, cols.size)
        assertEquals(lyrics(c), cols.flatMap { lyrics(it) })
        assertEquals(2, cols[0].sections.size)
        assertEquals(2, cols[1].sections.size)
    }

    @Test
    fun `secao grande e dividida pelas linhas, mantendo acorde com letra`() {
        val c = song(1, 12)
        val cols = SheetColumns.split(c, 3)
        assertEquals(3, cols.size)
        assertEquals(lyrics(c), cols.flatMap { lyrics(it) })
        assertEquals("Parte 1", cols[0].sections[0].label)
        assertEquals(null, cols[1].sections[0].label)
        cols.flatMap { it.sections.flatMap { s -> s.lines } }.filterIsInstance<ChordLyricLine>().forEach {
            assertTrue(it.hasChords && it.hasLyrics)
        }
    }

    @Test
    fun `nunca passa do numero de colunas`() {
        val c = song(7, 3)
        for (n in 2..3) {
            val cols = SheetColumns.split(c, n)
            assertTrue(cols.size <= n)
            assertEquals(lyrics(c), cols.flatMap { lyrics(it) })
        }
    }
}

class SheetColumnsTabsTest {
    @Test
    fun `tablaturas saem e secao so de tablatura some`() {
        val c = ChordSheetTextParser.parse(
            "[Tab - Intro]\nE|-----0-----|\nB|---1---1---|\n\n[Primeira Parte]\nG        D\nletra\nE|---3---|\nC        G\nmais letra"
        ).content
        val out = SheetColumns.withoutTabs(c)
        assertEquals(listOf("Primeira Parte"), out.sections.map { it.label })
        assertTrue(out.sections.flatMap { it.lines }.none { it is TabLine })
        assertEquals(2, out.sections[0].lines.count { it is ChordLyricLine && it.hasLyrics })
    }
}
