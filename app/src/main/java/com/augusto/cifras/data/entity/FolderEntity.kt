package com.augusto.cifras.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** Pasta de cima; nulo = raiz. */
    @ColumnInfo(name = "parent_id") val parentId: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    /** Cor da pasta (ARGB); nula = padrão. */
    val color: Long? = null,
    /** Ordem escolhida à mão entre as pastas irmãs; 0 = ainda não ordenada (vai por nome). */
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
)

/** Cifra dentro de uma pasta. Uma cifra pode estar em várias pastas e continua na biblioteca. */
@Serializable
@Entity(
    tableName = "folder_songs",
    primaryKeys = ["folder_id", "song_id"],
    foreignKeys = [
        ForeignKey(entity = FolderEntity::class, parentColumns = ["id"], childColumns = ["folder_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = SongEntity::class, parentColumns = ["id"], childColumns = ["song_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("song_id")],
)
data class FolderSongEntity(
    @ColumnInfo(name = "folder_id") val folderId: String,
    @ColumnInfo(name = "song_id") val songId: String,
)

/** Partitura dentro de uma pasta. */
@Serializable
@Entity(
    tableName = "folder_scores",
    primaryKeys = ["folder_id", "score_id"],
    foreignKeys = [
        ForeignKey(entity = FolderEntity::class, parentColumns = ["id"], childColumns = ["folder_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ScoreEntity::class, parentColumns = ["id"], childColumns = ["score_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("score_id")],
)
data class FolderScoreEntity(
    @ColumnInfo(name = "folder_id") val folderId: String,
    @ColumnInfo(name = "score_id") val scoreId: String,
)
