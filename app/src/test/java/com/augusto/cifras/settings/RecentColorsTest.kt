package com.augusto.cifras.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentColorsTest {
    @Test
    fun newestComesFirstWithoutRepeatsAndKeepsThree() {
        var recent = emptyList<Long>()
        for (c in listOf(1L, 2L, 3L, 2L, 4L)) recent = recentWith(recent, c)
        assertEquals(listOf(4L, 2L, 3L), recent)
    }

    @Test
    fun colorsSurviveSaving() {
        val colors = listOf(0xFFE65100, 0xFF1565C0, 0xFF000000)
        assertEquals(colors, decodeColors(encodeColors(colors)))
        assertEquals(emptyList<Long>(), decodeColors(null))
        assertEquals(listOf(0xFF00FF00), decodeColors("zz,ff00ff00,"))
    }
}
