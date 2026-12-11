package com.augusto.cifras.domain.backup

import com.augusto.cifras.domain.model.SongContent
import kotlinx.serialization.Serializable

/**
 * Arquivo de backup da biblioteca. Documentado em docs/backup-format.md.
 * Campos novos devem ter valor padrão, para que backups antigos continuem abrindo.
 */
@Serializable
data class BackupFile(
    val format: String = FORMAT,
    val formatVersion: Int = CURRENT_VERSION,
    val exportedAt: Long,
    val appVersion: String? = null,
    val songs: List<BackupSong> = emptyList(),
    val setlists: List<BackupSetlist> = emptyList(),
) {
    companion object {
        const val FORMAT = "cifras-backup"
        const val CURRENT_VERSION = 1
    }
}

@Serializable
data class BackupSong(
    val id: String,
    val title: String,
    val artist: String = "",
    val originalKey: String? = null,
    val tuning: String? = null,
    val capo: Int = 0,
    val content: SongContent = SongContent.EMPTY,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val isFavorite: Boolean = false,
    val transposeSteps: Int = 0,
    val scrollSpeed: Float? = null,
    val notes: String = "",
    val ink: com.augusto.cifras.domain.model.SongInk = com.augusto.cifras.domain.model.SongInk.EMPTY,
    val bpm: Int? = null,
    val durationSeconds: Int? = null,
    val playCapo: Int? = null,
)

@Serializable
data class BackupSetlist(
    val id: String,
    val name: String,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    /** Músicas na ordem do repertório (ids de [BackupSong]). */
    val songIds: List<String> = emptyList(),
)
