package com.augusto.cifras.domain.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class YearSummaryTest {
    @Test fun countsOnlyWhatAlreadyHappenedInTheYear() {
        fun day(text: String) = LocalDate.parse(text).toEpochDay()
        val events = listOf("2026-03-01" to false, "2026-03-08" to false, "2026-05-01" to false, "2026-03-05" to true, "2025-12-24" to false, "2026-12-24" to false)
            .map { (d, rehearsal) -> CalendarEvent(day(d), rehearsal, "x") }
        val s = YearSummary.of(2026, day("2026-06-01"), events, listOf(PlayedSong("a", 3), PlayedSong("b", 1)), top = 1)
        assertEquals(YearSummary(3, 1, 2, listOf(PlayedSong("a", 3)), 3 to 2), s)
    }
}
