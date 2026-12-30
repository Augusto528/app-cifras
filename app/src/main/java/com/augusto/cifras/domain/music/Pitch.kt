package com.augusto.cifras.domain.music

import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Afinação de um som: a nota mais próxima e quantos centésimos de semitom falta ([cents] < 0) ou sobra. */
data class Tuning(val note: String, val cents: Float)

/** Corda solta do violão na afinação padrão. */
enum class GuitarString(val label: String, val midi: Int) {
    E6("6ª E", 40), A5("5ª A", 45), D4("4ª D", 50), G3("3ª G", 55), B2("2ª B", 59), E1("1ª E", 64)
}

/** Acha a altura de um som gravado pelo microfone (algoritmo YIN). */
object Pitch {
    private const val MIN_HZ = 38f
    private const val MAX_HZ = 1200f
    private const val THRESHOLD = 0.15f
    /** Abaixo disso é silêncio ou barulho da sala. */
    private const val MIN_LEVEL = 0.004f
    private val NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    /** Amostras que [detect] precisa para chegar à nota mais grave. */
    const val WINDOW = 4096

    /** Frequência em Hz, ou nulo quando não há uma nota clara. [samples] vão de -1 a 1. */
    fun detect(samples: FloatArray, rate: Int): Float? {
        val maxLag = (rate / MIN_HZ).toInt()
        val minLag = (rate / MAX_HZ).toInt().coerceAtLeast(2)
        val window = samples.size - maxLag
        if (window < maxLag / 2) return null
        if (sqrt(samples.fold(0f) { sum, s -> sum + s * s } / samples.size) < MIN_LEVEL) return null

        // Diferença do som com ele mesmo atrasado, dividida pela média até ali: perto de zero no período.
        val diff = FloatArray(maxLag + 1)
        diff[0] = 1f
        var total = 0f
        for (lag in 1..maxLag) {
            var sum = 0f
            for (i in 0 until window) { val d = samples[i] - samples[i + lag]; sum += d * d }
            total += sum
            diff[lag] = if (total == 0f) 1f else sum * lag / total
        }
        var lag = (minLag until maxLag).firstOrNull { diff[it] < THRESHOLD } ?: return null
        while (lag + 1 < maxLag && diff[lag + 1] < diff[lag]) lag++
        // O período verdadeiro cai entre duas amostras: ajusta uma parábola nos vizinhos.
        val a = diff[lag - 1]
        val b = diff[lag]
        val c = diff[lag + 1]
        val bend = a - 2 * b + c
        return rate / (lag + if (bend == 0f) 0f else (a - c) / (2 * bend))
    }

    /** Distância de [hz] até a nota mais próxima, ou até [target] quando uma corda foi escolhida. */
    fun tuning(hz: Float, target: GuitarString? = null): Tuning {
        val midi = 69 + 12 * log2(hz / 440f)
        val note = target?.midi ?: midi.roundToInt()
        return Tuning(NAMES[Math.floorMod(note, 12)], (midi - note) * 100)
    }

    fun hzOf(midi: Int): Float = 440f * 2f.pow((midi - 69) / 12f)
}
