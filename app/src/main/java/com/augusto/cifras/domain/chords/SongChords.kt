package com.augusto.cifras.domain.chords

import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.music.ChordParser

/** Acordes usados numa cifra, na ordem em que aparecem, sem repetir. */
object SongChords {

    fun of(content: SongContent): List<String> {
        val seen = LinkedHashSet<String>()
        for (section in content.sections) {
            for (line in section.lines) {
                if (line !is ChordLyricLine) continue
                for (segment in line.segments) {
                    val symbol = clean(segment.chord ?: continue) ?: continue
                    seen += symbol
                }
            }
        }
        return seen.toList()
    }

    /** "(A7(9))" → "A7(9)"; símbolos que não são acordes, como "|" ou "(2x)", ficam de fora. */
    fun clean(raw: String): String? {
        var s = raw.trim()
        if (ChordParser.isChord(s)) return s
        while (s.length > 2 && s.startsWith("(") && s.endsWith(")")) {
            s = s.substring(1, s.length - 1).trim()
            if (ChordParser.isChord(s)) return s
        }
        return null
    }
}
