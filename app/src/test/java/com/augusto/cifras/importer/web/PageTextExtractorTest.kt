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
    fun sharpKeyKeepsTheSharp() {
        val raw = scriptResult("O Pato", "", "tom: F#", "F#       C#\nO pato vinha", "")
        assertEquals("F#", TextImporter.import(PageTextExtractor.toImportText(raw)!!).key)
    }

    @Test
    fun siteAdIsNotTheArtist() {
        val raw = scriptResult("Maria e o Anjo", "Mais praticidade no app do Cifra Club", "tom: A", "A        E\nMaria e o anjo", "")
        assertEquals("", TextImporter.import(PageTextExtractor.toImportText(raw)!!).artist)
    }

    @Test
    fun pageWithoutChordsGivesNull() {
        assertNull(PageTextExtractor.toImportText(scriptResult("Cifra Club", "", "", "", "Busque músicas e artistas")))
        assertNull(PageTextExtractor.toImportText("null"))
    }
}

class CifraClubImportFixesTest {

    private fun result(pres: List<String>, rawPres: List<String> = pres): String {
        val obj = kotlinx.serialization.json.buildJsonObject {
            put("url", "https://www.cifraclub.com.br/joao-gilberto/o-pato/")
            put("title", "O Pato"); put("artist", "João Gilberto"); put("key", "tom: G")
            put("pres", kotlinx.serialization.json.JsonArray(pres.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            put("rawPres", kotlinx.serialization.json.JsonArray(rawPres.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            put("pre", pres.joinToString("\n")); put("body", "Menu\nAnúncio\nTom: G")
        }.toString()
        return Json.encodeToString(String.serializer(), obj)
    }

    @Test
    fun `blocos sem acordes da pagina ficam de fora`() {
        val raw = result(listOf("Publicidade\nVeja também", "[Intro] G7M  E7(9)\n\nG7M        E7(9)\nO pato vinha cantando"))
        val text = PageTextExtractor.toImportText(raw)!!
        assertEquals(false, text.contains("Publicidade"))
        assertEquals(true, text.contains("O pato vinha cantando"))
    }

    @Test
    fun `leitura renderizada e usada so quando a limpa nao tem acordes`() {
        val raw = result(pres = listOf("", ""), rawPres = listOf("G7M        E7(9)\nO pato vinha cantando"))
        assertEquals(true, PageTextExtractor.toImportText(raw)!!.contains("E7(9)"))
    }

    @Test
    fun `introducao quebrada em torre volta a ser uma linha`() {
        val text = "O Pato\nJoão Gilberto\n\n[Intro] G7M\nE7(9)\nA7\nD7(9)\nG7M\n\n[Primeira Parte]\nG7M        E7(9)\nO pato vinha cantando"
        val body = TextImporter.import(text).body
        val introLine = body.lines().first { it.contains("G7M") }
        assertEquals(true, introLine.contains("E7(9)") && introLine.contains("A7") && introLine.contains("D7(9)"))
        // A linha com letra não é afetada.
        assertEquals(true, body.contains("O pato vinha cantando"))
    }

    @Test
    fun `introducao normal nao muda`() {
        val text = "[Intro] G  D  Em  C\n        Am  D\n\nG        D\nLetra aqui"
        val body = TextImporter.import(text).body
        assertEquals(true, body.lines().any { it.trim().startsWith("G") && it.contains("Em") && it.contains("C") })
    }
}
