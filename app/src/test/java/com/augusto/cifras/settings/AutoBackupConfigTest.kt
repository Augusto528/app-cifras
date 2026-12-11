package com.augusto.cifras.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBackupConfigTest {
    private val day = 24 * 60 * 60 * 1000L

    @Test
    fun offIsNeverDue() {
        assertFalse(AutoBackupConfig(uri = null).isDue(10 * day))
    }

    @Test
    fun firstBackupIsDueRightAway() {
        assertTrue(AutoBackupConfig(uri = "content://x", lastSuccess = null).isDue(0))
    }

    @Test
    fun dailyWaitsADay() {
        val c = AutoBackupConfig(uri = "content://x", interval = AutoBackupInterval.DAILY, lastSuccess = day)
        assertFalse(c.isDue(day + day / 2))
        assertTrue(c.isDue(2 * day))
    }

    @Test
    fun alwaysIsAlwaysDue() {
        val c = AutoBackupConfig(uri = "content://x", interval = AutoBackupInterval.ALWAYS, lastSuccess = day)
        assertTrue(c.isDue(day))
    }
}
