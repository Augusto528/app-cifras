package com.augusto.cifras.domain.chords

/**
 * Um desenho de acorde no violão: uma casa por corda, da 6ª (Mi grave) para a 1ª (Mi agudo).
 * -1 = corda não tocada, 0 = solta.
 */
data class GuitarVoicing(val frets: List<Int>) {
    val played: List<Int> get() = frets.filter { it >= 0 }
    val fretted: List<Int> get() = frets.filter { it > 0 }

    /** Casa mais baixa pressionada (1 se só houver cordas soltas). */
    val baseFret: Int get() = fretted.minOrNull() ?: 1

    /**
     * Pestana: o indicador prende várias cordas na casa mais baixa. Devolve o intervalo de
     * cordas (índices de 0 a 5) ou nulo.
     */
    val barre: IntRange?
        get() {
            val f = fretted.minOrNull() ?: return null
            val at = frets.indices.filter { frets[it] == f }
            if (at.size < 2) return null
            val from = at.first()
            val to = at.last()
            // Entre as pontas, nenhuma corda solta ou abafada (a pestana as prenderia).
            if ((from..to).any { frets[it] < f }) return null
            return from..to
        }

    override fun toString(): String = frets.joinToString("") { if (it < 0) "x" else if (it > 9) "($it)" else "$it" }
}

/** Gera desenhos de acorde para violão em afinação padrão, sem tabela fixa. */
object GuitarVoicer {

    /** Mi2, Lá2, Ré3, Sol3, Si3, Mi4 em MIDI. */
    val STANDARD_TUNING = listOf(40, 45, 50, 55, 59, 64)
    private const val MAX_FRET = 15
    private const val SPAN = 3 // até 4 casas: base..base+3

    fun voicings(formula: ChordFormula, max: Int = 6): List<GuitarVoicing> {
        val pcs = formula.pitchClasses
        val required = formula.required
        val minStrings = when {
            pcs.size <= 2 -> 2
            else -> minOf(4, maxOf(3, required.size))
        }
        val found = HashMap<List<Int>, Double>()
        for (base in 0..MAX_FRET - SPAN) {
            val options = STANDARD_TUNING.map { open ->
                buildList {
                    add(-1)
                    if (Math.floorMod(open, 12) in pcs) add(0)
                    for (f in maxOf(1, base)..base + SPAN) {
                        if (Math.floorMod(open + f, 12) in pcs) add(f)
                    }
                }
            }
            val current = IntArray(6)
            fun dfs(s: Int) {
                if (s == 6) {
                    val frets = current.toList()
                    val score = score(frets, formula, required, minStrings) ?: return
                    val old = found[frets]
                    if (old == null || score < old) found[frets] = score
                    return
                }
                for (o in options[s]) { current[s] = o; dfs(s + 1) }
            }
            dfs(0)
        }
        // Os melhores, preferindo variedade de posição no braço.
        val sorted = found.entries.sortedBy { it.value }.map { GuitarVoicing(it.key) }
        val result = mutableListOf<GuitarVoicing>()
        for (v in sorted) {
            if (result.size >= max) break
            if (result.none { similar(it, v) }) result += v
        }
        return result
    }

    private fun similar(a: GuitarVoicing, b: GuitarVoicing): Boolean =
        a.baseFret == b.baseFret && a.frets.zip(b.frets).count { (x, y) -> x != y } <= 1

    /** Pontuação (menor é melhor) ou nulo se o desenho não serve. */
    private fun score(frets: List<Int>, f: ChordFormula, required: Set<Int>, minStrings: Int): Double? {
        val playedIdx = frets.indices.filter { frets[it] >= 0 }
        if (playedIdx.size < minStrings) return null
        val notes = playedIdx.map { STANDARD_TUNING[it] + frets[it] }
        // A nota mais grave precisa ser o baixo do acorde.
        if (Math.floorMod(notes.first(), 12) != f.lowest) return null
        val pcs = notes.map { Math.floorMod(it, 12) }.toSet()
        if (!pcs.containsAll(required)) return null

        val fretted = frets.filter { it > 0 }
        if (fretted.isNotEmpty() && fretted.max() - fretted.min() > SPAN) return null
        // Cordas abafadas: só nas graves, mais no máximo uma no meio ou a 1ª.
        val firstPlayed = playedIdx.first()
        val lastPlayed = playedIdx.last()
        val innerMutes = (firstPlayed..lastPlayed).count { frets[it] < 0 }
        if (innerMutes > 1) return null
        val topMutes = 5 - lastPlayed
        if (topMutes > (if (f.pitchClasses.size <= 2) 3 else 1)) return null

        // Dedos: notas fora da casa mais baixa, mais o indicador (que pode fazer pestana).
        val low = fretted.minOrNull()
        var fingers = 0
        if (low != null) {
            val atLow = frets.indices.filter { frets[it] == low }
            val barrePossible = atLow.size > 1 &&
                (atLow.first()..atLow.last()).none { frets[it] in 0 until low }
            fingers = if (barrePossible) 1 + fretted.count { it != low } else fretted.size
            if (!barrePossible && atLow.size > 1) fingers = fretted.size
            // Pestana com cordas soltas entre as pontas não é tocável.
            if (atLow.size > 1 && !barrePossible && fretted.size > 4) return null
        }
        if (fingers > 4) return null

        val opens = frets.count { it == 0 }
        val position = low ?: 0
        val missingOptional = f.pitchClasses.count { it !in pcs }
        val bassMutes = firstPlayed
        // Fundamental dobrada no agudo ajuda o som; terça dobrada nem tanto.
        var score = 0.0
        score += position * 0.9
        score += bassMutes * 0.9
        score += innerMutes * 2.5
        score += topMutes * 1.2
        score += missingOptional * 1.2
        score -= playedIdx.size * 0.6
        score -= opens * 0.35
        val span = fretted.maxOrNull()?.minus(fretted.minOrNull() ?: 0) ?: 0
        score += span * span * 0.3
        score += fingers * 0.25
        // Corda solta junto de notas presas longe da pestana: desenho estranho.
        val maxFret = fretted.maxOrNull() ?: 0
        if (opens > 0 && maxFret > 3) score += (maxFret - 3) * 1.5
        // Abertura grande com a mão toda ocupada.
        if (fingers == 4 && span >= 3) score += 2.0
        // Nota presa mais grave que a pestana, numa casa acima dela.
        if (low != null) {
            val atLow = frets.indices.filter { frets[it] == low }
            if (atLow.size > 1 && frets.indices.any { it < atLow.first() && frets[it] > low }) score += 2.0
        }
        // Quatro dedos sem pestana é mais difícil.
        if (fingers == 4 && (low == null || frets.count { it == low } < 2)) score += 0.8
        return score
    }
}
