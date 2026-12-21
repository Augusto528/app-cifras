package com.augusto.cifras.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarMonthTest {
    @Test
    fun dezembro2026ComecaNoDomingoAnteriorETerminaNoSabado() {
        val days = CalendarMonth.days(YearMonth.of(2026, 12))
        // 1/12/2026 é terça: começa no domingo 29/11; 31/12 é quinta: termina no sábado 2/1.
        assertEquals(LocalDate.of(2026, 11, 29), days.first())
        assertEquals(LocalDate.of(2027, 1, 2), days.last())
        assertEquals(35, days.size)
    }

    @Test
    fun mesQueComecaNoDomingoNaoPegaOMesAnterior() {
        val days = CalendarMonth.days(YearMonth.of(2026, 2)) // 1/2/2026 é domingo, 28/2 é sábado
        assertEquals(LocalDate.of(2026, 2, 1), days.first())
        assertEquals(28, days.size)
    }

    @Test
    fun sempreSemanasInteiras() {
        for (m in 1..12) {
            val days = CalendarMonth.days(YearMonth.of(2027, m))
            assertEquals(0, days.size % 7)
            assertEquals(DayOfWeek.SUNDAY, days.first().dayOfWeek)
        }
    }
}
