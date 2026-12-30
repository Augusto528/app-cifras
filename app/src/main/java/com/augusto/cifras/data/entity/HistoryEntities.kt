package com.augusto.cifras.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Como a cifra estava antes de uma edição, para poder voltar. */
@Serializable
@Entity(
    tableName = "song_history",
    foreignKeys = [
        ForeignKey(entity = SongEntity::class, parentColumns = ["id"], childColumns = ["song_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("song_id")],
)
data class SongHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "song_id") val songId: String,
    @ColumnInfo(name = "saved_at") val savedAt: Long,
    val title: String,
    val artist: String,
    @ColumnInfo(name = "original_key") val originalKey: String?,
    /** [com.augusto.cifras.domain.model.SongContent] em JSON. */
    val content: String,
)

/** Separador da tela inicial ("Louvor", "Natal"): agrupa cifras e pode ser recolhido. */
@Serializable
@Entity(tableName = "library_groups")
data class LibraryGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    @ColumnInfo(defaultValue = "0") val collapsed: Boolean = false,
)

/** Evento (repertório com data) em que uma música entrou. */
data class SongEventRow(
    val name: String,
    @ColumnInfo(name = "event_date") val eventDate: Long,
)

/** Último evento de cada música (pelo id da versão principal). */
data class LastEventRow(
    val root: String,
    val day: Long,
)
