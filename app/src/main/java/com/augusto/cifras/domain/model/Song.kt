package com.augusto.cifras.domain.model

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val originalKey: String?,
    val tuning: String?,
    val capo: Int,
    val content: SongContent,
    val createdAt: Long,
    val updatedAt: Long,
    val isFavorite: Boolean,
    /** Transposição escolhida pelo usuário, em semitons, aplicada na exibição. */
    val transposeSteps: Int = 0,
    /** Velocidade de rolagem preferida para esta música; nulo usa o padrão. */
    val scrollSpeed: Float? = null,
    /** Lembretes em texto ("repetir refrão 2x"). */
    val notes: String = "",
    /** Anotações à mão sobre a cifra. */
    val ink: SongInk = SongInk.EMPTY,
    /** Andamento em batidas por minuto, para o metrônomo. */
    val bpm: Int? = null,
    /** Duração da música; com ela, a rolagem automática calcula a própria velocidade. */
    val durationSeconds: Int? = null,
    /**
     * Capotraste que você vai usar ao tocar. Nulo segue o [capo] em que a cifra foi escrita.
     * Os acordes exibidos viram as formas para esse capo, mantendo o tom real.
     */
    val playCapo: Int? = null,
    val lastOpenedAt: Long? = null,
    /** Pasta onde a música está; nulo = raiz da biblioteca. */
    val folderId: String? = null,
) {
    val effectivePlayCapo: Int get() = playCapo ?: capo
}

/** Dados leves para listas, sem o conteúdo da cifra. */
data class SongSummary(
    val id: String,
    val title: String,
    val artist: String,
    val originalKey: String?,
    val isFavorite: Boolean,
    val updatedAt: Long,
    /** Título, artista e letra normalizados para pesquisa. */
    val searchText: String = "",
    val lastOpenedAt: Long? = null,
    val folderId: String? = null,
)
