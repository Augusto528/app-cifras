package com.augusto.cifras.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "songs",
    indices = [Index("title"), Index("artist")],
)
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    @ColumnInfo(name = "original_key") val originalKey: String?,
    val tuning: String?,
    val capo: Int,
    /** [com.augusto.cifras.domain.model.SongContent] serializado em JSON. */
    val content: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean,
    @ColumnInfo(name = "transpose_steps") val transposeSteps: Int,
    @ColumnInfo(name = "scroll_speed") val scrollSpeed: Float?,
    /** Título, artista e letra normalizados (sem acento, minúsculas) para a pesquisa. */
    @ColumnInfo(name = "search_text", defaultValue = "") val searchText: String = "",
)

/** Projeção leve usada nas listas. */
data class SongSummaryRow(
    val id: String,
    val title: String,
    val artist: String,
    @ColumnInfo(name = "original_key") val originalKey: String?,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "search_text") val searchText: String,
)
