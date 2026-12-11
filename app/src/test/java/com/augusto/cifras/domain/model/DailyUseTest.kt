package com.augusto.cifras.domain.model

import com.augusto.cifras.domain.music.formatDuration
import com.augusto.cifras.domain.music.parseDuration
import com.augusto.cifras.presentation.library.LibrarySearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyUseTest {

    @Test
    fun `duracao em minutos e segundos`() {
        assertEquals(210, parseDuration("3:30"))
        assertEquals(210, parseDuration("210"))
        assertEquals(65, parseDuration("1:05"))
        assertNull(parseDuration("3:75"))
        assertNull(parseDuration(""))
        assertNull(parseDuration("abc"))
        assertEquals("3:30", formatDuration(210))
        assertEquals("1:05", formatDuration(65))
    }

    @Test
    fun `recentes na ordem da ultima abertura`() {
        fun s(id: String, t: Long?) = SongSummary(id, id, "", null, false, 0, lastOpenedAt = t)
        val list = listOf(s("a", 10), s("b", null), s("c", 30), s("d", 20))
        assertEquals(listOf("c", "d", "a"), LibrarySearch.recent(list).map { it.id })
        assertEquals(listOf("c"), LibrarySearch.recent(list, limit = 1).map { it.id })
    }

    @Test
    fun `anotacoes a mao separadas por numero de colunas`() {
        val stroke = InkStroke(0xFFD32F2FL, 0.12f, listOf(1f, 2f, 3f, 4f))
        val ink = SongInk.EMPTY.with(1, listOf(stroke))
        assertEquals(listOf(stroke), ink.strokes(1))
        assertTrue(ink.strokes(2).isEmpty())
        assertTrue(ink.with(1, emptyList()).isEmpty)
    }
}
