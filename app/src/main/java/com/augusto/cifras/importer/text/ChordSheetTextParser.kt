package com.augusto.cifras.importer.text

import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.model.Line
import com.augusto.cifras.domain.model.Section
import com.augusto.cifras.domain.model.SectionType
import com.augusto.cifras.domain.model.Segment
import com.augusto.cifras.domain.model.SongContent
import com.augusto.cifras.domain.model.TabLine
import com.augusto.cifras.domain.music.ChordParser

/** Resultado da leitura de uma cifra em texto puro. */
data class ParsedChordSheet(
    val content: SongContent,
    val key: String? = null,
    val capo: Int? = null,
    val tuning: String? = null,
    /** Linhas de cabeçalho antes da cifra, candidatas a título e artista (usadas na importação). */
    val headerLines: List<String> = emptyList(),
)

/**
 * Converte uma cifra no formato "acordes sobre a letra" em [SongContent].
 *
 * - Linhas formadas só por acordes são combinadas com a linha de letra logo abaixo,
 *   usando a coluna de cada acorde para saber em que sílaba ele cai.
 * - "[Intro]", "[Refrão]", "Refrão:", "Solo:" etc. abrem seções. Texto depois de "[Intro]"
 *   na mesma linha vira a primeira linha da seção.
 * - "Tom: G", "Capo na 2ª casa", "Afinação: ..." viram metadados.
 * - Linhas de tablatura (E|--3--|) são preservadas como estão.
 */
object ChordSheetTextParser {

