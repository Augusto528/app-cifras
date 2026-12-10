package com.augusto.cifras.importer.web

import com.augusto.cifras.importer.text.ChordSheetTextParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Lê o texto da página que o usuário abriu no navegador do app, quando ele pede.
 * Equivale a selecionar e copiar a cifra: usa só o que já está na tela.
 */
object PageTextExtractor {

    /** Executado na página aberta. Devolve título, artista, tom, o bloco da cifra e o texto visível. */
    const val SCRIPT = """
        (function() {
          function txt(sel) { var e = document.querySelector(sel); return e ? e.innerText : ''; }
          return JSON.stringify({
            url: location.href,
            title: txt('h1'),
            artist: txt('h2'),
            key: txt('#cifra_tom'),
            pre: txt('pre'),
            body: document.body ? document.body.innerText : ''
          });
        })()
    """

    private val json = Json { ignoreUnknownKeys = true }
    private val KEY = Regex("(?i)\\btom\\s*:?\\s*([A-G][#b♯♭]?m?)\\b")

    /** Converte o resultado do script em texto para o importador, ou nulo se não houver cifra. */
    fun toImportText(rawResult: String?): String? {
        if (rawResult.isNullOrBlank() || rawResult == "null") return null
        val page = runCatching {
            val inner = json.decodeFromString<String>(rawResult)
            json.parseToJsonElement(inner) as JsonObject
        }.getOrNull() ?: return null
        fun field(name: String) = page[name]?.jsonPrimitive?.content.orEmpty().trim()
        return build(
            title = field("title"),
            artist = field("artist"),
            keyText = field("key"),
            pre = field("pre"),
            body = field("body"),
        )
    }

    fun build(title: String, artist: String, keyText: String, pre: String, body: String): String? {
        val key = KEY.find(keyText)?.groupValues?.get(1)
            ?: body.lineSequence().firstNotNullOfOrNull { line ->
                KEY.matchEntire(line.trim())?.groupValues?.get(1)
            }
        if (hasChords(pre)) {
            return buildString {
                if (title.isNotBlank()) appendLine(title.lines().first().trim())
                if (artist.isNotBlank()) appendLine(artist.lines().first().trim())
                if (key != null) appendLine("Tom: $key")
                appendLine()
                append(pre)
            }
        }
        // Sem um bloco de cifra conhecido: usa o texto visível; o importador ignora menus.
        return if (hasChords(body)) body else null
    }

    private fun hasChords(text: String): Boolean =
        text.lineSequence().any { ChordSheetTextParser.isChordLine(it) }
}
