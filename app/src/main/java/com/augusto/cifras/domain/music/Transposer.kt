package com.augusto.cifras.domain.music

import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.SongContent

/** Como escrever as notas alteradas depois de transpor. */
enum class AccidentalPreference {
    /** Decide pelo tom de destino: tons como F, Bb, Eb e Dm usam bemóis; os demais, sustenidos. */
    AUTO,
    SHARPS,
    FLATS,
}

/**
 * Transposição de acordes. Só a fundamental e o baixo mudam; o sufixo (m7, sus4, 7(9), etc.)
 * é preservado. Símbolos que não são acordes ficam como estão.
 */
object Transposer {

    /** Tons maiores (pela altura) que se escrevem com bemóis: F, Bb, Eb, Ab, Db. F# fica com sustenido. */
    private val FLAT_MAJOR_KEYS = setOf(5, 10, 3, 8, 1)

    /** Tons menores (pela altura) que se escrevem com bemóis: Dm, Gm, Cm, Fm, Bbm, Ebm. */
    private val FLAT_MINOR_KEYS = setOf(2, 7, 0, 5, 10, 3)

    fun transposeChord(chord: Chord, steps: Int, preferFlats: Boolean): Chord {
        if (steps % 12 == 0) return chord
        return chord.copy(
            root = Note.fromSemitone(chord.root.semitone + steps, preferFlats),
            bass = chord.bass?.let { Note.fromSemitone(it.semitone + steps, preferFlats) },
        )
    }

    /** Transpõe um símbolo escrito. Se não for um acorde, devolve o texto original. */
    fun transposeSymbol(symbol: String, steps: Int, preferFlats: Boolean): String {
        if (steps % 12 == 0) return symbol
        val chord = ChordParser.parse(symbol) ?: return transposeCompound(symbol, steps, preferFlats)
        return transposeChord(chord, steps, preferFlats).toString()
    }

    /** Trata símbolos decorados como "(G", "D)", "G*" e "G/B-C". */
    private fun transposeCompound(symbol: String, steps: Int, preferFlats: Boolean): String {
        val match = Regex("^([(|*]*)(.*?)([)|*,]*)$").matchEntire(symbol) ?: return symbol
        val (prefix, core, suffix) = match.destructured
        if (core.isEmpty()) return symbol
        // "(A7(9))": o parêntese final pode pertencer ao acorde.
        if (suffix.startsWith(")") && ChordParser.parse("$core)") != null) {
            val chord = ChordParser.parse("$core)")!!
            return prefix + transposeChord(chord, steps, preferFlats).toString() + suffix.drop(1)
        }
        val parts = core.split('-')
        val transposed = parts.map { part ->
            ChordParser.parse(part)?.let { transposeChord(it, steps, preferFlats).toString() } ?: return symbol
        }
        return prefix + transposed.joinToString("-") + suffix
    }

    /** Transpõe um tom como "G", "F#m" ou "Bb". Devolve nulo se o texto não for um tom. */
    fun transposeKey(key: String?, steps: Int, preference: AccidentalPreference): String? {
        val parsed = parseKey(key) ?: return null
        // Sem transpor, o tom fica como foi escrito, igual aos acordes.
        if (steps % 12 == 0) return key
        val semitone = Math.floorMod(parsed.first.semitone + steps, 12)
        val flats = shouldUseFlats(semitone, parsed.second, preference)
        return Note.fromSemitone(semitone, flats).toString() + if (parsed.second) "m" else ""
    }

    /** Decide sustenidos ou bemóis para o tom de destino. */
    fun preferFlatsFor(originalKey: String?, steps: Int, preference: AccidentalPreference): Boolean {
        when (preference) {
            AccidentalPreference.SHARPS -> return false
            AccidentalPreference.FLATS -> return true
            AccidentalPreference.AUTO -> Unit
        }
        val parsed = parseKey(originalKey) ?: return false
        val semitone = Math.floorMod(parsed.first.semitone + steps, 12)
        return shouldUseFlats(semitone, parsed.second, preference)
    }

    private fun shouldUseFlats(semitone: Int, minor: Boolean, preference: AccidentalPreference): Boolean =
        when (preference) {
            AccidentalPreference.SHARPS -> false
            AccidentalPreference.FLATS -> true
            AccidentalPreference.AUTO -> if (minor) semitone in FLAT_MINOR_KEYS else semitone in FLAT_MAJOR_KEYS
        }

    /** Lê um tom: nota + "m" opcional. Ex.: "Am" -> (A, menor). */
    fun parseKey(key: String?): Pair<Note, Boolean>? {
        val k = key?.trim().orEmpty()
        if (k.isEmpty()) return null
        val minor = k.length > 1 && k.endsWith("m")
        val note = Note.parse(if (minor) k.dropLast(1) else k) ?: return null
        return note to minor
    }

    /** Transpõe todos os acordes de uma cifra, preservando letra, seções e tablaturas. */
    fun transposeContent(content: SongContent, steps: Int, preferFlats: Boolean): SongContent {
        if (steps % 12 == 0) return content
        return content.copy(
            sections = content.sections.map { section ->
                section.copy(
                    lines = section.lines.map { line ->
                        if (line is ChordLyricLine) {
                            line.copy(segments = line.segments.map { seg ->
                                seg.copy(chord = seg.chord?.let { transposeSymbol(it, steps, preferFlats) })
                            })
                        } else line
                    }
                )
            }
        )
    }

    /** Normaliza um deslocamento para a faixa -6..+6, a mais curta entre subir e descer. */
    fun normalizeSteps(steps: Int): Int {
        val m = Math.floorMod(steps, 12)
        return if (m > 6) m - 12 else m
    }
}
