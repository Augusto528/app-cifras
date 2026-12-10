package com.augusto.cifras.domain.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordParserTest {

    @Test
    fun parsesCommonChords() {
        val cases = mapOf(
            "C" to Triple("C", "", null),
            "Am" to Triple("A", "m", null),
            "G7" to Triple("G", "7", null),
            "F#m7" to Triple("F#", "m7", null),
            "Bb" to Triple("Bb", "", null),
            "C/E" to Triple("C", "", "E"),
            "D/F#" to Triple("D", "", "F#"),
            "C7M" to Triple("C", "7M", null),
            "Cmaj7" to Triple("C", "maj7", null),
            "Bm7(b5)" to Triple("B", "m7(b5)", null),
            "Esus4" to Triple("E", "sus4", null),
            "Dsus2" to Triple("D", "sus2", null),
            "C°" to Triple("C", "°", null),
            "Bº" to Triple("B", "º", null),
            "Cdim7" to Triple("C", "dim7", null),
            "Gaug" to Triple("G", "aug", null),
            "C5+" to Triple("C", "5+", null),
            "Cadd9" to Triple("C", "add9", null),
            "A7(9)" to Triple("A", "7(9)", null),
            "E7(#9)" to Triple("E", "7(#9)", null),
            "C6/9" to Triple("C", "6/9", null),
            "Am7/G" to Triple("A", "m7", "G"),
            "Ebm" to Triple("Eb", "m", null),
            "G♯m" to Triple("G#", "m", null),
        )
        for ((symbol, expected) in cases) {
            val chord = ChordParser.parse(symbol)
            requireNotNull(chord) { "Deveria reconhecer $symbol" }
            assertEquals(symbol, expected.first, chord.root.toString())
            assertEquals(symbol, expected.second, chord.suffix)
            assertEquals(symbol, expected.third, chord.bass?.toString())
        }
    }

    @Test
    fun rejectsWords() {
        listOf("Eu", "Amor", "Deus", "Cada", "Bem", "Agora", "Ela", "Dia", "A(", "C/", "Gente", "H", "")
            .forEach { assertNull("Não deveria reconhecer '$it'", ChordParser.parse(it)) }
    }

    @Test
    fun noteSemitones() {
        assertEquals(0, Note.parse("C")!!.semitone)
        assertEquals(1, Note.parse("C#")!!.semitone)
        assertEquals(1, Note.parse("Db")!!.semitone)
        assertEquals(11, Note.parse("Cb")!!.semitone)
        assertEquals(0, Note.parse("B#")!!.semitone)
        assertEquals("Bb", Note.fromSemitone(10, preferFlats = true).toString())
        assertEquals("A#", Note.fromSemitone(10, preferFlats = false).toString())
    }

    @Test
    fun chordToStringRoundTrip() {
        listOf("F#m7", "C/E", "Bm7(b5)", "C6/9", "Am7/G").forEach {
            assertEquals(it, ChordParser.parse(it).toString())
        }
    }

    @Test
    fun minorDetection() {
        assertTrue(ChordParser.parse("Am7")!!.isMinor)
        assertFalse(ChordParser.parse("Cmaj7")!!.isMinor)
        assertFalse(ChordParser.parse("C7M")!!.isMinor)
    }
}
