package com.augusto.cifras.domain.music

import org.junit.Assert.assertEquals
import org.junit.Test

class DegreesTest {
    @Test
    fun chordsOfGMajor() {
        assertEquals("I", Degrees.ofChord("G", "G"))
        assertEquals("IV", Degrees.ofChord("C", "G"))
        assertEquals("VIm", Degrees.ofChord("Em", "G"))
        assertEquals("V7", Degrees.ofChord("D7", "G"))
        assertEquals("V/VII", Degrees.ofChord("D/F#", "G"))
        assertEquals("IIm7", Degrees.ofChord("Am7", "G"))
    }

    @Test
    fun borrowedChordsKeepTheirSpelling() {
        assertEquals("bVII", Degrees.ofChord("Bb", "C"))
        assertEquals("#IVm7(b5)", Degrees.ofChord("F#m7(b5)", "C"))
        assertEquals("bVI", Degrees.ofChord("Ab", "C"))
    }

    @Test
    fun minorKeyUsesRelativeMajor() {
        assertEquals("VIm", Degrees.ofChord("Am", "Am"))
        assertEquals("I", Degrees.ofChord("C", "Am"))
        assertEquals("IIIm", Degrees.ofChord("F#m", "Bm"))
    }

    @Test
    fun unknownChordIsNull() {
        assertEquals(null, Degrees.ofChord("N.C.", "C"))
        assertEquals(null, Degrees.ofChord("C", "xyz"))
    }
}
