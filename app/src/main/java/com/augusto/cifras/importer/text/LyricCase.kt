package com.augusto.cifras.importer.text

import java.util.Locale

/**
 * Padroniza a letra das cifras importadas: tudo em minúsculas, com a primeira letra de cada
 * estrofe em maiúscula. Acordes, seções e tablaturas ficam como estão. Nomes sagrados comuns
 * no repertório (Deus, Jesus, Maria…) continuam com maiúscula.
 */
object LyricCase {

    private val PT = Locale("pt", "BR")
    private val TAB = Regex("^\\s*[EADGBe]\\s?[|:].*-.*$")
    private val WORD = Regex("\\p{L}+")

    /** Em minúsculas; a palavra volta com inicial maiúscula. */
    private val PROPER = setOf(
        "deus", "jesus", "cristo", "maria", "josé", "senhor", "senhora", "pai", "espírito",
        "trindade", "emanuel", "javé", "iavé", "jeová", "messias", "salvador", "redentor",
    )

    fun apply(body: String): String {
        var newParagraph = true
        return body.lines().joinToString("\n") { line ->
            when {
                line.isBlank() -> line.also { newParagraph = true }
                line.trimStart().startsWith("[") -> line.also { newParagraph = true }
                ChordSheetTextParser.isChordLine(line) || TAB.matches(line) -> line
                else -> lyric(line, capitalizeFirst = newParagraph).also { newParagraph = false }
            }
        }
    }

    /**
     * Palavras do título escritas todas em maiúsculas vão para minúsculas, com inicial maiúscula
     * no começo e nos nomes sagrados: "GLÓRIA A DEUS (Louvores)" fica "Glória a Deus (Louvores)".
     */
    fun title(text: String): String {
        val words = WORD.findAll(text).map { it.value }.toList()
        if (words.none { it.length >= 2 && it == it.uppercase(PT) }) return text
        var first = true
        return WORD.replace(text) { m ->
            var w = m.value
            if (w == w.uppercase(PT)) w = w.lowercase(PT)
            if (first || w.lowercase(PT) in PROPER) w = w.replaceFirstChar { it.titlecase(PT) }
            first = false
            w
        }
    }

    private fun lyric(line: String, capitalizeFirst: Boolean): String {
        var first = capitalizeFirst
        return WORD.replace(line.lowercase(PT)) { m ->
            val w = m.value
            if (first || w in PROPER) w.replaceFirstChar { it.titlecase(PT) }.also { first = false } else w
        }
    }
}
