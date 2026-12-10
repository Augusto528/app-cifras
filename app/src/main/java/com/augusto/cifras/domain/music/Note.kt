package com.augusto.cifras.domain.music

/** Uma nota musical como escrita: letra (A a G) e acidente. */
data class Note(val letter: Char, val accidental: Accidental = Accidental.NATURAL) {

    init {
        require(letter in 'A'..'G') { "Letra de nota inválida: $letter" }
    }

    /** Altura em semitons a partir de C (0 a 11). */
    val semitone: Int
        get() = Math.floorMod(NATURAL_SEMITONES.getValue(letter) + accidental.offset, 12)

    override fun toString(): String = "$letter${accidental.symbol}"

    companion object {
        private val NATURAL_SEMITONES = mapOf(
            'C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11,
        )

        private val SHARP_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        private val FLAT_NAMES = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")

        /** Nota com a grafia preferida para uma altura (0 a 11). */
        fun fromSemitone(semitone: Int, preferFlats: Boolean): Note {
            val name = (if (preferFlats) FLAT_NAMES else SHARP_NAMES)[Math.floorMod(semitone, 12)]
            return parse(name)!!
        }

        /** Lê uma nota como "C", "F#", "Bb", "E♭". Devolve nulo se não for uma nota. */
        fun parse(text: String): Note? {
            if (text.isEmpty() || text.length > 2) return null
            val letter = text[0]
            if (letter !in 'A'..'G') return null
            val accidental = if (text.length == 2) Accidental.fromSymbol(text[1]) ?: return null else Accidental.NATURAL
            return Note(letter, accidental)
        }
    }
}

enum class Accidental(val symbol: String, val offset: Int) {
    NATURAL("", 0),
    SHARP("#", 1),
    FLAT("b", -1);

    companion object {
        fun fromSymbol(c: Char): Accidental? = when (c) {
            '#', '♯' -> SHARP
            'b', '♭' -> FLAT
            else -> null
        }
    }
}
