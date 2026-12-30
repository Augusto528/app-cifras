package com.augusto.cifras.data.sync

import androidx.room.withTransaction
import com.augusto.cifras.data.backup.BackupRepository
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.data.entity.FolderEntity
import com.augusto.cifras.data.entity.FolderScoreEntity
import com.augusto.cifras.data.entity.FolderSongEntity
import com.augusto.cifras.data.entity.LibraryGroupEntity
import com.augusto.cifras.data.entity.RehearsalEntity
import com.augusto.cifras.data.entity.ScoreEntity
import com.augusto.cifras.data.entity.SetlistEntity
import com.augusto.cifras.data.entity.SetlistSongEntity
import com.augusto.cifras.data.entity.SongHistoryEntity
import com.augusto.cifras.data.repository.RoomSongRepository
import com.augusto.cifras.data.repository.SongContentJson
import com.augusto.cifras.domain.backup.BackupFile
import com.augusto.cifras.domain.backup.BackupFolder
import com.augusto.cifras.domain.backup.BackupGroup
import com.augusto.cifras.domain.backup.BackupRehearsal
import com.augusto.cifras.domain.backup.BackupScore
import com.augusto.cifras.domain.backup.BackupSetlist
import com.augusto.cifras.domain.backup.BackupSong
import com.augusto.cifras.domain.sync.SyncMerge
import com.augusto.cifras.domain.sync.SyncState
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Resultado de juntar a biblioteca com a dos outros aparelhos. */
data class Reconciled(
    val state: SyncState,
    /** Partituras que outro aparelho excluiu: o PDF daqui pode ser apagado. */
    val removedScores: List<String>,
)

