package com.augusto.cifras.domain.model

import java.time.LocalDate

/** Quantas vezes uma música (com as versões dela) entrou em repertórios já tocados. */
data class PlayedSong(val title: String, val times: Int)

/** O ano em números, até hoje. [busiest]: mês com mais tocadas (1 a 12) e quantas foram. */
data class YearSummary(
    val shows: Int,
    val rehearsals: Int,
    val songs: Int,
    val top: List<PlayedSong>,
    val busiest: Pair<Int, Int>?,
) {
    companion object {
        fun of(year: Int, today: Long, events: List<CalendarEvent>, played: List<PlayedSong>, top: Int = 10): YearSummary {
            val done = events.filter { it.day <= today && LocalDate.ofEpochDay(it.day).year == year }
            val shows = done.filter { !it.isRehearsal }
            return YearSummary(
                shows = shows.size,
                rehearsals = done.size - shows.size,
                songs = played.size,
                top = played.take(top),
                busiest = shows.groupingBy { LocalDate.ofEpochDay(it.day).monthValue }.eachCount()
                    .entries.maxByOrNull { it.value }?.toPair(),
            )
        }
    }
}
