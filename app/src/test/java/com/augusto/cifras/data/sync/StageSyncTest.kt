package com.augusto.cifras.data.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StageSyncTest {
    @Test
    fun parsesTypedAddress() {
        assertEquals("192.168.0.12" to 40123, StageSync.parseAddress(" 192.168.0.12:40123 "))
        assertNull(StageSync.parseAddress("192.168.0.12"))
        assertNull(StageSync.parseAddress("tablet:40123"))
        assertNull(StageSync.parseAddress("192.168.0.12:99999"))
    }
}
