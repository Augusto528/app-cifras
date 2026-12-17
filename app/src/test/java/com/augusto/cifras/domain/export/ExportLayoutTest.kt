package com.augusto.cifras.domain.export

import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.Section
import com.augusto.cifras.domain.model.Segment
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.model.TabLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportLayoutTest {
    private val content = SongContent(
        sections = listOf(
            Section(label = "Intro", lines = listOf(ChordLyricLine(listOf(Segment("G", "  "), Segment("D", "  "))))),
            Section(
                label = "Verso",
                lines = listOf(
                    ChordLyricLine(listOf(Segment("G", "Quando eu "), Segment("C", "canto"))),
                    ChordLyricLine(),
                    ChordLyricLine(),
                    ChordLyricLine(listOf(Segment(null, "sem acordes aqui"))),
                    TabLine("e|--0--|"),
                ),
            ),
        ),
    )

    @Test
    fun chordsModeKeepsChordsAboveLyrics() {
        val lines = ExportLayout.lines(content, ExportMode.CHORDS)
        assertEquals(ExportLine.Section("Intro"), lines[0])
        assertTrue(lines.contains(ExportLine.Chords("G         C")))
        assertTrue(lines.contains(ExportLine.Lyrics("Quando eu canto")))
        assertTrue(lines.contains(ExportLine.Tab("e|--0--|")))
    }

    @Test
    fun lyricsModeDropsChordsTabsAndChordOnlySections() {
        val lines = ExportLayout.lines(content, ExportMode.LYRICS)
        assertEquals(
            listOf(
                ExportLine.Section("Verso"),
                ExportLine.Lyrics("Quando eu canto"),
                ExportLine.Blank,
                ExportLine.Lyrics("sem acordes aqui"),
            ),
            lines,
        )
    }

    @Test
    fun wrapsWithoutBreakingWords() {
        assertEquals(listOf("um dois", "tres"), ExportLayout.wrap("um dois tres", 8))
    }

    @Test
    fun safeFileName() {
        assertEquals("AC DC.pdf", ExportLayout.fileName("AC/DC", ExportMode.CHORDS))
        assertEquals("Hino (letra).pdf", ExportLayout.fileName("Hino", ExportMode.LYRICS))
    }

    @Test
    fun lyricsContentKeepsSectionNumbersAndDropsChords() {
        val keyed = com.augusto.cifras.domain.model.SectionFolding.keyed(content)
        val lyrics = ExportLayout.lyricsContent(keyed)
        // A intro só tem acordes e some; o verso continua com o número 1.
        assertEquals(1, lyrics.sections.size)
        assertEquals(1, lyrics.sections[0].key)
        val texts = lyrics.sections[0].lines.filterIsInstance<ChordLyricLine>().filter { !it.isBlank }
            .map { line -> line.segments.single().also { assertEquals(null, it.chord) }.lyric }
        assertEquals(listOf("Quando eu canto", "sem acordes aqui"), texts)
        assertTrue(lyrics.sections[0].lines.none { it is TabLine })
    }
}
