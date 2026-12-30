package com.augusto.cifras.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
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
    /** Não é mais usado (as pastas ficam em folder_songs); mantido para não refazer a tabela. */
    @ColumnInfo(name = "folder_id") val folderId: String? = null,
    /** Link para ouvir a música (YouTube, por exemplo). */
    @ColumnInfo(name = "listen_url") val listenUrl: String? = null,
    @ColumnInfo(name = "play_count", defaultValue = "0") val playCount: Int = 0,
    @ColumnInfo(name = "last_played_at") val lastPlayedAt: Long? = null,
    /** Músicas com o mesmo grupo são versões umas das outras; o id do grupo é o da principal. */
    @ColumnInfo(name = "version_group") val versionGroup: String? = null,
    @ColumnInfo(name = "version_name") val versionName: String? = null,
    /** Acordes usados, separados por espaço, para o filtro por acorde; nulo = ainda não calculado. */
    @ColumnInfo(name = "chord_text") val chordText: String? = null,
    /** Partitura ligada a esta cifra (alternar no palco). */
    @ColumnInfo(name = "score_id") val scoreId: String? = null,
    /** Áudio de ensaio escolhido no aparelho (permissão guardada pelo Android). */
    @ColumnInfo(name = "audio_uri") val audioUri: String? = null,
    /** Separador da tela inicial onde a música aparece; nulo = sem separador. */
    @ColumnInfo(name = "group_id") val groupId: String? = null,
    /** Nome de [com.augusto.cifras.domain.model.StudyStatus]; nulo = sem situação. */
    @ColumnInfo(name = "study_status") val studyStatus: String? = null,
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
    @ColumnInfo(name = "play_count") val playCount: Int = 0,
    @ColumnInfo(name = "last_played_at") val lastPlayedAt: Long? = null,
    @ColumnInfo(name = "version_group") val versionGroup: String? = null,
    @ColumnInfo(name = "version_name") val versionName: String? = null,
    @ColumnInfo(name = "listen_url") val listenUrl: String? = null,
    val bpm: Int? = null,
    @ColumnInfo(name = "chord_text") val chordText: String? = null,
    @ColumnInfo(name = "group_id") val groupId: String? = null,
    @ColumnInfo(name = "study_status") val studyStatus: String? = null,
)
