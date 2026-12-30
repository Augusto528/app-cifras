package com.augusto.cifras.domain.music

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PitchTest {
    /** Corda com harmônicos mais fortes que a nota fundamental, como no microfone do celular. */
    private fun string(hz: Float, noise: Float = 0.01f) = FloatArray(Pitch.WINDOW) { i ->
        val t = 2 * PI * hz * i / RATE
        (0.05 * sin(t) + 0.15 * sin(2 * t + 1) + 0.1 * sin(3 * t + 2)).toFloat() + noise * (Random(i).nextFloat() - 0.5f)
    }

    @Test fun findsEveryGuitarString() {
        GuitarString.entries.forEach { s ->
            val hz = Pitch.detect(string(Pitch.hzOf(s.midi)), RATE)!!
            assertEquals(s.label, 0f, Pitch.tuning(hz, s).cents, 2f)
        }
        assertEquals(41.2f, Pitch.detect(string(41.2f), RATE)!!, 0.2f)
    }

    @Test fun saysHowFarFromTheNote() {
        val flat = Pitch.tuning(Pitch.detect(string(440f * 0.99f), RATE)!!)
        assertEquals("A", flat.note)
        assertEquals(-17.4f, flat.cents, 1f)
        assertEquals("E", Pitch.tuning(Pitch.hzOf(40)).note)
    }

    @Test fun silenceAndNoiseHaveNoNote() {
        assertNull(Pitch.detect(FloatArray(Pitch.WINDOW), RATE))
        assertNull(Pitch.detect(FloatArray(Pitch.WINDOW) { Random(it).nextFloat() - 0.5f }, RATE))
    }

    private companion object { const val RATE = 44_100 }
}
