package com.augusto.cifras.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetlistGroupsTest {
    private fun s(id: String, name: String, day: Long?) = Setlist(id, name, 3, 0, eventDate = day)
    private val today = 20_000L
    private val all = listOf(
        s("a", "Missa de Natal", today + 10),
        s("b", "Ensaio", today),
        s("c", "Casamento", today - 3),
        s("d", "Show antigo", today - 30),
        s("e", "Ideias", null),
        s("f", "Adoração", null),
    )

    @Test
    fun upcomingFirstThenUndatedThenArchived() {
        val g = SetlistGroups.of(all, today)
        assertEquals(listOf("b", "a"), g.upcoming.map { it.id })
        assertEquals(listOf("f", "e"), g.undated.map { it.id })
        assertEquals(listOf("c", "d"), g.archived.map { it.id })
    }

    @Test
    fun searchIgnoresAccentsAndFilterPicksOnePart() {
        assertEquals(listOf("f"), SetlistGroups.of(all, today, "adoracao").undated.map { it.id })
        val archived = SetlistGroups.of(all, today, show = SetlistWhen.ARCHIVED)
        assertEquals(0, archived.upcoming.size + archived.undated.size)
        assertEquals(2, archived.archived.size)
        assertEquals(true, SetlistGroups.of(all, today, "nada disso").isEmpty)
    }

    @Test
    fun durationText() {
        assertNull(SetlistGroups.duration(0))
        assertEquals("4 min", SetlistGroups.duration(230))
        assertEquals("1h 05min", SetlistGroups.duration(3900))
    }

    @Test
    fun countdownOnlyFromTwoDaysOn() {
        assertEquals("Faltam 9 dias", SetlistGroups.countdown(109, 100))
        assertEquals(null, SetlistGroups.countdown(101, 100))
        assertEquals(null, SetlistGroups.countdown(90, 100))
    }
}
