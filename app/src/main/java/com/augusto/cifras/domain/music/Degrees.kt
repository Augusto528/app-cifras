package com.augusto.cifras.domain.music

import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.SongContent

/**
 * Graus dos acordes no campo harmônico do tom: em Sol, C vira "IV", Em vira "VIm" e
 * D/F# vira "V/VII". O sufixo do acorde é mantido (G7 em Dó = "V7").
 */
object Degrees {
    private val ROMAN = listOf("I", "II", "III", "IV", "V", "VI", "VII")

    /** Distância em semitons de cada grau da escala maior. */
    private val MAJOR_STEPS = listOf(0, 2, 4, 5, 7, 9, 11)

    /** Grau de uma nota no tom; fora da escala, ganha b ou # ("bVII", "#IV"). */
    fun ofNote(note: Note, tonic: Note): String {
        val interval = Math.floorMod(note.semitone - tonic.semitone, 12)
        val exact = MAJOR_STEPS.indexOf(interval)
        if (exact >= 0) return ROMAN[exact]
        // Notas fora da escala: usa o grau pela letra, para respeitar a grafia (Bb em Dó = bVII).
        val letterDegree = Math.floorMod(LETTERS.indexOf(note.letter) - LETTERS.indexOf(tonic.letter), 7)
        val diff = normalize(interval - MAJOR_STEPS[letterDegree])
        return when (diff) {
            -1 -> "b" + ROMAN[letterDegree]
            1 -> "#" + ROMAN[letterDegree]
            // Grafia estranha (ex.: dobrado sustenido): escolhe o bemol do grau de cima.
            else -> "b" + ROMAN[(MAJOR_STEPS.indexOfFirst { it > interval }).let { if (it < 0) 0 else it }]
        }
    }

    /** O acorde em graus, ou nulo quando não é um acorde reconhecido. */
    fun ofChord(symbol: String, key: String): String? {
        val tonic = tonicOf(key) ?: return null
        val chord = ChordParser.parse(symbol) ?: return null
        val bass = chord.bass?.let { "/" + ofNote(it, tonic) }.orEmpty()
        return ofNote(chord.root, tonic) + chord.suffix + bass
    }

    /** Tônica do tom ("Am" usa a relativa maior, Dó, para os graus ficarem como no campo maior). */
    fun tonicOf(key: String): Note? {
        val chord = ChordParser.parse(key) ?: return null
        return if (chord.isMinor) Note.fromSemitone(chord.root.semitone + 3, chord.root.accidental == Accidental.FLAT || chord.root.letter in "DGCF")
        else chord.root
    }

    /** Troca os acordes de toda a cifra pelos graus; os que não forem reconhecidos ficam como estão. */
    fun applyTo(content: SongContent, key: String?): SongContent {
        if (key == null || tonicOf(key) == null) return content
        return content.copy(
            sections = content.sections.map { section ->
                section.copy(
                    lines = section.lines.map { line ->
                        if (line is ChordLyricLine) {
                            line.copy(segments = line.segments.map { seg ->
                                seg.copy(chord = seg.chord?.let { ofChord(it, key) ?: it })
                            })
                        } else line
                    }
                )
            }
        )
    }

    private const val LETTERS = "CDEFGAB"

    private fun normalize(d: Int): Int {
        val m = Math.floorMod(d, 12)
        return if (m > 6) m - 12 else m
    }
}
