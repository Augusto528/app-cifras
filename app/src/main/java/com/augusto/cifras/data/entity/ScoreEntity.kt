package com.augusto.cifras.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "scores")
data class ScoreEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "page_count") val pageCount: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "last_opened_at") val lastOpenedAt: Long? = null,
    /** Anotações à mão por página ([com.augusto.cifras.domain.model.SongInk] em JSON). */
    @ColumnInfo(defaultValue = "") val ink: String = "",
    /** Não é mais usado (as pastas ficam em folder_scores); mantido para não refazer a tabela. */
    @ColumnInfo(name = "folder_id") val folderId: String? = null,
    /** Última página aberta, para voltar a ela. */
    @ColumnInfo(name = "last_page") val lastPage: Int? = null,
    /** Cortar as margens brancas das páginas. */
    @ColumnInfo(name = "crop_margins", defaultValue = "0") val cropMargins: Boolean = false,
    @ColumnInfo(name = "play_count", defaultValue = "0") val playCount: Int = 0,
    @ColumnInfo(name = "last_played_at") val lastPlayedAt: Long? = null,
    @ColumnInfo(name = "is_favorite", defaultValue = "0") val isFavorite: Boolean = false,
    @ColumnInfo(name = "group_id") val groupId: String? = null,
    /** Páginas na ordem em que são tocadas ("0,1,2,1"); vazio = a do PDF. */
    @ColumnInfo(name = "page_order", defaultValue = "") val pageOrder: String = "",
    /** Lista de [com.augusto.cifras.domain.model.ScoreMarker] em JSON; vazio = nenhum. */
    @ColumnInfo(defaultValue = "") val markers: String = "",
)
