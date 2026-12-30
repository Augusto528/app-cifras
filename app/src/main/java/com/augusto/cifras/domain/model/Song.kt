package com.augusto.cifras.domain.model

/** Em que pé está uma música para quem estuda. O nome vai no banco e no backup. */
enum class StudyStatus(val label: String) {
    LEARNING("Aprender"),
    REHEARSING("Ensaiando"),
    READY("Pronta"),
    ;

    companion object {
        fun of(name: String?): StudyStatus? = entries.firstOrNull { it.name == name }
    }
}

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val originalKey: String?,
    val tuning: String?,
    val capo: Int,
    val content: SongContent,
    val createdAt: Long,
    val updatedAt: Long,
    val isFavorite: Boolean,
    /** Transposição escolhida pelo usuário, em semitons, aplicada na exibição. */
    val transposeSteps: Int = 0,
    /** Velocidade de rolagem preferida para esta música; nulo usa o padrão. */
    val scrollSpeed: Float? = null,
    /** Lembretes em texto ("repetir refrão 2x"). */
    val notes: String = "",
    /** Anotações à mão sobre a cifra. */
    val ink: SongInk = SongInk.EMPTY,
    /** Andamento em batidas por minuto, para o metrônomo. */
    val bpm: Int? = null,
    /** Duração da música; com ela, a rolagem automática calcula a própria velocidade. */
    val durationSeconds: Int? = null,
    /**
     * Capotraste que você vai usar ao tocar. Nulo segue o [capo] em que a cifra foi escrita.
     * Os acordes exibidos viram as formas para esse capo, mantendo o tom real.
     */
    val playCapo: Int? = null,
    val lastOpenedAt: Long? = null,
    /** Link para ouvir (YouTube etc.); o botão "Ouvir" só aparece com ele e com internet. */
    val listenUrl: String? = null,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    /** Id da versão principal quando esta é outra versão da mesma música; nulo na principal. */
    val versionGroup: String? = null,
    /** Nome curto da versão ("Acústica", "Meu arranjo"). */
    val versionName: String? = null,
    /** Partitura ligada a esta cifra; no palco dá para alternar entre as duas. */
    val scoreId: String? = null,
    /** Áudio de ensaio (MP3 do aparelho), como endereço do Android. */
    val audioUri: String? = null,
    /** Separador da tela inicial. */
    val groupId: String? = null,
    val studyStatus: StudyStatus? = null,
) {
    /** Grupo de versões a que a música pertence (o id da principal). */
    val versionRoot: String get() = versionGroup ?: id
    val effectivePlayCapo: Int get() = playCapo ?: capo
}

/** Dados leves para listas, sem o conteúdo da cifra. */
data class SongSummary(
    val id: String,
    val title: String,
    val artist: String,
    val originalKey: String?,
    val isFavorite: Boolean,
    val updatedAt: Long,
    /** Título, artista e letra normalizados para pesquisa. */
    val searchText: String = "",
    val lastOpenedAt: Long? = null,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    /** Id da versão principal quando esta é outra versão; nulo na principal. */
    val versionGroup: String? = null,
    val versionName: String? = null,
    val listenUrl: String? = null,
    val bpm: Int? = null,
    /** Acordes que a música usa (como escritos, sem repetir). */
    val chords: Set<String> = emptySet(),
    val groupId: String? = null,
    val studyStatus: StudyStatus? = null,
) {
    val versionRoot: String get() = versionGroup ?: id
    val isMainVersion: Boolean get() = versionGroup == null
}

/** Uma edição anterior da cifra. */
data class SongHistoryItem(
    val id: Long,
    val savedAt: Long,
    val title: String,
    val artist: String,
    val originalKey: String?,
    val content: SongContent,
)

/** Repertório com data em que a música entrou. */
data class SongEvent(val name: String, val day: Long)

/** Separador da tela inicial. */
data class LibraryGroup(
    val id: String,
    val name: String,
    val position: Int,
    val collapsed: Boolean,
)
