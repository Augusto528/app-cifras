package com.augusto.cifras.importer.text

import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.CommentLine
import com.augusto.cifras.domain.model.Line
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.model.TabLine

/**
 * Converte o [SongContent] de volta para texto "acordes sobre a letra", usado no editor.
 * [ChordSheetTextParser.parse] aplicado ao resultado reconstrói o mesmo conteúdo.
 */
object ChordSheetFormatter {

    fun format(content: SongContent, chordTransform: (String) -> String = { it }): String {
        val out = mutableListOf<String>()
        content.sections.forEachIndexed { index, section ->
            if (index > 0) out += ""
            section.label?.let { out += "[$it]" }
            section.lines.forEach { out += formatLine(it, chordTransform) }
        }
        return out.joinToString("\n").trimEnd()
    }

    fun formatLine(line: Line, chordTransform: (String) -> String = { it }): List<String> = when (line) {
        is TabLine -> listOf(line.text)
        is CommentLine -> listOf(line.text)
        is ChordLyricLine -> formatChordLine(line, chordTransform)
    }

    /**
     * Quebra as linhas de [formatLine] em pedaços de até [width] colunas, cada acorde com a sua
     * letra. Corta entre palavras e nunca dentro de um acorde; sem espaço, corta na largura.
     */
    fun wrap(rows: List<String>, width: Int): List<List<String>> {
        val total = rows.maxOf { it.length }
        if (width < 1 || total <= width) return listOf(rows)
        val chords = rows[0].padEnd(total)
        val lyrics = rows.getOrNull(1)?.padEnd(total)
        val out = mutableListOf<List<String>>()
        var start = 0
        while (start < total) {
            val limit = start + width
            val end = if (limit >= total) total else {
                // O corte fica antes da coluna c: o acorde não pode atravessar, e a letra só entre palavras.
                val clear = (limit downTo start + 1).filter { c -> chords[c - 1] == ' ' || chords[c] == ' ' }
                clear.firstOrNull { c -> lyrics == null || lyrics[c - 1] == ' ' || lyrics[c] == ' ' } ?: clear.firstOrNull() ?: limit
            }
            var pieces = listOfNotNull(chords, lyrics).map { it.substring(start, end).trimEnd() }
            // O espaço que separava as palavras não vira recuo na linha de baixo.
            val indent = if (start == 0) 0 else pieces.filter { it.isNotEmpty() }.minOfOrNull { p -> p.indexOfFirst { it != ' ' } } ?: 0
            if (indent > 0) pieces = pieces.map { it.drop(indent) }
            if (pieces.any { it.isNotEmpty() }) out += pieces
            start = end
        }
        return out
    }

    private fun formatChordLine(line: ChordLyricLine, chordTransform: (String) -> String): List<String> {
        if (line.segments.isEmpty()) return listOf("")
        if (!line.hasChords) return listOf(line.segments.joinToString("") { it.lyric }.trimEnd())

        val chords = StringBuilder()
        val lyrics = StringBuilder()
        for (segment in line.segments) {
            val chord = segment.chord?.let(chordTransform)
            if (chord != null) {
                // Garante que o acorde comece na coluna da sílaba e não encoste no anterior.
                if (chords.isNotEmpty() && chords.length >= lyrics.length) {
                    val gap = chords.length + 1 - lyrics.length
                    lyrics.append(" ".repeat(gap))
                }
                while (chords.length < lyrics.length) chords.append(' ')
                chords.append(chord)
            }
            lyrics.append(segment.lyric)
        }
        val lyricText = lyrics.toString().trimEnd()
        return if (lyricText.isBlank()) listOf(chords.toString().trimEnd())
        else listOf(chords.toString().trimEnd(), lyricText)
    }
}
