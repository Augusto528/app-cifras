package com.augusto.cifras.importer.text

import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.Line
import com.augusto.cifras.domain.model.Segment
import com.augusto.cifras.domain.model.SongContent

/**
 * Sites em tela estreita quebram linhas longas de acordes (como a introdução) em várias linhas
 * de um ou dois acordes, que viram uma "torre". Aqui essas sequências voltam a ser uma linha só.
 */
object WrappedChordLines {

    private const val MIN_RUN = 3
    private const val MAX_CHORDS_PER_LINE = 2

    fun merge(content: SongContent): SongContent =
        content.copy(sections = content.sections.map { it.copy(lines = mergeLines(it.lines)) })

    internal fun mergeLines(lines: List<Line>): List<Line> {
        val out = mutableListOf<Line>()
        var i = 0
        while (i < lines.size) {
            var j = i
            while (j < lines.size && isShortChordOnly(lines[j])) j++
            if (j - i >= MIN_RUN) {
                out += join(lines.subList(i, j).map { it as ChordLyricLine })
                i = j
            } else {
                out += lines[i]
                i++
            }
        }
        return out
    }

    private fun isShortChordOnly(line: Line): Boolean =
        line is ChordLyricLine && line.hasChords && !line.hasLyrics &&
            line.segments.count { it.chord != null } <= MAX_CHORDS_PER_LINE

    private fun join(run: List<ChordLyricLine>): ChordLyricLine {
        val first = run.first().segments
        // Mantém o recuo da primeira linha (por exemplo, depois de "[Intro]").
        val indent = first.firstOrNull()?.takeIf { it.chord == null }
        val chords = run.flatMap { line -> line.segments.mapNotNull { it.chord } }
        return ChordLyricLine(listOfNotNull(indent) + chords.map { Segment(it, " ".repeat(it.length + 2)) })
    }
}
