package com.augusto.cifras.domain.model

import com.augusto.cifras.domain.music.AccidentalPreference
import com.augusto.cifras.domain.music.Transposer

data class Setlist(
    val id: String,
    val name: String,
    val songCount: Int,
    val updatedAt: Long,
    /** Dia do evento (dias desde 1970-01-01); nulo = sem data. */
    val eventDate: Long? = null,
    /** Soma das durações salvas nas músicas, em segundos. */
    val totalSeconds: Int = 0,
    /** Itens sem duração salva (partituras e músicas sem duração). */
    val untimed: Int = 0,
)

data class SetlistEntry(
    val entryId: Long,
    val position: Int,
    /** Cifra deste item; nulo quando é uma partitura. */
    val songId: String?,
    val title: String,
    val artist: String,
    val originalKey: String?,
    /** Partitura deste item; nulo quando é uma cifra. */
    val scoreId: String? = null,
    /** Tom só neste repertório; nulo = o da música. */
    val transposeSteps: Int? = null,
    /** Capo só neste repertório; nulo = o da música. */
    val playCapo: Int? = null,
    /** Título do separador; não nulo quando o item é um separador (sem música). */
    val separator: String? = null,
    /** Lembrete deste item neste repertório. */
    val note: String? = null,
    /** Cor do separador (ARGB). */
    val color: Long? = null,
    /** Partes da música recolhidas neste repertório (número da seção). */
    val collapsed: Set<Int> = emptySet(),
    /** Tom salvo na própria música (semitons), usado quando o repertório não muda o tom. */
    val songTransposeSteps: Int = 0,
    /** Capotraste com que a música toca neste repertório; 0 = sem. */
    val playedCapo: Int = 0,
) {
    /** Semitons com que a música toca neste repertório. */
    val playedSteps: Int get() = transposeSteps ?: songTransposeSteps
    val isSeparator: Boolean get() = songId == null && scoreId == null && separator != null
    val hasOverride: Boolean get() = transposeSteps != null || playCapo != null
    val isScore: Boolean get() = scoreId != null
    /** Id da cifra ou da partitura. */
    val itemId: String get() = songId ?: scoreId.orEmpty()
    /** Tom em que a música soa neste repertório; nulo quando ela não tem tom salvo. */
    val playedKey: String?
        get() = originalKey?.takeIf { it.isNotBlank() }?.let { Transposer.transposeKey(it, playedSteps, AccidentalPreference.AUTO) ?: it }

    /** O que muda de [previous] para esta música ("tom G → A · tirar o capo"); nulo se nada muda ou se uma delas é partitura. */
    fun changeFrom(previous: SetlistEntry): String? {
        if (songId == null || previous.songId == null) return null
        val from = previous.playedKey
        val to = playedKey
        return listOfNotNull(
            "tom $from → $to".takeIf { from != null && to != null && from != to },
            when {
                playedCapo == previous.playedCapo -> null
                playedCapo == 0 -> "tirar o capo"
                else -> "capo na ${playedCapo}ª"
            },
        ).joinToString(" · ").ifEmpty { null }
    }
}
