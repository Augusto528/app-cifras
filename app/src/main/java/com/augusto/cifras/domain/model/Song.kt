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
)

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
)
