package com.augusto.cifras.importer.text

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricCaseTest {

    @Test
    fun lowercasesLyricsAndCapitalizesEachStanza() {
        val body = """
            [Intro] F C7 F

               F        C7
            1. GLÓRIA A DEUS NOS ALTOS CÉUS,
            A VÓS LOUVAM, REI CELESTE!

            [Refrão]
            F        F7   Bb
            GLÓRIA A DEUS LÁ NOS CÉUS
        """.trimIndent()
        val expected = """
            [Intro] F C7 F

               F        C7
            1. Glória a Deus nos altos céus,
            a vós louvam, rei celeste!

            [Refrão]
            F        F7   Bb
            Glória a Deus lá nos céus
        """.trimIndent()
        assertEquals(expected, LyricCase.apply(body))
    }

    @Test
    fun titleOnlyChangesWhenMostlyUppercase() {
        assertEquals("Glória a Deus (louvores ao santíssimo)", LyricCase.title("GLÓRIA A DEUS (LOUVORES AO SANTÍSSIMO)"))
        assertEquals("Glória a Deus (Louvores ao Santíssimo)", LyricCase.title("GLÓRIA A DEUS (Louvores ao Santíssimo)"))
        assertEquals("A Banda", LyricCase.title("A Banda"))
        assertEquals("Canção de Pedro", LyricCase.title("Canção de Pedro"))
    }
}
