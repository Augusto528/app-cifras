package com.augusto.cifras.domain.chords

/** Notas de um acorde no teclado, em MIDI (60 = Dó central), da mais grave para a mais aguda. */
data class KeyboardVoicing(val notes: List<Int>, val bassNote: Int?) {
    val all: List<Int> get() = listOfNotNull(bassNote) + notes
}

object KeyboardVoicer {
    /** O teclado do diagrama: sempre duas oitavas, de Dó3 (48) a Si4 (71). */
    val RANGE = 48..71

    /**
     * Cada nota do acorde aparece uma vez, em posição fechada a partir da fundamental (com o
     * baixo logo abaixo, quando houver), na oitava que deixa o desenho mais centralizado.
     */
    fun voicing(formula: ChordFormula): KeyboardVoicing {
        val pcs = formula.intervals.map { Math.floorMod(formula.root + it, 12) }.distinct()
        // Fundamental e as demais notas subindo, cada uma na primeira altura acima da anterior.
        // A nota do baixo não se repete em cima (por exemplo, o Ré de Bb7M/D).
        val upper = pcs.drop(1).filter { it != formula.bass }.sortedBy { Math.floorMod(it - formula.root, 12) }
        fun build(bassMidi: Int?, rootMidi: Int): KeyboardVoicing {
            val notes = mutableListOf(rootMidi)
            for (pc in upper) notes += rootMidi + Math.floorMod(pc - formula.root, 12)
            return KeyboardVoicing(notes, bassMidi)
        }
        val candidates = buildList {
            for (octave in 0..2) {
                val bass = formula.bass?.let { RANGE.first + it + 12 * octave }
                val root = if (bass != null) {
                    var r = bass + Math.floorMod(formula.root - formula.bass, 12)
                    if (r == bass) r += 12
                    r
                } else {
                    RANGE.first + formula.root + 12 * octave
                }
                val v = build(bass, root)
                if (v.all.min() >= RANGE.first && v.all.max() <= RANGE.last) add(v)
            }
        }
        val center = (RANGE.first + RANGE.last) / 2.0
        return candidates.minByOrNull { v -> kotlin.math.abs((v.all.min() + v.all.max()) / 2.0 - center) }
            ?: build(formula.bass?.let { RANGE.first + it }, RANGE.first + formula.root)
    }
}
