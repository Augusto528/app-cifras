package com.augusto.cifras.data.reminder

import com.augusto.cifras.settings.ReminderTime
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemindersTest {
    private fun next(now: String, time: ReminderTime) =
        Reminders.next(LocalDateTime.parse(now), time)?.let { it.first.toString() to it.second.toString() }

    @Test fun nextReminder() {
        assertNull(next("2026-01-10T07:00", ReminderTime.OFF))
        assertEquals("2026-01-10T08:00" to "2026-01-10", next("2026-01-10T07:00", ReminderTime.BOTH))
        assertEquals("2026-01-10T19:00" to "2026-01-11", next("2026-01-10T08:00", ReminderTime.BOTH))
        assertEquals("2026-01-11T08:00" to "2026-01-11", next("2026-01-10T19:00", ReminderTime.DAY))
        assertEquals("2026-01-11T19:00" to "2026-01-12", next("2026-01-10T19:00:01", ReminderTime.EVE))
    }
}
