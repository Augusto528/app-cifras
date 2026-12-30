package com.augusto.cifras.domain.music

import com.augusto.cifras.importer.text.ChordSheetFormatter
import com.augusto.cifras.importer.text.ChordSheetTextParser
import org.junit.Assert.assertEquals
import org.junit.Test

class TransposerTest {

    private fun t(symbol: String, steps: Int, flats: Boolean = false) =
        Transposer.transposeSymbol(symbol, steps, flats)

    @Test
    fun examplesFromThePlan() {
        assertEquals("D", t("C", 2))
        assertEquals("Bm", t("Am", 2))
        assertEquals("A7", t("G7", 2))
        assertEquals("G#m7", t("F#m7", 2))
        assertEquals("D/F#", t("C/E", 2))
    }

    @Test
    fun preservesChordStructure() {
        assertEquals("Dsus4", t("Csus4", 2))
        assertEquals("C#°", t("C°", 1))
        assertEquals("Bm7(b5)", t("Am7(b5)", 2))
        assertEquals("E7(#9)", t("D7(#9)", 2))
        assertEquals("D6/9", t("C6/9", 2))
        assertEquals("Gaug", t("Faug", 2))
        assertEquals("Fmaj7", t("Ebmaj7", 2))
        assertEquals("A7M", t("G7M", 2))
    }

    @Test
    fun flatsAndSharps() {
        assertEquals("Bb", t("A", 1, flats = true))
        assertEquals("A#", t("A", 1, flats = false))
        assertEquals("Eb/G", t("D/F#", 1, flats = true))
        assertEquals("C", t("B", 1))
        assertEquals("B", t("C", -1))
        assertEquals("C", t("C", 12))
    }

    @Test
    fun decoratedSymbols() {
        assertEquals("(A", t("(G", 2))
        assertEquals("E)", t("D)", 2))
        assertEquals("A/C#-D", t("G/B-C", 2))
        assertEquals("|", t("|", 2))
        assertEquals("(2x)", t("(2x)", 2))
        assertEquals("B7(9)", t("A7(9)", 2))
        assertEquals("(B7(9))", t("(A7(9))", 2))
        assertEquals("E7(9-)", t("D7(9-)", 2))
        assertEquals("E7M/G#", t("D7M/F#", 2))
    }

    @Test
    fun keys() {
        assertEquals("Bb", Transposer.transposeKey("A", 1, AccidentalPreference.AUTO))
        assertEquals("F#", Transposer.transposeKey("E", 2, AccidentalPreference.AUTO))
        assertEquals("Gb", Transposer.transposeKey("E", 2, AccidentalPreference.FLATS))
        assertEquals("Dm", Transposer.transposeKey("Cm", 2, AccidentalPreference.AUTO))
        assertEquals("C#m", Transposer.transposeKey("Bm", 2, AccidentalPreference.AUTO))
    }

    @Test
    fun preferFlatsFollowsTargetKey() {
        assertEquals(true, Transposer.preferFlatsFor("C", 5, AccidentalPreference.AUTO))  // F
        assertEquals(false, Transposer.preferFlatsFor("C", 2, AccidentalPreference.AUTO)) // D
        assertEquals(true, Transposer.preferFlatsFor("C", 2, AccidentalPreference.FLATS))
    }

    @Test
    fun lyricsAreNeverChanged() {
        val sheet = "G           D\nE eu fui embora\nAm\nA casa caiu"
        val content = ChordSheetTextParser.parse(sheet).content
        val transposed = Transposer.transposeContent(content, 2, preferFlats = false)
        val text = ChordSheetFormatter.format(transposed)
        assertEquals("A           E\nE eu fui embora\nBm\nA casa caiu", text)
    }

    @Test
    fun normalizeSteps() {
        assertEquals(0, Transposer.normalizeSteps(12))
        assertEquals(-1, Transposer.normalizeSteps(11))
        assertEquals(6, Transposer.normalizeSteps(6))
        assertEquals(-5, Transposer.normalizeSteps(-5))
    }

    @Test
    fun keyWithoutTranspositionStaysAsWritten() {
        assertEquals("Gb", Transposer.transposeKey("Gb", 0, AccidentalPreference.AUTO))
        assertEquals("D#m", Transposer.transposeKey("D#m", 12, AccidentalPreference.FLATS))
    }
}
