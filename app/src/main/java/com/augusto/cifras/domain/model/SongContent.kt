package com.augusto.cifras.domain.model

import kotlinx.serialization.Transient
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Conteúdo estruturado de uma cifra. É o formato interno salvo no banco (como JSON).
 *
 * A cifra é dividida em [Section]s (intro, verso, refrão...). Cada seção tem linhas, e cada
 * linha de letra é quebrada em [Segment]s: um acorde e o trecho da letra que começa nele.
 * Assim a transposição altera só os acordes e nunca toca na letra.
 */
@Serializable
data class SongContent(
    val version: Int = CURRENT_VERSION,
    val sections: List<Section> = emptyList(),
) {
    val isEmpty: Boolean get() = sections.all { s -> s.lines.all { it.isBlank } }

    companion object {
        const val CURRENT_VERSION = 1
        val EMPTY = SongContent()
    }
}

@Serializable
data class Section(
    val type: SectionType = SectionType.OTHER,
    /** Rótulo como aparece na cifra, por exemplo "Refrão" ou "Primeira parte". */
    val label: String? = null,
    val lines: List<Line> = emptyList(),
    /** Número da seção na cifra, só para a tela (recolher partes); não é salvo. */
    @Transient val key: Int = -1,
)

@Serializable
enum class SectionType {
    INTRO, VERSE, PRE_CHORUS, CHORUS, BRIDGE, SOLO, INTERLUDE, OUTRO, NOTE, OTHER
}

@Serializable
sealed interface Line {
    val isBlank: Boolean
}

/**
 * Linha de letra com acordes. Cada segmento começa num acorde (ou nenhum, no início da linha).
 * Uma linha só de acordes tem segmentos cuja letra é apenas espaço.
 * Uma linha vazia tem a lista de segmentos vazia.
 */
@Serializable
@SerialName("chords")
data class ChordLyricLine(val segments: List<Segment> = emptyList()) : Line {
    override val isBlank: Boolean get() = segments.all { it.chord == null && it.lyric.isBlank() }
    val hasChords: Boolean get() = segments.any { it.chord != null }
    val hasLyrics: Boolean get() = segments.any { it.lyric.isNotBlank() }
}

/**
 * @property chord o símbolo como escrito (por exemplo "F#m7" ou "C/E"). Símbolos que não são
 * acordes válidos, como "|" ou "(2x)", também ficam aqui e não são transpostos.
 */
@Serializable
data class Segment(
    val chord: String? = null,
    val lyric: String = "",
)

/** Linha de tablatura, preservada exatamente como foi escrita. */
@Serializable
@SerialName("tab")
data class TabLine(val text: String) : Line {
    override val isBlank: Boolean get() = text.isBlank()
}

/** Observação ou comentário livre. */
@Serializable
@SerialName("comment")
data class CommentLine(val text: String) : Line {
    override val isBlank: Boolean get() = text.isBlank()
}
