package com.augusto.cifras.domain.chords

import com.augusto.cifras.domain.music.Chord
import com.augusto.cifras.domain.music.ChordParser

/**
 * As notas de um acorde, em semitons a partir da fundamental.
 *
 * [intervals] traz cada nota uma vez, em ordem crescente, podendo passar da oitava (9ª = 14,
 * 11ª = 17, 13ª = 21). [optional] marca as notas que podem ficar de fora num desenho de
 * violão sem descaracterizar o acorde (em geral a 5ª justa).
 */
data class ChordFormula(
    val root: Int,
    val intervals: List<Int>,
    val bass: Int?,
    val optional: Set<Int> = emptySet(),
) {
    /** Classes de altura (0 a 11) de todas as notas, inclusive o baixo. */
    val pitchClasses: Set<Int>
        get() = intervals.map { Math.floorMod(root + it, 12) }.toSet() + listOfNotNull(bass)

    /** Nota mais grave: o baixo indicado depois da barra, ou a fundamental. */
    val lowest: Int get() = bass ?: root

    /** Classes de altura que um desenho precisa conter. */
    val required: Set<Int>
        get() = intervals.filter { it !in optional }.map { Math.floorMod(root + it, 12) }.toSet() +
            listOfNotNull(bass)
}

/**
 * Traduz um símbolo de acorde (notação popular brasileira e internacional) em notas.
 *
 * Exemplos: C, Cm, C7, C7M, Cmaj7, Cm7(b5), Cº, C°7, Cø, C+, C5+, C6, C6(9), C6/9, C7(9),
 * C7(9-), C7(b9), C7(#9), C9, Cm9, C(9), Cadd9, C2, C4, Csus4, C7(4), C7/4, C7(11), C7(#11),
 * C7(13), C7(b13), C13, C5, C/E, D7M/F#.
 */
object ChordFormulas {

    fun of(symbol: String): ChordFormula? = ChordParser.parse(symbol)?.let(::of)

