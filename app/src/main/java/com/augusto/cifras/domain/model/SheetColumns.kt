package com.augusto.cifras.domain.model

/**
 * Divide uma cifra em colunas de altura parecida, para ler várias de uma vez no tablet.
 *
 * Nunca separa o acorde da sua letra (cada [ChordLyricLine] é uma unidade). Prefere quebrar entre
 * seções; só quebra dentro de uma seção quando ela é grande demais, e aí a continuação fica sem
 * rótulo.
 */
object SheetColumns {

    fun split(content: SongContent, columns: Int): List<SongContent> {
        if (columns <= 1 || content.sections.isEmpty()) return listOf(content)
        val total = content.sections.sumOf { weight(it) }
        val target = total.toDouble() / columns
        val result = mutableListOf<MutableList<Section>>(mutableListOf())
        var filled = 0.0

        fun newColumn() {
            if (result.size < columns && result.last().isNotEmpty()) {
                result += mutableListOf<Section>()
                filled = 0.0
            }
        }

        for (section in content.sections) {
            val w = weight(section)
            val room = target - filled
            when {
                // Cabe inteira, ou passa pouco do alvo: fica nesta coluna.
                w <= room + target * 0.15 || result.size == columns -> {
                    result.last() += section
                    filled += w
                }
                // Seção que caberia numa coluna nova: começa a próxima.
                w <= target -> {
                    newColumn()
                    result.last() += section
                    filled += w
                }
                // Seção maior que uma coluna: divide pelas linhas.
                else -> {
                    var lines = section.lines
                    var label = section.label
                    while (lines.isNotEmpty()) {
                        val space = target - filled - (if (label != null) LABEL else 0.0)
                        var used = 0.0
                        var count = 0
                        if (result.size < columns) {
                            while (count < lines.size && used + lineWeight(lines[count]) <= space) {
                                used += lineWeight(lines[count]); count++
                            }
                            if (count == 0 && result.last().isEmpty()) count = 1
                        } else {
                            count = lines.size
                        }
                        if (count > 0) {
                            val part = section.copy(label = label, lines = lines.subList(0, count))
                            result.last() += part
                            filled += weight(part)
                            lines = lines.drop(count).dropWhile { it.isBlank }
                            label = null
                        }
                        if (lines.isNotEmpty()) newColumn()
                    }
                }
            }
            if (filled >= target && result.size < columns) newColumn()
        }
        return result.filter { it.isNotEmpty() }.map { content.copy(sections = it) }
    }

    /**
     * Cifra sem tablaturas, para o modo de várias colunas (elas costumam ser largas demais).
     * Seções que só tinham tablatura somem.
     */
    fun withoutTabs(content: SongContent): SongContent = content.copy(
        sections = content.sections.mapNotNull { section ->
            val lines = section.lines.filter { it !is TabLine }
            val trimmed = lines.dropWhile { it.isBlank }.dropLastWhile { it.isBlank }
            if (trimmed.isEmpty() && section.lines.any { it is TabLine }) null else section.copy(lines = trimmed)
        }
    )

    private const val LABEL = 1.0
    private const val GAP = 1.0

    private fun weight(section: Section): Double =
        (if (section.label != null) LABEL else 0.0) + GAP + section.lines.sumOf { lineWeight(it) }

    private fun lineWeight(line: Line): Double = when (line) {
        is ChordLyricLine -> if (line.hasChords && line.hasLyrics) 2.0 else 1.0
        else -> 1.0
    }
}
