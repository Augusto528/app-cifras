package com.augusto.cifras.importer.text

import com.augusto.cifras.importer.ImportDraft

/**
 * Importa uma cifra colada como texto. Reconhece título e artista nas primeiras linhas,
 * tom, capotraste, afinação, seções e acordes, e devolve um rascunho para revisão.
 */
object TextImporter {

    /** Linhas que sites costumam incluir ao copiar e que não fazem parte da música. */
    private val NOISE = Regex(
        "^\\s*(cifra club|cifraclub|www\\.|https?://|imprimir|compartilhar|exibir cifra|" +
            "simplificar cifra|auto rolagem|composição de|colaboração e revisão|" +
            "\\d+\\s+exibições|ver vídeo|videoaula).*$",
        RegexOption.IGNORE_CASE,
    )

    fun import(text: String, sourceUrl: String? = null): ImportDraft {
        val cleaned = ChordSheetTextParser.normalizeText(text)
            .lines()
            .filterNot { NOISE.matches(it) }
            .joinToString("\n")
        val parsed = ChordSheetTextParser.parse(cleaned, detectHeader = true)
        val (title, artist) = when (parsed.headerLines.size) {
            0 -> "" to ""
            1 -> splitTitleArtist(parsed.headerLines[0])
            else -> parsed.headerLines[0] to parsed.headerLines[1]
        }
        return ImportDraft(
            title = title.trim(),
            artist = artist.trim(),
            key = parsed.key.orEmpty(),
            capo = parsed.capo ?: 0,
            tuning = parsed.tuning.orEmpty(),
            body = ChordSheetFormatter.format(parsed.content),
            sourceUrl = sourceUrl,
        )
    }

    /** "Título - Artista" numa linha só. */
    private fun splitTitleArtist(line: String): Pair<String, String> {
        val parts = line.split(Regex("\\s+[-–—]\\s+"), limit = 2)
        return if (parts.size == 2) parts[0] to parts[1] else line to ""
    }
}
