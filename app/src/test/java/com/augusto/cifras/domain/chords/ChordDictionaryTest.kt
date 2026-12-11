package com.augusto.cifras.domain.chords

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordDictionaryTest {

    private fun intervals(symbol: String) = ChordFormulas.of(symbol)!!.intervals

    @Test
    fun `notacao brasileira vira as notas certas`() {
        assertEquals(listOf(0, 4, 7), intervals("C"))
        assertEquals(listOf(0, 3, 7), intervals("Cm"))
        assertEquals(listOf(0, 4, 7, 10), intervals("C7"))
        assertEquals(listOf(0, 4, 7, 11), intervals("C7M"))
        assertEquals(listOf(0, 4, 7, 11), intervals("Cmaj7"))
        assertEquals(listOf(0, 4, 7, 11), intervals("C7+"))
        assertEquals(listOf(0, 3, 6, 10), intervals("Cm7(b5)"))
        assertEquals(listOf(0, 3, 6, 10), intervals("Cø"))
        assertEquals(listOf(0, 3, 6, 9), intervals("C°7"))
        assertEquals(listOf(0, 3, 6), intervals("Cº"))
        assertEquals(listOf(0, 4, 8), intervals("C5+"))
        assertEquals(listOf(0, 4, 8), intervals("C+"))
        assertEquals(listOf(0, 4, 7, 10, 14), intervals("C7(9)"))
        assertEquals(listOf(0, 4, 7, 10, 14), intervals("C9"))
        assertEquals(listOf(0, 4, 7, 10, 13), intervals("C7(9-)"))
        assertEquals(listOf(0, 4, 7, 10, 13), intervals("C7(b9)"))
        assertEquals(listOf(0, 4, 7, 10, 15), intervals("C7(#9)"))
        assertEquals(listOf(0, 4, 7, 14), intervals("C(9)"))
        assertEquals(listOf(0, 4, 7, 14), intervals("Cadd9"))
        assertEquals(listOf(0, 4, 7, 9, 14), intervals("C6(9)"))
        assertEquals(listOf(0, 4, 7, 9, 14), intervals("C6/9"))
        assertEquals(listOf(0, 5, 7), intervals("C4"))
        assertEquals(listOf(0, 5, 7), intervals("Csus4"))
        assertEquals(listOf(0, 5, 7, 10), intervals("C7(4)"))
        assertEquals(listOf(0, 4, 7, 10, 18), intervals("C7(#11)"))
        assertEquals(listOf(0, 4, 7, 10, 20), intervals("C7(b13)"))
        assertEquals(listOf(0, 7), intervals("C5"))
        assertEquals(listOf(0, 3, 7, 11), intervals("Cm7M"))
    }

    @Test
    fun `baixo depois da barra`() {
        val f = ChordFormulas.of("D7M/F#")!!
        assertEquals(2, f.root)
        assertEquals(6, f.bass)
        assertEquals(6, f.lowest)
    }

    @Test
    fun `desenhos abertos conhecidos`() {
        val expected = mapOf(
            "C" to "x32010", "G" to "320003", "D" to "xx0232", "A" to "x02220", "E" to "022100",
            "Am" to "x02210", "Em" to "022000", "Dm" to "xx0231", "F" to "133211", "A7" to "x02020",
            "E7" to "020100", "D7" to "xx0212", "G7" to "320001", "Am7" to "x02010", "G7M" to "320002",
            "Bm" to "x24432", "C/E" to "032010", "G/B" to "x20003",
        )
        for ((symbol, shape) in expected) {
            val first = GuitarVoicer.voicings(ChordFormulas.of(symbol)!!).first()
            assertEquals(symbol, shape, first.toString())
        }
    }

    @Test
    fun `todo desenho tem as notas obrigatorias e o baixo certo`() {
        val symbols = listOf(
            "A7", "D7(9)", "D7(9-)", "G7M", "E7(9)", "D7M/F#", "Cm7(b5)", "Bº", "C6(9)", "Bb7M",
            "F#m7", "Ab", "Eb7(13)", "C#m7(b5)", "G7(4)", "B7(#9)", "F/A", "Gm6", "A5",
        )
        for (s in symbols) {
            val f = ChordFormulas.of(s)
            assertNotNull(s, f)
            val voicings = GuitarVoicer.voicings(f!!)
            assertTrue("$s sem desenho", voicings.isNotEmpty())
            for (v in voicings) {
                val notes = v.frets.withIndex().filter { it.value >= 0 }
                    .map { GuitarVoicer.STANDARD_TUNING[it.index] + it.value }
                assertEquals("$s $v baixo", f.lowest, notes.first() % 12)
                assertTrue("$s $v notas", notes.map { it % 12 }.toSet().containsAll(f.required))
                val fretted = v.fretted
                if (fretted.isNotEmpty()) assertTrue("$s $v abertura", fretted.max() - fretted.min() <= 3)
            }
        }
    }

    @Test
    fun `teclado com baixo abaixo do acorde, notas uma vez, centralizado em duas oitavas`() {
        val v = KeyboardVoicer.voicing(ChordFormulas.of("C/E")!!)
        assertEquals(52, v.bassNote)
        assertEquals(listOf(60, 67), v.notes)
        val d = KeyboardVoicer.voicing(ChordFormulas.of("D7(9)")!!)
        assertEquals(listOf(50, 52, 54, 57, 60), d.notes)
        for (s in listOf("C", "B", "F#m7", "A7(13)", "Bb7M/D", "G7(4)", "E7(#9)", "Ab", "C#m7(b5)")) {
            val k = KeyboardVoicer.voicing(ChordFormulas.of(s)!!)
            assertTrue(s, k.all.all { it in KeyboardVoicer.RANGE })
            assertEquals(s, k.all.size, k.all.map { it % 12 }.toSet().size)
        }
    }

    @Test
    fun `pestana detectada`() {
        val f = GuitarVoicer.voicings(ChordFormulas.of("F")!!).first()
        assertEquals(0..5, f.barre)
        val c = GuitarVoicer.voicings(ChordFormulas.of("C")!!).first()
        assertEquals(null, c.barre)
    }
}

class SongChordsTest {
    @Test
    fun `acordes da cifra sem repetir e sem simbolos soltos`() {
        val content = com.augusto.cifras.importer.text.ChordSheetTextParser.parse(
            "G        D/F#    Em\nlinha um\nA7(9)      G\nlinha dois"
        ).content
        assertEquals(listOf("G", "D/F#", "Em", "A7(9)"), SongChords.of(content))
        assertEquals("A7(9)", SongChords.clean("(A7(9))"))
        assertEquals(null, SongChords.clean("|"))
        assertEquals(null, SongChords.clean("(2x)"))
    }
}
