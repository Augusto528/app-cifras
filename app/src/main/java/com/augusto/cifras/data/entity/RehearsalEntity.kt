package com.augusto.cifras.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Ensaio marcado no calendário: de um repertório ([setlistId]) ou avulso (nulo).
 * Apagar o repertório apaga os ensaios dele.
 */
@Serializable
@Entity(
    tableName = "rehearsals",
    foreignKeys = [
        ForeignKey(
            entity = SetlistEntity::class,
            parentColumns = ["id"],
            childColumns = ["setlist_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("setlist_id")],
)
data class RehearsalEntity(
    @PrimaryKey val id: String,
    /** Dia do ensaio (dias desde 1970-01-01). */
    val day: Long,
    /** Nome ou observação ("Ensaio geral", "19h na igreja"); pode ficar vazio. */
    val title: String = "",
    @ColumnInfo(name = "setlist_id") val setlistId: String? = null,
)

/** Ensaio com o nome do repertório, para mostrar no calendário. */
data class RehearsalRow(
    val id: String,
    val day: Long,
    val title: String,
    @ColumnInfo(name = "setlist_id") val setlistId: String?,
    @ColumnInfo(name = "setlist_name") val setlistName: String?,
)
