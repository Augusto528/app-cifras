package com.augusto.cifras.importer.text

import com.augusto.cifras.data.repository.SongContentJson
import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.SectionType
import com.augusto.cifras.domain.model.Segment
import com.augusto.cifras.domain.model.TabLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordSheetTextParserTest {

    private val sample = """
        Tom: G
        Capo na 2ª casa

        [Intro] G  D  Em  C

        [Primeira parte]
        G           D
        Quando eu olhei pro céu
        Em              C
        Vi a estrela brilhar

        [Refrão]
        C        G/B   Am
        Canta, canta coração
        
        [Solo]
        E|-----0---3---|
        B|---1---------|
    """.trimIndent()

    @Test
    fun extractsMetadata() {
        val parsed = ChordSheetTextParser.parse(sample)
        assertEquals("G", parsed.key)
        assertEquals(2, parsed.capo)
    }

    @Test
    fun splitsSections() {
        val sections = ChordSheetTextParser.parse(sample).content.sections
        assertEquals(listOf("Intro", "Primeira parte", "Refrão", "Solo"), sections.map { it.label })
        assertEquals(
            listOf(SectionType.INTRO, SectionType.VERSE, SectionType.CHORUS, SectionType.SOLO),
            sections.map { it.type },
        )
    }

    @Test
    fun introChordsOnSameLineAsHeader() {
        val intro = ChordSheetTextParser.parse(sample).content.sections.first()
        val line = intro.lines.single() as ChordLyricLine
        assertEquals(listOf("G", "D", "Em", "C"), line.segments.mapNotNull { it.chord })
        assertFalse(line.hasLyrics)
    }

    @Test
    fun alignsChordsWithSyllables() {
        val verse = ChordSheetTextParser.parse(sample).content.sections[1]
        val first = verse.lines[0] as ChordLyricLine
        assertEquals(
            listOf(Segment("G", "Quando eu ol"), Segment("D", "hei pro céu")),
            first.segments,
        )
        val chorus = ChordSheetTextParser.parse(sample).content.sections[2].lines[0] as ChordLyricLine
        assertEquals(listOf("C", "G/B", "Am"), chorus.segments.mapNotNull { it.chord })
        assertEquals("Canta, canta coração", chorus.segments.joinToString("") { it.lyric })
    }

    @Test
    fun keepsTablature() {
        val solo = ChordSheetTextParser.parse(sample).content.sections[3]
        assertEquals(2, solo.lines.size)
        assertTrue(solo.lines.all { it is TabLine })
    }

    @Test
    fun lyricLineStartingWithChordLikeWordIsLyric() {
        assertFalse(ChordSheetTextParser.isChordLine("E eu fui embora"))
        assertFalse(ChordSheetTextParser.isChordLine("A casa caiu"))
        assertTrue(ChordSheetTextParser.isChordLine("A  E  F#m  D"))
        assertTrue(ChordSheetTextParser.isChordLine("| G | D | (2x)"))
    }

    @Test
    fun chordBeforeLyricStart() {
        val line = ChordSheetTextParser.merge("      G", "Eu vou")
        assertEquals(listOf(Segment(null, "Eu vou"), Segment("G", "")), line.segments)
    }

    @Test
    fun textWithoutHeadersKeepsAllLyrics() {
        val parsed = ChordSheetTextParser.parse("Primeira linha\nSegunda linha")
        val lines = parsed.content.sections.single().lines
        assertEquals(2, lines.size)
    }

    @Test
    fun headerDetectionForImport() {
        val text = "Asa Branca\nLuiz Gonzaga\n\nG        C\nQuando olhei a terra ardendo"
        val parsed = ChordSheetTextParser.parse(text, detectHeader = true)
        assertEquals(listOf("Asa Branca", "Luiz Gonzaga"), parsed.headerLines)
    }

    @Test
    fun formatterRoundTrip() {
        val parsed = ChordSheetTextParser.parse(sample)
        val text = ChordSheetFormatter.format(parsed.content)
        val reparsed = ChordSheetTextParser.parse(text)
        assertEquals(parsed.content, reparsed.content)
    }

    @Test
    fun jsonRoundTrip() {
        val content = ChordSheetTextParser.parse(sample).content
        assertEquals(content, SongContentJson.decode(SongContentJson.encode(content)))
    }

    @Test
    fun nonBreakingSpacesFromWebPages() {
        val nbsp = "\u00A0"
        val text = "G${nbsp}${nbsp}${nbsp}${nbsp}D/F#${nbsp}${nbsp}Em\nQuando eu olhei pro céu"
        val line = ChordSheetTextParser.parse(text).content.sections.single().lines.single() as ChordLyricLine
        assertEquals(listOf("G", "D/F#", "Em"), line.segments.mapNotNull { it.chord })
    }

    @Test
    fun inlineHeaderWithChords() {
        val section = ChordSheetTextParser.parse("Intro: G D Em C").content.sections.single()
        assertEquals(SectionType.INTRO, section.type)
        val line = section.lines.single() as ChordLyricLine
        assertEquals(listOf("G", "D", "Em", "C"), line.segments.mapNotNull { it.chord })
    }

    @Test
    fun commonBrazilianChordLines() {
        listOf(
            "D4  D  A9  E7/9  C7+  Bb7M(9)  F#m7(11)  G7/13",
            "A2/C#  E/G#  Cº  Bm7(b5)  E7(9-)  Am(7M)  Dsus4/F#",
            "G  D/F#  Em7  C9  (2x)",
            "| Am  F  | C  G |",
            // Acordes de "O Pato" que apareciam como letra.
            "A7  D7(9)  D7(9-)  G7M  E7(9)  D7M/F#",
        ).forEach { assertTrue(it, ChordSheetTextParser.isChordLine(it)) }
    }

    @Test
    fun readsSharpAndFlatKeys() {
        for (key in listOf("F#", "C#m", "Bb", "G", "Am")) {
            assertEquals(key, ChordSheetTextParser.parse("Tom: $key\nG  D\nletra").key)
            assertEquals(key, ChordSheetTextParser.parse("Tom: $key (forma dos acordes)\nG  D\nletra").key)
        }
    }
}
