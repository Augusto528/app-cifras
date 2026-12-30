package com.augusto.cifras.domain.backup

import com.augusto.cifras.domain.music.TextNormalizer

/** O que fazer com músicas do backup que já existem na biblioteca. */
enum class ConflictStrategy {
    /** Mantém a música da biblioteca e ignora a do backup. */
    SKIP,
    /** Troca a música da biblioteca pela do backup. */
    REPLACE,
    /** Guarda as duas: a do backup entra como uma música nova. */
    KEEP_BOTH,
}

/** Música que já está na biblioteca, para comparação. */
data class ExistingSong(
    val id: String,
    val title: String,
    val artist: String,
    val fingerprint: String,
)

data class SongConflict(val incoming: BackupSong, val existing: ExistingSong)

/** Análise do backup antes de restaurar: nada é gravado aqui. */
data class RestorePlan(
    val newSongs: List<BackupSong>,
    /** Músicas iguais às da biblioteca (mesmo conteúdo): sempre ignoradas. */
    val identical: List<SongConflict>,
    /** Mesma música (mesmo id ou mesmo título e artista) com conteúdo diferente. */
    val conflicts: List<SongConflict>,
    val setlists: List<BackupSetlist>,
)

/** Decisões finais, prontas para gravar. */
data class RestoreActions(
    val insert: List<BackupSong>,
    val replace: List<Pair<String, BackupSong>>,
    /** Id da música no backup -> id que ela terá na biblioteca (para montar os repertórios). */
    val idMap: Map<String, String>,
)

object BackupPlanner {

    fun fingerprint(title: String, artist: String, contentJson: String): String =
        TextNormalizer.normalize(title) + "|" + TextNormalizer.normalize(artist) + "|" + contentJson.hashCode()

    private fun sameSongKey(title: String, artist: String) =
        TextNormalizer.normalize(title) + "|" + TextNormalizer.normalize(artist)

    fun plan(
        backup: BackupFile,
        existing: List<ExistingSong>,
        fingerprintOf: (BackupSong) -> String,
    ): RestorePlan {
        val byId = existing.associateBy { it.id }
        val byKey = existing.groupBy { sameSongKey(it.title, it.artist) }
        val newSongs = mutableListOf<BackupSong>()
        val identical = mutableListOf<SongConflict>()
        val conflicts = mutableListOf<SongConflict>()

        // O mesmo arquivo pode trazer a mesma música duas vezes; considera só a primeira.
        val songs = backup.songs.distinctBy { it.id }
        val prints = songs.associate { it.id to fingerprintOf(it) }
        fun sameSong(song: BackupSong) = byKey[sameSongKey(song.title, song.artist)].orEmpty()

        // Versões têm o mesmo título e artista: primeiro casam as de mesmo id e as iguais, e cada música
        // que sobra na biblioteca só pode ser trocada por uma do arquivo.
        val matches = songs.mapNotNull { s ->
            (byId[s.id] ?: sameSong(s).firstOrNull { it.fingerprint == prints[s.id] })?.let { s.id to it }
        }.toMap(HashMap())
        val taken = matches.values.mapTo(HashSet()) { it.id }
        for (song in songs) {
            val match = matches[song.id] ?: sameSong(song).firstOrNull { taken.add(it.id) }
            when {
                match == null -> newSongs += song
                match.fingerprint == prints[song.id] -> identical += SongConflict(song, match)
                else -> conflicts += SongConflict(song, match)
            }
        }
        return RestorePlan(newSongs, identical, conflicts, backup.setlists)
    }

    fun resolve(
        plan: RestorePlan,
        strategy: ConflictStrategy,
        newId: () -> String,
        existingIds: Set<String>,
    ): RestoreActions {
        val insert = mutableListOf<BackupSong>()
        val replace = mutableListOf<Pair<String, BackupSong>>()
        val idMap = mutableMapOf<String, String>()

        for (song in plan.newSongs) {
            // Se o id já for usado (caso raro), gera outro.
            val id = if (song.id in existingIds) newId() else song.id
            insert += song.copy(id = id)
            idMap[song.id] = id
        }
        for (c in plan.identical) idMap[c.incoming.id] = c.existing.id
        for (c in plan.conflicts) {
            when (strategy) {
                ConflictStrategy.SKIP -> idMap[c.incoming.id] = c.existing.id
                ConflictStrategy.REPLACE -> {
                    replace += c.existing.id to c.incoming.copy(id = c.existing.id)
                    idMap[c.incoming.id] = c.existing.id
                }
                ConflictStrategy.KEEP_BOTH -> {
                    val id = newId()
                    insert += c.incoming.copy(id = id)
                    idMap[c.incoming.id] = id
                }
            }
        }
        return RestoreActions(insert, replace, idMap)
    }
}