    private val BRACKET_HEADER = Regex("^\\s*\\[([^\\]]{1,40})]\\s*(.*)$")
    private val PLAIN_HEADER = Regex(
        "^\\s*(intro(?:dução)?|introducao|refrão|refrao|pré[- ]?refrão|pre[- ]?refrao|ponte|solo|" +
            "verso(?:\\s*\\d+)?|estrofe(?:\\s*\\d+)?|(?:primeira|segunda|terceira|quarta)\\s+parte|" +
            "\\d+ª\\s+parte|parte\\s*\\d+|coro|final|outro|interlúdio|interludio|chorus|verse(?:\\s*\\d+)?|" +
            "bridge|pre[- ]?chorus|instrumental|riff|base|obs(?:ervação|ervacao)?)\\s*:?\\s*$",
        RegexOption.IGNORE_CASE,
    )
    /** "Intro: G D Em C" ou "Solo - A E": rótulo seguido de acordes na mesma linha. */
    private val INLINE_HEADER = Regex(
        "^\\s*(intro(?:dução|ducao)?|solo|riff|final|interlúdio|interludio|instrumental|ponte|refrão|refrao|base|outro)\\s*[:\\-–]\\s*(.+)$",
        RegexOption.IGNORE_CASE,
    )
    private val KEY_LINE = Regex("^\\s*tom\\s*:\\s*([A-G][#b♯♭]?m?)(?![\\w#♯♭]).*$", RegexOption.IGNORE_CASE)
    private val CAPO_LINE = Regex(
        "^\\s*capo(?:traste)?\\s*(?:na|no|:)?\\s*(\\d{1,2})\\s*(?:ª|a|º)?\\s*(?:casa|traste)?.*$",
        RegexOption.IGNORE_CASE,
    )
    private val CAPO_NONE = Regex("^\\s*(sem\\s+capo(?:traste)?|capo(?:traste)?\\s*:\\s*(não|nao|sem|-)).*$", RegexOption.IGNORE_CASE)
    private val TUNING_LINE = Regex("^\\s*afina(?:ção|cao)\\s*:\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val TAB_LINE = Regex("^\\s*[EADGBe]\\s?[|:][-0-9|hpbrx/\\\\~^().sv* ]+$")

    /** Tokens que podem aparecer em linhas de acordes sem serem acordes. */
    private val CHORD_LINE_EXTRAS = Regex("^(\\||\\|\\||-+|/|%|\\(?\\d+x\\)?|\\(?x\\d+\\)?|\\(|\\)|:|N\\.?C\\.?|\\.\\.\\.?)$", RegexOption.IGNORE_CASE)

    /**
     * @param detectHeader se verdadeiro, linhas curtas no topo antes da cifra são separadas como
     * possíveis título e artista (útil na importação). No editor fica falso para não perder letra.
     */
    fun parse(text: String, detectHeader: Boolean = false): ParsedChordSheet {
        val rawLines = normalizeText(text).split('\n')

        var key: String? = null
        var capo: Int? = null
        var tuning: String? = null
        val headerLines = mutableListOf<String>()
        var bodyStarted = !detectHeader

        val sections = mutableListOf<Section>()
        var currentType = SectionType.OTHER
        var currentLabel: String? = null
        var currentLines = mutableListOf<Line>()

        fun flushSection() {
            val trimmed = currentLines.dropWhile { it.isBlank }.dropLastWhile { it.isBlank }
            if (trimmed.isNotEmpty() || currentLabel != null) {
                sections += Section(currentType, currentLabel, collapseBlankRuns(trimmed))
            }
            currentLines = mutableListOf()
        }

        fun startSection(label: String) {
            flushSection()
            currentLabel = label.trim()
            currentType = sectionTypeFor(label)
        }

        var i = 0
        while (i < rawLines.size) {
            val line = rawLines[i].trimEnd()

            // Metadados
            KEY_LINE.matchEntire(line)?.let { key = normalizeKey(it.groupValues[1]); i++; continue }
            if (CAPO_NONE.matches(line)) { capo = 0; i++; continue }
            CAPO_LINE.matchEntire(line)?.let { capo = it.groupValues[1].toIntOrNull(); i++; continue }
            TUNING_LINE.matchEntire(line)?.let { tuning = it.groupValues[1].trim(); i++; continue }

            // Cabeçalhos de seção
            val bracket = BRACKET_HEADER.matchEntire(line)
            if (bracket != null && !isChordLine(line)) {
                bodyStarted = true
                startSection(bracket.groupValues[1])
                val rest = bracket.groupValues[2]
                if (rest.isNotBlank()) {
                    // A parte depois de "[Intro]" mantém sua coluna original para alinhar com a próxima linha.
                    val padded = " ".repeat(line.length - rest.length) + rest
                    i = consumeLine(padded, rawLines, i, currentLines)
                } else {
                    i++
                }
                continue
            }
            val inline = INLINE_HEADER.matchEntire(line)
            if (inline != null && isChordLine(inline.groupValues[2])) {
                bodyStarted = true
                startSection(inline.groupValues[1])
                val rest = inline.groupValues[2]
                val padded = " ".repeat(line.length - rest.length) + rest
                i = consumeLine(padded, rawLines, i, currentLines)
                continue
            }
            if (PLAIN_HEADER.matches(line)) {
                bodyStarted = true
                startSection(line.trim().trimEnd(':').trim())
                i++
                continue
            }

            // Texto antes do início da cifra: possíveis título e artista.
            if (!bodyStarted) {
                if (line.isBlank()) { i++; continue }
                if (!isChordLine(line) && !TAB_LINE.matches(line) && headerLines.size < 2 &&
                    looksLikeHeader(rawLines, i)
                ) {
                    headerLines += line.trim()
                    i++
                    continue
                }
                bodyStarted = true
            }

            i = consumeLine(line, rawLines, i, currentLines)
        }
        flushSection()

        return ParsedChordSheet(
            content = SongContent(sections = sections),
            key = key,
            capo = capo,
            tuning = tuning,
            headerLines = headerLines,
        )
    }

    /**
     * Texto copiado de sites e apps costuma trazer espaços "especiais" (sem quebra, finos etc.)
     * e caracteres invisíveis. Eles são trocados por espaços comuns para não esconder acordes.
     */
    fun normalizeText(text: String): String = text
        .replace("\r\n", "\n").replace('\r', '\n')
        .replace("\t", "    ")
        .replace(Regex("[\u00A0\u1680\u2000-\u200A\u202F\u205F\u3000]"), " ")
        .replace(Regex("[\u200B-\u200D\u2060\uFEFF]"), "")

    /** Interpreta a linha [index] (já em [line]) e, se for de acordes, também a letra seguinte. */
    private fun consumeLine(line: String, rawLines: List<String>, index: Int, out: MutableList<Line>): Int {
        if (line.isBlank()) {
            out += ChordLyricLine()
            return index + 1
        }
        if (TAB_LINE.matches(line)) {
            out += TabLine(line)
            return index + 1
        }
        if (isChordLine(line)) {
            val next = rawLines.getOrNull(index + 1)?.trimEnd()
            val nextIsLyric = next != null && next.isNotBlank() && !isChordLine(next) &&
                !TAB_LINE.matches(next) && !PLAIN_HEADER.matches(next) &&
                BRACKET_HEADER.matchEntire(next) == null && !isMetadata(next)
            return if (nextIsLyric) {
                out += merge(line, next!!)
                index + 2
            } else {
                out += merge(line, "")
                index + 1
            }
        }
        out += ChordLyricLine(listOf(Segment(chord = null, lyric = line)))
        return index + 1
    }

    private fun isMetadata(line: String): Boolean =
        KEY_LINE.matches(line) || CAPO_LINE.matches(line) || CAPO_NONE.matches(line) || TUNING_LINE.matches(line)

    /** Uma linha é de acordes se tiver ao menos um acorde e todos os outros tokens forem marcações. */
    fun isChordLine(line: String): Boolean {
        val tokens = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return false
        var chords = 0
        for (token in tokens) {
            val cleaned = stripDecorations(token)
            when {
                // Primeiro o token inteiro: "A7(9)" e "Am(7M)" terminam com parênteses do próprio acorde.
                ChordParser.isChord(token) -> chords++
                cleaned.isNotEmpty() && ChordParser.isChord(cleaned) -> chords++
                CHORD_LINE_EXTRAS.matches(token) -> Unit
                bracketedChords(token) -> chords++
                else -> return false
            }
        }
        return chords > 0
    }

    /** Aceita "(G" e "D)" e "G*" como acordes decorados, comuns em cifras. */
    private fun stripDecorations(token: String): String =
        token.trim('(', ')', '*', '|', ',')

    private fun bracketedChords(token: String): Boolean {
        // Exemplo: "(G/B-C)" ou "G-D".
        val parts = token.trim('(', ')').split('-').filter { it.isNotEmpty() }
        return parts.size > 1 && parts.all { ChordParser.isChord(it) }
    }

    /**
     * Junta a linha de acordes com a letra. Cada acorde abre um segmento que contém a letra a
     * partir da sua coluna até a coluna do próximo acorde.
     */
    fun merge(chordLine: String, lyricLine: String): ChordLyricLine {
        val positions = Regex("\\S+").findAll(chordLine).map { it.range.first to it.value }.toList()
        if (positions.isEmpty()) return ChordLyricLine(listOf(Segment(null, lyricLine)))

        val width = maxOf(lyricLine.length, positions.last().first + 1)
        val lyric = lyricLine.padEnd(width)
        val segments = mutableListOf<Segment>()
        val firstCol = positions.first().first
        if (firstCol > 0) {
            val lead = lyric.substring(0, firstCol)
            if (lyricLine.isNotEmpty() || lead.isNotEmpty()) segments += Segment(null, lead)
        }
        positions.forEachIndexed { idx, (col, symbol) ->
            val end = positions.getOrNull(idx + 1)?.first ?: width
            segments += Segment(chord = symbol, lyric = lyric.substring(col, end))
        }
        // Remove espaços sobrando no fim da linha.
        val last = segments.removeAt(segments.lastIndex)
        segments += last.copy(lyric = last.lyric.trimEnd())
        return ChordLyricLine(segments)
    }

    private fun looksLikeHeader(rawLines: List<String>, index: Int): Boolean {
        // Linhas curtas no topo, antes de qualquer acorde ou seção, costumam ser título e artista.
        return rawLines[index].trim().length <= 60
    }

    private fun collapseBlankRuns(lines: List<Line>): List<Line> {
        val out = mutableListOf<Line>()
        for (line in lines) {
            if (line.isBlank && out.lastOrNull()?.isBlank == true) continue
            out += line
        }
        return out
    }

    private fun normalizeKey(raw: String): String {
        val trimmed = raw.trim()
        return trimmed.replaceFirstChar { it.uppercaseChar() }.replace('♯', '#').replace('♭', 'b')
    }

    fun sectionTypeFor(label: String): SectionType {
        val l = label.lowercase().trim()
        return when {
            l.startsWith("intro") -> SectionType.INTRO
            l.contains("pré") && l.contains("refr") || l.contains("pre-refr") || l.contains("pre refr") ||
                l.contains("pre-chorus") || l.contains("pre chorus") -> SectionType.PRE_CHORUS
            l.contains("refr") || l.startsWith("coro") || l.startsWith("chorus") -> SectionType.CHORUS
            l.startsWith("ponte") || l.startsWith("bridge") -> SectionType.BRIDGE
            l.startsWith("solo") || l.startsWith("riff") || l.startsWith("tab") -> SectionType.SOLO
            l.startsWith("interl") || l.startsWith("instrumental") -> SectionType.INTERLUDE
            l.startsWith("final") || l.startsWith("outro") -> SectionType.OUTRO
            l.startsWith("obs") || l.startsWith("nota") -> SectionType.NOTE
            l.startsWith("verso") || l.startsWith("estrofe") || l.contains("parte") ||
                l.startsWith("verse") || l.startsWith("base") -> SectionType.VERSE
            else -> SectionType.OTHER
        }
    }
}