/** Lê e grava a biblioteca local para a sincronização, no mesmo formato de itens do backup. */
class SyncLibrary(
    private val db: AppDatabase,
    private val backup: BackupRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = Json(from = SongContentJson.json) { encodeDefaults = true }

    /**
     * Junta a biblioteca com o estado dos outros aparelhos e grava o que mudou. Tudo numa transação,
     * para uma edição feita durante a sincronização não se perder.
     */
    suspend fun reconcile(state: SyncState, peers: List<SyncState>): Reconciled = db.withTransaction {
        val local = toRecords(backup.snapshot())
        val merged = peers.fold(SyncMerge.observe(state, local, clock()), SyncMerge::merge)
        Reconciled(merged, apply(merged, local))
    }

    private suspend fun apply(merged: SyncState, local: Map<String, JsonObject>): List<String> {
        val removed = local.keys.filter { merged.records[it]?.alive == false }
        for (key in removed) {
            val id = key.substringAfter(':')
            when (key.substringBefore(':')) {
                SONG -> db.songDao().deleteById(id)
                SCORE -> db.scoreDao().deleteById(id)
                SETLIST -> db.setlistDao().deleteSetlist(id)
                FOLDER -> db.folderDao().deleteById(id)
                GROUP -> db.groupDao().delete(id)
                REHEARSAL -> db.rehearsalDao().delete(id)
            }
        }
        // Só o que está diferente aqui; campos que esta versão do app não conhece são ignorados.
        val changed = merged.records.filter { (key, record) ->
            val mine = local[key]
            record.alive && (mine == null || mine.any { (name, value) -> record.fields[name] != value })
        }
        fun <T> of(type: String, serializer: KSerializer<T>): List<T> = changed
            .filterKeys { it.startsWith("$type:") }
            .map { (key, record) -> json.decodeFromJsonElement(serializer, fromRecord(key.substringAfter(':'), record.fields)) }

        for (f in of(FOLDER, BackupFolder.serializer())) {
            db.folderDao().upsert(FolderEntity(f.id, f.name, f.parentId, f.createdAt, f.color, f.position))
        }
        val groups = db.groupDao().getAll().associateBy { it.id }
        for (g in of(GROUP, BackupGroup.serializer())) {
            db.groupDao().upsert(LibraryGroupEntity(g.id, g.name, g.position, groups[g.id]?.collapsed ?: false))
        }
        val folderIds = db.folderDao().getAll().map { it.id }.toSet()
        for (s in of(SCORE, BackupScore.serializer())) {
            // O id vira nome de arquivo: só letras, números e hífen.
            if (!s.id.matches(SAFE_ID)) continue
            val old = db.scoreDao().getById(s.id)
            db.scoreDao().upsert(
                ScoreEntity(
                    id = s.id, title = s.title, artist = s.artist, fileName = old?.fileName ?: "${s.id}.pdf",
                    pageCount = s.pageCount, createdAt = s.createdAt, updatedAt = s.updatedAt,
                    lastOpenedAt = old?.lastOpenedAt, ink = SongContentJson.encodeInk(s.ink), lastPage = old?.lastPage,
                    cropMargins = s.cropMargins, playCount = s.playCount, lastPlayedAt = s.lastPlayedAt,
                    isFavorite = s.isFavorite, groupId = s.groupId, pageOrder = s.pageOrder.joinToString(","),
                    markers = SongContentJson.encodeMarkers(s.markers),
                )
            )
            db.folderDao().clearScore(s.id)
            db.folderDao().addScores(s.folderIds.filter { it in folderIds }.map { FolderScoreEntity(it, s.id) })
        }
        for (s in of(SONG, BackupSong.serializer())) {
            val old = db.songDao().getById(s.id)
            val new = with(backup) { s.toEntity() }.copy(lastOpenedAt = old?.lastOpenedAt, audioUri = old?.audioUri)
            // A cifra daqui vai para o histórico: se os dois aparelhos editaram, nada se perde.
            if (old != null && old.content != new.content) {
                db.historyDao().insert(
                    SongHistoryEntity(
                        songId = old.id, savedAt = clock(), title = old.title, artist = old.artist,
                        originalKey = old.originalKey, content = old.content,
                    )
                )
                db.historyDao().prune(old.id, RoomSongRepository.HISTORY_KEEP)
            }
            db.songDao().upsert(new)
            db.folderDao().clearSong(s.id)
            db.folderDao().addSongs(s.folderIds.filter { it in folderIds }.map { FolderSongEntity(it, s.id) })
        }
        val setlists = of(SETLIST, BackupSetlist.serializer())
        if (setlists.isNotEmpty()) {
            val songIds = db.songDao().getAll().map { it.id }.toSet()
            val scoreIds = db.scoreDao().getAll().map { it.id }.toSet()
            for (s in setlists) {
                val old = db.setlistDao().getEntriesOf(s.id)
                val items = backup.entriesOf(s, { id -> id.takeIf { it in songIds } }, { id -> id.takeIf { it in scoreIds } })
                db.setlistDao().upsertSetlist(SetlistEntity(s.id, s.name, s.createdAt, s.updatedAt, s.eventDate))
                db.setlistDao().deleteEntriesOf(s.id)
                db.setlistDao().insertEntries(keepIds(old, items).mapIndexed { i, e -> e.copy(setlistId = s.id, position = i) })
                db.rehearsalDao().deleteOf(s.id)
                db.rehearsalDao().upsertAll(s.rehearsals.map { RehearsalEntity(it.id, it.day, it.title, s.id) })
            }
        }
        for (r in of(REHEARSAL, BackupRehearsal.serializer())) {
            db.rehearsalDao().upsert(RehearsalEntity(r.id, r.day, r.title, null))
        }
        return removed.filter { it.startsWith("$SCORE:") }.map { it.substringAfter(':') }
    }

    /** Itens que já estavam no repertório mantêm o id, para não atrapalhar quem está com ele aberto. */
    private fun keepIds(old: List<SetlistSongEntity>, new: List<SetlistSongEntity>): List<SetlistSongEntity> {
        val free = old.toMutableList()
        return new.map { item ->
            val same = free.firstOrNull { it.songId == item.songId && it.scoreId == item.scoreId && it.label == item.label }
            if (same == null) item else item.copy(entryId = same.entryId).also { free -= same }
        }
    }

    private fun toRecords(file: BackupFile): Map<String, JsonObject> = buildMap {
        fun <T> add(type: String, serializer: KSerializer<T>, items: List<T>) = items.forEach {
            val all = json.encodeToJsonElement(serializer, it) as JsonObject
            val id = (all.getValue("id") as JsonPrimitive).content
            // Fora: o que é só deste aparelho e o que o formato antigo do backup repete.
            put("$type:$id", JsonObject(all - setOf("id", "folderId", "audioUri", "collapsed")))
        }
        add(FOLDER, BackupFolder.serializer(), file.folders)
        add(GROUP, BackupGroup.serializer(), file.groups)
        add(SCORE, BackupScore.serializer(), file.scores.map { it.copy(folderIds = it.folderIds.sorted()) })
        add(SONG, BackupSong.serializer(), file.songs.map { it.copy(folderIds = it.folderIds.sorted()) })
        add(REHEARSAL, BackupRehearsal.serializer(), file.rehearsals)
        for (s in file.setlists) {
            add(SETLIST, BackupSetlist.serializer(), listOf(s.copy(rehearsals = s.rehearsals.sortedBy { it.id })))
            // A lista e os ajustes de cada item andam juntos: separados, o tom iria parar na música errada.
            val key = "$SETLIST:${s.id}"
            val fields = getValue(key)
            put(key, JsonObject(fields - ENTRY_FIELDS - "songIds" + (ENTRIES to JsonObject(fields.filterKeys { it in ENTRY_FIELDS }))))
        }
    }

    private fun fromRecord(id: String, fields: Map<String, JsonElement>): JsonObject =
        JsonObject(fields - ENTRIES + (fields[ENTRIES] as? JsonObject).orEmpty() + ("id" to JsonPrimitive(id)))

    companion object {
        const val SONG = "song"
        const val SCORE = "score"
        private const val SETLIST = "setlist"
        private const val FOLDER = "folder"
        private const val GROUP = "group"
        private const val REHEARSAL = "rehearsal"
        private const val ENTRIES = "entries"
        private val ENTRY_FIELDS = setOf("items", "itemKeys")
        val SAFE_ID = Regex("[A-Za-z0-9-]{1,64}")
    }
}
