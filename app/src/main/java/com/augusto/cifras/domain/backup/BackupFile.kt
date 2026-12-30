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
    /** Partituras; os PDFs vão no mesmo arquivo .zip, em scores/<id>.pdf. */
    val scores: List<BackupScore> = emptyList(),
    /** Pastas e subpastas. */
    val folders: List<BackupFolder> = emptyList(),
    /** Separadores da tela inicial. */
    val groups: List<BackupGroup> = emptyList(),
    /** Ensaios avulsos (os de repertório vão em [BackupSetlist.rehearsals]). */
    val rehearsals: List<BackupRehearsal> = emptyList(),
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
    /** Pastas onde a música está (ids de [BackupFile.folders]). */
    val folderIds: List<String> = emptyList(),
    /** Formato da versão 26, quando cada música ficava numa pasta só. */
    val folderId: String? = null,
    val listenUrl: String? = null,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    /** Id da versão principal (outra [BackupSong]) quando esta é uma versão dela. */
    val versionGroup: String? = null,
    val versionName: String? = null,
    /** Partitura ligada (id de [BackupScore]). */
    val scoreId: String? = null,
    /** Áudio de ensaio: endereço no aparelho de origem (o arquivo não vai no backup). */
    val audioUri: String? = null,
    /** Separador da tela inicial (id de [BackupGroup]). */
    val groupId: String? = null,
    /** Situação de estudo: LEARNING, REHEARSING ou READY; nulo = sem situação. */
    val studyStatus: String? = null,
) {
    val allFolderIds: List<String> get() = (folderIds + listOfNotNull(folderId)).distinct()
}

@Serializable
data class BackupGroup(
    val id: String,
    val name: String,
    val position: Int = 0,
    val collapsed: Boolean = false,
)

@Serializable
data class BackupSetlist(
    val id: String,
    val name: String,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    /** Músicas na ordem do repertório (ids de [BackupSong]). */
    val songIds: List<String> = emptyList(),
    /**
     * Itens na ordem, com cifras e partituras: "song:<id>", "score:<id>" ou "sep:<título>"
     * (separador). Quando vazio
     * (backups antigos), vale [songIds].
     */
    val items: List<String> = emptyList(),
    /** Tom e capo próprios de cada item, na mesma ordem de [items] (nulo = o da música). */
    val itemKeys: List<BackupItemKey?> = emptyList(),
    /** Dia do evento (dias desde 1970-01-01); nulo = sem data. */
    val eventDate: Long? = null,
    /** Ensaios deste repertório. */
    val rehearsals: List<BackupRehearsal> = emptyList(),
)

@Serializable
data class BackupRehearsal(
    val id: String,
    /** Dia do ensaio (dias desde 1970-01-01). */
    val day: Long,
    val title: String = "",
)

@Serializable
data class BackupItemKey(
    val transposeSteps: Int? = null,
    val playCapo: Int? = null,
    /** Lembrete do item neste repertório. */
    val note: String? = null,
    /** Cor do separador. */
    val color: Long? = null,
    /** Partes da música recolhidas neste repertório (número da seção, a partir de 0). */
    val collapsed: List<Int> = emptyList(),
)

@Serializable
data class BackupScore(
    val id: String,
    val title: String,
    val artist: String = "",
    val pageCount: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val ink: com.augusto.cifras.domain.model.SongInk = com.augusto.cifras.domain.model.SongInk.EMPTY,
    val cropMargins: Boolean = false,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val folderIds: List<String> = emptyList(),
    val folderId: String? = null,
    val groupId: String? = null,
    /** Páginas (a partir de 0) na ordem em que são tocadas; vazia = a do PDF. */
    val pageOrder: List<Int> = emptyList(),
    /** Marcadores para pular a uma página. */
    val markers: List<com.augusto.cifras.domain.model.ScoreMarker> = emptyList(),
) {
    val allFolderIds: List<String> get() = (folderIds + listOfNotNull(folderId)).distinct()
}

@Serializable
data class BackupFolder(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val createdAt: Long = 0,
    val color: Long? = null,
    val position: Int = 0,
)
