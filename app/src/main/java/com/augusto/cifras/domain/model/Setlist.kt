package com.augusto.cifras.domain.model

data class Setlist(
    val id: String,
    val name: String,
    val songCount: Int,
    val updatedAt: Long,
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
) {
    val hasOverride: Boolean get() = transposeSteps != null || playCapo != null
    val isScore: Boolean get() = scoreId != null
    /** Id da cifra ou da partitura. */
    val itemId: String get() = songId ?: scoreId.orEmpty()
}
