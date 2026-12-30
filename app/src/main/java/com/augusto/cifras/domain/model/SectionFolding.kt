package com.augusto.cifras.domain.model

/**
 * Partes recolhidas na tela da música: tocar na etiqueta (Refrão, Parte 1...) esconde as linhas
 * daquela parte, e as de baixo sobem. Só muda o que aparece; a cifra salva continua igual.
 */
object SectionFolding {

    /** Numera as seções (0, 1, 2...) para a tela saber qual etiqueta foi tocada, mesmo em colunas. */
    fun keyed(content: SongContent): SongContent =
        content.copy(sections = content.sections.mapIndexed { i, s -> s.copy(key = i) })

    /** Só seções com etiqueta podem ser recolhidas: sem etiqueta não haveria onde tocar para abrir. */
    fun canFold(section: Section): Boolean = !section.label.isNullOrBlank()

    /** Cifra como aparece, com as linhas das partes recolhidas escondidas. */
    fun fold(content: SongContent, collapsed: Set<Int>): SongContent {
        if (collapsed.isEmpty()) return content
        return content.copy(
            sections = content.sections.map { s ->
                if (s.key in collapsed && canFold(s)) s.copy(lines = emptyList()) else s
            }
        )
    }

    /** Partes recolhidas como texto ("1,3") para o banco; nulo quando nenhuma. */
    fun encode(collapsed: Set<Int>): String? =
        collapsed.filter { it >= 0 }.sorted().joinToString(",").ifEmpty { null }

    fun decode(text: String?): Set<Int> =
        text.orEmpty().split(',').mapNotNull { it.trim().toIntOrNull()?.takeIf { n -> n >= 0 } }.toSet()

    /** Troca a etiqueta da seção [index]. Etiqueta vazia não é aceita (não daria para recolher). */
    fun rename(content: SongContent, index: Int, label: String): SongContent {
        // Sem colchetes e curta, para o editor continuar lendo como etiqueta ("[Refrão]").
        val clean = label.filter { it != '[' && it != ']' }.trim().take(40).trim()
        if (clean.isEmpty() || index !in content.sections.indices) return content
        return content.copy(
            sections = content.sections.mapIndexed { i, s -> if (i == index) s.copy(label = clean) else s }
        )
    }
}
