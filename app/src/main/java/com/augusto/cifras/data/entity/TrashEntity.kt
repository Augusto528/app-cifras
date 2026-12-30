package com.augusto.cifras.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Item excluído, com tudo o que sumiu junto ([content]), para restaurar depois. */
@Entity(tableName = "trash")
data class TrashEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: TrashKind,
    val title: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long,
    /** PDF guardado na pasta da lixeira (só partituras). */
    @ColumnInfo(name = "file_name") val fileName: String?,
    /** [com.augusto.cifras.data.repository.TrashContent] em JSON. */
    val content: String,
)

enum class TrashKind(val label: String) { SONG("Cifra"), SCORE("Partitura"), SETLIST("Repertório"), FOLDER("Pasta") }

/** Projeção leve para a lista da lixeira. */
data class TrashRow(
    val id: Long,
    val kind: TrashKind,
    val title: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long,
)
