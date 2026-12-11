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
    @ColumnInfo(defaultValue = "") val notes: String = "",
    /** [com.augusto.cifras.domain.model.SongInk] em JSON; vazio sem anotações. */
    @ColumnInfo(defaultValue = "") val ink: String = "",
    val bpm: Int? = null,
    @ColumnInfo(name = "duration_seconds") val durationSeconds: Int? = null,
    @ColumnInfo(name = "play_capo") val playCapo: Int? = null,
    @ColumnInfo(name = "last_opened_at") val lastOpenedAt: Long? = null,
    /** Pasta onde a música está; nulo = raiz da biblioteca. */
    @ColumnInfo(name = "folder_id") val folderId: String? = null,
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
    @ColumnInfo(name = "last_opened_at") val lastOpenedAt: Long?,
    @ColumnInfo(name = "folder_id") val folderId: String?,
)
