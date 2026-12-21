package com.augusto.cifras.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** O que aparece num dia do calendário: a data de um repertório (tocada) ou um ensaio. */
data class CalendarEvent(
    val day: Long,
    val isRehearsal: Boolean,
    /** Nome do repertório, ou o título do ensaio avulso. */
    val title: String,
    val setlistId: String? = null,
    val rehearsalId: String? = null,
    /** Observação do ensaio de repertório ("19h na igreja"). */
    val note: String = "",
)

object CalendarMonth {
    /** Dias mostrados no mês, em semanas inteiras de domingo a sábado (5 ou 6 semanas). */
    fun days(month: YearMonth): List<LocalDate> {
        val first = month.atDay(1)
        val start = first.minusDays((first.dayOfWeek.value % 7).toLong()) // domingo = 0
        val last = month.atEndOfMonth()
        val end = last.plusDays(((DayOfWeek.SATURDAY.value - last.dayOfWeek.value + 7) % 7).toLong())
        return generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.toList()
    }
}
