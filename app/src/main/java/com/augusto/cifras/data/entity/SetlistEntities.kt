package com.augusto.cifras.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "setlists")
data class SetlistEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /** Dia do culto, show ou ensaio (dias desde 1970-01-01); nulo = sem data. */
    @ColumnInfo(name = "event_date") val eventDate: Long? = null,
)

/**
 * Um item de um repertório: uma cifra ([songId]) ou uma partitura ([scoreId]); só um dos dois.
 * O mesmo item pode aparecer mais de uma vez.
 */
@Serializable
@Entity(
    tableName = "setlist_songs",
    foreignKeys = [
        ForeignKey(
            entity = SetlistEntity::class,
            parentColumns = ["id"],
            childColumns = ["setlist_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ScoreEntity::class,
            parentColumns = ["id"],
            childColumns = ["score_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("setlist_id"), Index("song_id"), Index("score_id")],
)
data class SetlistSongEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "entry_id") val entryId: Long = 0,
    @ColumnInfo(name = "setlist_id") val setlistId: String,
    @ColumnInfo(name = "song_id") val songId: String? = null,
    @ColumnInfo(name = "score_id") val scoreId: String? = null,
    val position: Int,
    /** Tom só neste repertório (semitons); nulo = o tom salvo na música. */
    @ColumnInfo(name = "transpose_steps") val transposeSteps: Int? = null,
    /** Capotraste só neste repertório; nulo = o da música. */
    @ColumnInfo(name = "play_capo") val playCapo: Int? = null,
    /** Separador: sem música nem partitura, só este título ("Louvor", "Intervalo"). */
    val label: String? = null,
    /** Lembrete deste item neste repertório ("entrar só no refrão"). */
    val note: String? = null,
    /** Cor do separador (ARGB). */
    val color: Long? = null,
    /** Partes recolhidas da música neste repertório ("1,3"); nulo = nenhuma. */
    val collapsed: String? = null,
)

data class SetlistSummaryRow(
    val id: String,
    val name: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "song_count") val songCount: Int,
    @ColumnInfo(name = "event_date") val eventDate: Long? = null,
    @ColumnInfo(name = "total_seconds") val totalSeconds: Int = 0,
    @ColumnInfo(name = "untimed") val untimed: Int = 0,
)

data class SetlistEntryRow(
    @ColumnInfo(name = "entry_id") val entryId: Long,
    val position: Int,
    @ColumnInfo(name = "song_id") val songId: String?,
    @ColumnInfo(name = "score_id") val scoreId: String?,
    val title: String,
    val artist: String,
    @ColumnInfo(name = "original_key") val originalKey: String?,
    @ColumnInfo(name = "transpose_steps") val transposeSteps: Int?,
    @ColumnInfo(name = "play_capo") val playCapo: Int?,
    val label: String? = null,
    val note: String? = null,
    val color: Long? = null,
    val collapsed: String? = null,
    @ColumnInfo(name = "song_transpose") val songTranspose: Int? = null,
    /** Capotraste com que o item é tocado. */
    @ColumnInfo(name = "played_capo") val playedCapo: Int? = null,
)
