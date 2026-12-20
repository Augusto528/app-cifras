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

    /** Linha "Ouvir: <link>" que o navegador do app acrescenta quando a página tem um vídeo. */
    private val LISTEN = Regex("^\\s*ouvir\\s*:\\s*(https?://\\S+)\\s*$", RegexOption.IGNORE_CASE)

    fun import(text: String, sourceUrl: String? = null): ImportDraft {
        val all = ChordSheetTextParser.normalizeText(text).lines()
        val listenUrl = all.firstNotNullOfOrNull { LISTEN.matchEntire(it)?.groupValues?.get(1) }
        val cleaned = all
            .filterNot { NOISE.matches(it) || LISTEN.matches(it) }
            .joinToString("\n")
        val parsed = ChordSheetTextParser.parse(dropPageJunk(cleaned), detectHeader = true)
        val (title, artist) = when (parsed.headerLines.size) {
            0 -> "" to ""
            1 -> splitTitleArtist(parsed.headerLines[0])
            else -> parsed.headerLines[0] to parsed.headerLines[1]
        }
        return ImportDraft(
            title = LyricCase.title(title.trim()),
            artist = artist.trim(),
            key = parsed.key.orEmpty(),
            capo = parsed.capo ?: 0,
            tuning = parsed.tuning.orEmpty(),
            body = LyricCase.apply(ChordSheetFormatter.format(WrappedChordLines.merge(parsed.content))),
            sourceUrl = sourceUrl,
            listenUrl = listenUrl,
        )
    }

    /**
     * Quando a página inteira é copiada ("Selecionar tudo"), antes da cifra vêm menus, botões
     * e avisos. Se houver muitas linhas antes do primeiro acorde, seção ou "Tom:", elas são
     * descartadas, exceto as duas primeiras linhas curtas logo acima (título e artista).
     */
    internal fun dropPageJunk(text: String): String {
        val lines = text.lines()
        val firstMusic = lines.indexOfFirst { line ->
            ChordSheetTextParser.isChordLine(line) ||
                Regex("^\\s*\\[[^\\]]{1,40}]").containsMatchIn(line) ||
                Regex("^\\s*tom\\s*:", RegexOption.IGNORE_CASE).containsMatchIn(line)
        }
        if (firstMusic <= 0) return text
        val before = lines.subList(0, firstMusic).filter { it.isNotBlank() }
        if (before.size <= 3) return text
        // Mantém só as duas últimas linhas não vazias antes da música, se forem curtas.
        val header = before.takeLast(2).filter { it.trim().length <= 60 }
        return (header + "" + lines.subList(firstMusic, lines.size)).joinToString("\n")
    }

    /** "Título - Artista" numa linha só. */
    private fun splitTitleArtist(line: String): Pair<String, String> {
        val parts = line.split(Regex("\\s+[-–—]\\s+"), limit = 2)
        return if (parts.size == 2) parts[0] to parts[1] else line to ""
    }
}
