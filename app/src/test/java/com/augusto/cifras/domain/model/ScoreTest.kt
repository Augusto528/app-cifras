package com.augusto.cifras.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ScoreTest {
    private fun score(order: List<Int>) = Score("p", "p", "", "p.pdf", 3, 1, 1, pageOrder = order)

    @Test fun playOrderRepeatsAndIgnoresPagesThePdfDoesNotHave() {
        assertEquals(listOf(0, 1, 2), score(emptyList()).playOrder(3))
        assertEquals(listOf(0, 1, 0, 2), score(listOf(0, 1, 0, 2, 9)).playOrder(3))
        assertEquals(listOf(0), score(listOf(7)).playOrder(1))
    }

    @Test fun markerJumpsToTheNextTimeThePageIsPlayed() {
        val order = listOf(0, 1, 2, 1)
        assertEquals(1, score(order).markerPosition(1, order, current = 0))
        assertEquals(3, score(order).markerPosition(1, order, current = 1))
        assertEquals(1, score(order).markerPosition(1, order, current = 3))
        assertEquals(null, score(order).markerPosition(7, order, current = 0))
    }
}
