package com.augusto.cifras.importer.web

import com.augusto.cifras.importer.text.TextImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Trecho real da página do Músicas para Missa, como o leitor do site devolve. */
class MusicasParaMissaImportTest {

    private val pre = """
                      
        INTRO: F C7 F

           F        C7             F            Gm  
        1. GLÓRIA A DEUS NOS ALTOS CÉUS, PAZ NA TERRA A SEUS AMADOS
        Bbm   C7            Dm            G7         Bb  C7
        A VÓS LOUVAM, REI CELESTE, OS QUE FORAM LIBERTA..DOS!

        F        F7   Bb     Bbm     F      C7        F
        GLÓRIA A DEUS LÁ NOS CÉUS, E PAZ NA TERRA AOS SEUS!
    """.trimIndent()

    @Test
    fun importsTitleChordsAndStandardizedLyrics() {
        val text = PageTextExtractor.build(title = "GLÓRIA A DEUS (Louvores ao Santíssimo)", artist = "", keyText = "", pre = pre, body = "")!!
        val draft = TextImporter.import(text)
        println(draft.body)
        assertEquals("Glória a Deus (Louvores ao Santíssimo)", draft.title)
        assertEquals("", draft.artist)
        assertTrue(draft.body.contains("1. Glória a Deus nos altos céus, paz na terra a seus amados"))
        assertTrue(draft.body.contains("a vós louvam, rei celeste, os que foram liberta..dos!"))
        assertTrue(draft.body.contains("Glória a Deus lá nos céus, e paz na terra aos seus!"))
        assertTrue(draft.body.contains("Bbm   C7            Dm            G7         Bb  C7"))
    }
}
