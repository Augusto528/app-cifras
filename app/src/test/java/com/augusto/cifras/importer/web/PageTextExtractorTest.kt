package com.augusto.cifras.importer.web

import com.augusto.cifras.importer.text.TextImporter
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageTextExtractorTest {

    private fun scriptResult(title: String, artist: String, key: String, pre: String, body: String): String {
        val obj = buildJsonObject {
            put("url", "https://www.cifraclub.com.br/joao-gilberto/o-pato/")
            put("title", title); put("artist", artist); put("key", key); put("pre", pre); put("body", body)
        }.toString()
        // evaluateJavascript devolve a string do JSON.stringify codificada como JSON.
        return Json.encodeToString(String.serializer(), obj)
    }

    @Test
    fun songPageBecomesImportText() {
        val pre = "[Intro] G7M  E7(9)\n\nG7M              E7(9)\nO pato vinha cantando alegremente"
        val raw = scriptResult("O Pato", "João Gilberto", "tom: G", pre, "Menu\nTom: G\n...")
        val draft = TextImporter.import(PageTextExtractor.toImportText(raw)!!)
        assertEquals("O Pato", draft.title)
        assertEquals("João Gilberto", draft.artist)
        assertEquals("G", draft.key)
        assertEquals(true, draft.body.contains("E7(9)"))
    }

    @Test
    fun pageWithoutChordsGivesNull() {
        assertNull(PageTextExtractor.toImportText(scriptResult("Cifra Club", "", "", "", "Busque músicas e artistas")))
        assertNull(PageTextExtractor.toImportText("null"))
    }
}
