package com.augusto.cifras.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetlistChangeTest {
    private fun entry(key: String?, steps: Int = 0, capo: Int = 0, song: String? = "s") =
        SetlistEntry(entryId = 1, position = 0, songId = song, title = "t", artist = "", originalKey = key, transposeSteps = steps, playedCapo = capo)

    @Test fun saysWhatChangesFromThePreviousSong() {
        assertNull(entry("G").changeFrom(entry("G")))
        assertNull(entry("F", steps = 2).changeFrom(entry("G")))
        assertEquals("tom G → A", entry("A").changeFrom(entry("G")))
        assertEquals("tom G → A · capo na 2ª", entry("A", capo = 2).changeFrom(entry("G")))
        assertEquals("tirar o capo", entry("G").changeFrom(entry("G", capo = 3)))
    }

    @Test fun unknownKeyAndScoresSayNothing() {
        assertNull(entry(null).changeFrom(entry("G")))
        assertNull(entry("A").changeFrom(entry(null, song = null)))
    }
}
