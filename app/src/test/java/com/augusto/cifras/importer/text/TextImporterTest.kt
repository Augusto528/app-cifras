package com.augusto.cifras.importer.text

import com.augusto.cifras.domain.model.ChordLyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextImporterTest {

    private val pasted = """
        O Pato
        João Gilberto
        Tom: G
        
        [Intro] G7M  E7(9)  A7  D7(9)
        
        [Primeira Parte]
        G7M              E7(9)
            O pato vinha cantando alegremente
        A7         D7(9-)
            Quém, quém
    """.trimIndent()

    @Test
    fun readsHeaderAndMetadata() {
        val draft = TextImporter.import(pasted)
        assertEquals("O Pato", draft.title)
        assertEquals("João Gilberto", draft.artist)
        assertEquals("G", draft.key)
    }

    @Test
    fun bodyKeepsChordsAndSections() {
        val draft = TextImporter.import(pasted)
        assertTrue(draft.body.startsWith("[Intro]"))
        val content = ChordSheetTextParser.parse(draft.body).content
        assertEquals(listOf("Intro", "Primeira Parte"), content.sections.map { it.label })
        val chords = content.sections.flatMap { it.lines }.filterIsInstance<ChordLyricLine>()
            .flatMap { it.segments }.mapNotNull { it.chord }
        assertEquals(listOf("G7M", "E7(9)", "A7", "D7(9)", "G7M", "E7(9)", "A7", "D7(9-)"), chords)
    }

    @Test
    fun titleAndArtistOnOneLine() {
        val draft = TextImporter.import("Garota de Ipanema - Tom Jobim\n\nG7M\nOlha que coisa mais linda")
        assertEquals("Garota de Ipanema", draft.title)
        assertEquals("Tom Jobim", draft.artist)
    }

    @Test
    fun ignoresSiteNoise() {
        val draft = TextImporter.import("Cifra Club\nO Pato\nJoão Gilberto\n\nG\nletra")
        assertEquals("O Pato", draft.title)
    }

    @Test
    fun wholePageCopyDropsMenus() {
        val page = """
            Entrar
            Buscar
            Cifras
            Escolas
            Acordes
            O Pato
            João Gilberto
            Tom: G
            [Intro] G7M  E7(9)
            G7M              E7(9)
            O pato vinha cantando alegremente
        """.trimIndent()
        val draft = TextImporter.import(page)
        assertEquals("O Pato", draft.title)
        assertEquals("João Gilberto", draft.artist)
        assertEquals("G", draft.key)
        assertTrue(!draft.body.contains("Escolas"))
    }
}
