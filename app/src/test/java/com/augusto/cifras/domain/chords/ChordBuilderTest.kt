package com.augusto.cifras.domain.chords

import com.augusto.cifras.domain.chords.ChordBuilder.Alteration
import com.augusto.cifras.domain.chords.ChordBuilder.Quality
import com.augusto.cifras.domain.chords.ChordBuilder.Seventh
import org.junit.Assert.assertEquals
import org.junit.Test

class ChordBuilderTest {

    private fun check(b: ChordBuilder, symbol: String, intervals: List<Int>) {
        assertEquals(symbol, b.symbol)
        assertEquals(symbol, intervals, ChordFormulas.of(b.symbol)!!.intervals)
    }

    @Test
    fun `intervalos se somam e saem ao tocar de novo`() {
        var b = ChordBuilder(root = "D")
        b = b.toggleSeventh(Seventh.MENOR)
        check(b, "D7", listOf(0, 4, 7, 10))
        b = b.toggleNinth(Alteration.BEMOL)
        check(b, "D7(9-)", listOf(0, 4, 7, 10, 13))
        b = b.toggleNinth(Alteration.BEMOL)
        check(b, "D7", listOf(0, 4, 7, 10))
        b = b.toggleSeventh(Seventh.MAIOR)
        check(b, "D7M", listOf(0, 4, 7, 11))
        b = b.withQuality(Quality.MENOR)
        check(b, "Dm7M", listOf(0, 3, 7, 11))
        b = b.toggleSeventh(Seventh.MAIOR).toggleSixth().toggleNinth(Alteration.JUSTA)
        check(b, "Dm6(9)", listOf(0, 3, 7, 9, 14))
    }

    @Test
    fun `dissonantes e baixo`() {
        check(ChordBuilder("F#", Quality.MEIO_DIMINUTO), "F#m7(b5)", listOf(0, 3, 6, 10))
        check(ChordBuilder("B", Quality.DIMINUTO), "Bº", listOf(0, 3, 6))
        check(ChordBuilder("B", Quality.DIMINUTO, Seventh.MENOR), "Bº7", listOf(0, 3, 6, 9))
        check(ChordBuilder("C", Quality.AUMENTADO), "C5+", listOf(0, 4, 8))
        check(ChordBuilder("C", Quality.AUMENTADO, Seventh.MENOR), "C7(5+)", listOf(0, 4, 8, 10))
        check(ChordBuilder("G", Quality.SUS4, Seventh.MENOR, ninth = Alteration.JUSTA), "G7(4,9)", listOf(0, 5, 7, 10, 14))
        check(ChordBuilder("G", Quality.SUS4), "G4", listOf(0, 5, 7))
        check(ChordBuilder("A", Quality.SUS2), "Asus2", listOf(0, 2, 7))
        check(ChordBuilder("C", seventh = Seventh.MENOR, thirteenth = Alteration.JUSTA), "C7(13)", listOf(0, 4, 7, 10, 21))
        check(ChordBuilder("C", seventh = Seventh.MENOR, eleventh = Alteration.SUSTENIDO), "C7(11+)", listOf(0, 4, 7, 10, 18))
        assertEquals("D7M/F#", ChordBuilder("D", seventh = Seventh.MAIOR).withBass("F#").symbol)
        assertEquals("D", ChordBuilder("D").withBass("D").symbol)
        // Tocar de novo numa qualidade especial volta para maior.
        assertEquals(Quality.MAIOR, ChordBuilder(quality = Quality.DIMINUTO).withQuality(Quality.DIMINUTO).quality)
    }
}
