package com.augusto.cifras.domain.music

import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.CommentLine
import com.augusto.cifras.domain.model.SongContent

/** Monta o texto pesquisável de uma música: título, artista e letra, sem acentos. */
object SearchIndex {
    fun build(title: String, artist: String, content: SongContent): String {
        val lyrics = content.sections.asSequence()
            .flatMap { it.lines.asSequence() }
            .mapNotNull { line ->
                when (line) {
                    is ChordLyricLine -> line.segments.joinToString("") { it.lyric }
                    is CommentLine -> line.text
                    else -> null
                }
            }
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        // Começa e termina com espaço para facilitar buscas pelo início de palavras.
        return " " + TextNormalizer.normalize("$title $artist $lyrics") + " "
    }
}
