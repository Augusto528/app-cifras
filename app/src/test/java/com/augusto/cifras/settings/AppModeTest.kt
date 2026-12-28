package com.augusto.cifras.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AppModeTest {
    @Test
    fun `celular comeca no editor e tablet no apresentador`() {
        assertEquals(AppMode.EDITOR, AppMode.defaultFor(411))
        assertEquals(AppMode.PRESENTER, AppMode.defaultFor(600))
        assertEquals(AppMode.PRESENTER, AppMode.defaultFor(800))
    }
}
