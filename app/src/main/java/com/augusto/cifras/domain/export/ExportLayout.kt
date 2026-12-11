package com.augusto.cifras.domain.export

import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.CommentLine
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.model.TabLine
import com.augusto.cifras.importer.text.ChordSheetFormatter

/** O que vai no PDF: a cifra completa ou só a letra (para quem canta). */
enum class ExportMode(val label: String) {
    CHORDS("Cifra"),
    LYRICS("Só letra"),
}

/** Uma linha do PDF, já decidida; o desenho só escolhe fonte e cor pelo tipo. */
sealed interface ExportLine {
    data class Section(val text: String) : ExportLine
    data class Chords(val text: String) : ExportLine
    data class Lyrics(val text: String) : ExportLine
    data class Comment(val text: String) : ExportLine
    data class Tab(val text: String) : ExportLine
    data object Blank : ExportLine
}

/** Uma música pronta para exportar (já no tom em que vai ser tocada). */
data class ExportSong(
    val title: String,
    val artist: String,
    /** "Tom: G · Capo 2" etc.; nulo no modo só letra. */
    val info: String?,
    val notes: String?,
    val content: SongContent,
)

object ExportLayout {

    /** Linhas de uma música no modo escolhido, sem linhas vazias repetidas nem nas pontas. */
    fun lines(content: SongContent, mode: ExportMode): List<ExportLine> {
        val out = ArrayList<ExportLine>()
        for (section in content.sections) {
            val body = ArrayList<ExportLine>()
            for (line in section.lines) {
                when (line) {
                    is TabLine -> if (mode == ExportMode.CHORDS) body += if (line.isBlank) ExportLine.Blank else ExportLine.Tab(line.text.trimEnd())
                    is CommentLine -> body += if (line.isBlank) ExportLine.Blank else ExportLine.Comment(line.text.trim())
                    is ChordLyricLine -> body += chordLine(line, mode)
                }
            }
            val hasContent = body.any { it != ExportLine.Blank }
            // No modo letra, seções só de acordes (intro, solo) somem.
            if (!hasContent && mode == ExportMode.LYRICS) continue
            if (out.isNotEmpty()) out += ExportLine.Blank
            section.label?.takeIf { it.isNotBlank() }?.let { out += ExportLine.Section(it.trim()) }
            out += body
        }
        return tidy(out)
    }

    private fun chordLine(line: ChordLyricLine, mode: ExportMode): List<ExportLine> {
        if (line.isBlank) return listOf(ExportLine.Blank)
        return when (mode) {
            ExportMode.LYRICS -> {
                if (!line.hasLyrics) emptyList()
                else listOf(ExportLine.Lyrics(lyricsOnly(line)))
            }
            ExportMode.CHORDS -> {
                val rows = ChordSheetFormatter.formatLine(line)
                when {
                    !line.hasChords -> listOf(ExportLine.Lyrics(rows[0]))
                    rows.size == 1 -> listOf(ExportLine.Chords(rows[0]))
                    else -> listOf(ExportLine.Chords(rows[0]), ExportLine.Lyrics(rows[1]))
                }
            }
        }
    }

    /** A letra da linha sem os espaços que só serviam para alinhar acordes. */
    fun lyricsOnly(line: ChordLyricLine): String =
        line.segments.joinToString("") { it.lyric }.replace(Regex(" {2,}"), " ").trim()

    /** Tira linhas vazias seguidas e as das pontas. */
    private fun tidy(lines: List<ExportLine>): List<ExportLine> {
        val out = ArrayList<ExportLine>()
        for (l in lines) {
            if (l == ExportLine.Blank && (out.isEmpty() || out.last() == ExportLine.Blank)) continue
            out += l
        }
        while (out.lastOrNull() == ExportLine.Blank) out.removeAt(out.lastIndex)
        return out
    }

    /** Quebra um texto em linhas de no máximo [width] caracteres, sem cortar palavras. */
    fun wrap(text: String, width: Int): List<String> {
        if (text.length <= width) return listOf(text)
        val out = ArrayList<String>()
        var current = StringBuilder()
        for (word in text.split(' ')) {
            if (current.isNotEmpty() && current.length + 1 + word.length > width) {
                out += current.toString()
                current = StringBuilder()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(word)
            while (current.length > width) {
                out += current.substring(0, width)
                current = StringBuilder(current.substring(width))
            }
        }
        if (current.isNotEmpty()) out += current.toString()
        return out
    }

    /** Nome de arquivo seguro a partir do título. */
    fun fileName(title: String, mode: ExportMode): String {
        val base = title.trim().replace(Regex("[\\\\/:*?\"<>|]+"), " ").replace(Regex("\\s+"), " ").take(60).ifBlank { "cifra" }
        return if (mode == ExportMode.LYRICS) "$base (letra).pdf" else "$base.pdf"
    }
}