    fun of(chord: Chord): ChordFormula {
        val s = chord.suffix.replace('♯', '#').replace('♭', 'b').replace("Δ", "maj7")
        var third: Int? = 4
        var fifth: Int? = 7
        var seventh: Int? = null
        var sixth = false
        var dim = false
        var impliedMajorSeventh = false
        var powerChord = false
        val extensions = sortedSetOf<Int>()
        // 9, 11 ou 13 soltos (fora de parênteses e sem "add") implicam a 7ª.
        var needsSeventh = false

        var i = 0
        // Qualidade, no começo do sufixo.
        when {
            s.startsWith("maj") -> { impliedMajorSeventh = true; i = 3 }
            s.startsWith("min") -> { third = 3; i = 3 }
            s.startsWith("dim") -> { third = 3; fifth = 6; dim = true; i = 3 }
            s.startsWith("aug") -> { fifth = 8; i = 3 }
            s.startsWith("m") -> { third = 3; i = 1 }
            s.startsWith("M") && !s.startsWith("M7") -> { i = 1 } // "CM" = maior
            s.startsWith("º") || s.startsWith("°") -> { third = 3; fifth = 6; dim = true; i = 1 }
            s.startsWith("ø") -> { third = 3; fifth = 6; seventh = 10; i = 1 }
            s.startsWith("+") -> { fifth = 8; i = 1 }
            s.startsWith("-") && s.length > 1 && !s[1].isDigit() -> { third = 3; i = 1 }
            s == "-" -> { third = 3; i = 1 }
        }
        if (impliedMajorSeventh && (i >= s.length || !s[i].isDigit())) seventh = 11

        var depth = 0
        var mode = Mode.NORMAL
        while (i < s.length) {
            val c = s[i]
            when {
                c == '(' -> { depth++; i++ }
                c == ')' -> { depth--; i++ }
                c == '/' || c == ',' || c == '.' -> i++
                s.startsWith("sus", i) -> { mode = Mode.SUS; i += 3; if (i >= s.length || !s[i].isDigit()) { third = null; extensions += 5 } }
                s.startsWith("add", i) -> { mode = Mode.ADD; i += 3 }
                s.startsWith("omit", i) -> { mode = Mode.OMIT; i += 4 }
                s.startsWith("no", i) -> { mode = Mode.OMIT; i += 2 }
                s.startsWith("alt", i) -> { seventh = seventh ?: 10; extensions += 13; extensions += 20; fifth = null; i += 3 }
                s.startsWith("maj", i) -> { impliedMajorSeventh = true; i += 3 }
                s.startsWith("dim", i) || c == 'º' || c == '°' -> {
                    third = 3; fifth = 6; dim = true; i += if (c == 'd') 3 else 1
                }
                s.startsWith("aug", i) -> { fifth = 8; i += 3 }
                c == 'M' -> { seventh = 11; i++ } // 7M, M7
                c == 'm' -> { third = 3; i++ }
                c == '#' || c == 'b' || c == '+' || c == '-' || c.isDigit() -> {
                    // Número com acidente antes (b9, #11) ou depois (9-, 5+, 13-).
                    var acc = 0
                    var j = i
                    if (s[j] == '#' || s[j] == '+') { acc = 1; j++ } else if (s[j] == 'b' || s[j] == '-') { acc = -1; j++ }
                    val start = j
                    while (j < s.length && s[j].isDigit()) j++
                    if (start == j) {
                        // "+" ou "-" sozinhos: aumentado/sem efeito.
                        if (acc == 1) fifth = 8
                        i = j
                        continue
                    }
                    val n = s.substring(start, j).toInt()
                    if (j < s.length && (s[j] == '+' || s[j] == '-') && acc == 0) {
                        val next = s.getOrNull(j + 1)
                        // "7+" é 7ª maior; "9-", "5+" alteram a nota.
                        if (!(n == 7 && s[j] == '+') || next?.isDigit() == true) {
                            acc = if (s[j] == '+') 1 else -1
                        } else {
                            seventh = 11
                            i = j + 1
                            continue
                        }
                        j++
                    }
                    when (mode) {
                        Mode.OMIT -> when (n) {
                            3 -> third = null
                            5 -> fifth = null
                            else -> extensions -= degree(n)
                        }
                        Mode.SUS -> when (n) {
                            2 -> { third = null; extensions += 2 }
                            else -> { third = null; extensions += 5 }
                        }
                        Mode.ADD -> extensions += degree(n) + acc
                        Mode.NORMAL -> when (n) {
                            7 -> if (seventh != 11) seventh = if (impliedMajorSeventh) 11 else if (dim) 9 else 10
                            6 -> if (acc == 0) sixth = true else extensions += 8
                            5 -> when {
                                acc != 0 -> fifth = 7 + acc
                                else -> { powerChord = true }
                            }
                            4 -> { third = null; extensions += 5 }
                            2 -> extensions += 2
                            3 -> {}
                            9, 11, 13 -> {
                                extensions += degree(n) + acc
                                if (n == 11 && acc == 0 && depth == 0) third = third.takeIf { it == 3 }
                                if (depth == 0 && acc == 0) needsSeventh = true
                            }
                            else -> {}
                        }
                    }
                    mode = if (mode == Mode.SUS) Mode.NORMAL else mode
                    i = j
                }
                else -> i++
            }
        }

        if (needsSeventh && seventh == null && !sixth) {
            seventh = if (impliedMajorSeventh) 11 else if (dim) 9 else 10
        }
        if (impliedMajorSeventh && seventh == null) seventh = 11
        if (powerChord && seventh == null && extensions.isEmpty() && !sixth) third = null
        // 11 e 13 "cheios" levam a 9ª, que pode faltar no violão.
        val optional = mutableSetOf<Int>()

        val all = sortedSetOf(0)
        third?.let { all += it }
        fifth?.let { all += it }
        if (sixth) all += 9
        seventh?.let { all += it }
        all += extensions
        // Sem repetir a mesma classe de altura (por exemplo, 6ª e 13ª).
        val seen = mutableSetOf<Int>()
        val intervals = all.filter { seen.add(it % 12) }

        if (fifth == 7 && intervals.size >= 4) optional += 7
        if (fifth == 7 && extensions.any { it >= 13 } && intervals.size >= 5) optional += 7
        val bass = chord.bass?.semitone?.takeIf { it != chord.root.semitone }
        return ChordFormula(chord.root.semitone, intervals, bass, optional)
    }

    private fun degree(n: Int): Int = when (n) {
        2, 9 -> if (n == 2) 2 else 14
        4, 11 -> if (n == 4) 5 else 17
        6, 13 -> if (n == 6) 9 else 21
        3 -> 4
        5 -> 7
        7 -> 10
        else -> 0
    }

    private enum class Mode { NORMAL, SUS, ADD, OMIT }
}
