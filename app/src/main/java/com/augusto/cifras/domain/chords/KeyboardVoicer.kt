package com.augusto.cifras.domain.chords

/** Notas de um acorde no teclado, em MIDI (60 = Dó central), da mais grave para a mais aguda. */
data class KeyboardVoicing(val notes: List<Int>, val bassNote: Int?) {
    val all: List<Int> get() = listOfNotNull(bassNote) + notes
}

object KeyboardVoicer {
    /** Acorde em posição fundamental a partir do Dó3 (MIDI 48..59), com o baixo abaixo. */
    fun voicing(formula: ChordFormula): KeyboardVoicing {
        val rootMidi = 48 + formula.root
        val notes = formula.intervals.map { rootMidi + it }.sorted()
        val bass = formula.bass?.let { b ->
            var m = 36 + b
            while (m >= rootMidi) m -= 12
            m
        }
        return KeyboardVoicing(notes, bass)
    }
}
