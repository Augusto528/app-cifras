package com.augusto.cifras.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class PedalConfigTest {
    @Test
    fun keysSurviveSaving() {
        val config = PedalConfig(keys = mapOf(92 to PedalAction.PREV_PAGE, 93 to PedalAction.NEXT_SONG))
        assertEquals(config.keys, PedalConfig.decodeKeys(config.encodeKeys()))
    }

    @Test
    fun nothingSavedMeansDefaultKeys() {
        assertEquals(PedalConfig.DEFAULT_KEYS, PedalConfig.decodeKeys(null))
        assertEquals(PedalConfig.DEFAULT_KEYS, PedalConfig.decodeKeys(""))
    }

    @Test
    fun brokenEntriesAreSkipped() {
        assertEquals(mapOf(93 to PedalAction.NEXT_PAGE), PedalConfig.decodeKeys("x=NEXT_PAGE;93=NEXT_PAGE;94=VOAR;95"))
    }
}
