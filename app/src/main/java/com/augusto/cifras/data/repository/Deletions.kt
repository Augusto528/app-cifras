package com.augusto.cifras.data.repository

import androidx.room.withTransaction
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.data.entity.FolderEntity
import com.augusto.cifras.data.entity.FolderScoreEntity
import com.augusto.cifras.data.entity.FolderSongEntity
import com.augusto.cifras.data.entity.RehearsalEntity
import com.augusto.cifras.data.entity.ScoreEntity
import com.augusto.cifras.data.entity.SetlistEntity
import com.augusto.cifras.data.entity.SetlistSongEntity
import com.augusto.cifras.data.entity.SongEntity
import com.augusto.cifras.data.entity.SongHistoryEntity
import com.augusto.cifras.data.entity.TrashEntity
import com.augusto.cifras.data.entity.TrashKind
import com.augusto.cifras.data.entity.TrashRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File

/** Aviso de "excluído", com a ação de desfazer. */
class UndoEvent(val message: String, val undo: (suspend () -> Unit)?)

/**
 * Exclusões que podem ser desfeitas: antes de apagar, guarda na lixeira tudo o que some junto
 * (pastas, itens de repertório, o PDF) por [TRASH_DAYS] dias e oferece "Desfazer" no aviso da
 * parte de baixo da tela.
 */
class Deletions(
    private val db: AppDatabase,
    private val scoresFolder: () -> File,
    private val trashFolder: File,
    private val songs: com.augusto.cifras.domain.repository.SongRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _events = MutableSharedFlow<UndoEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UndoEvent> = _events.asSharedFlow()

    private fun offer(message: String, undo: suspend () -> Unit) {
        _events.tryEmit(UndoEvent(message, undo))
    }

    /** Aviso simples, sem "Desfazer". */
    fun notice(message: String) {
        _events.tryEmit(UndoEvent(message, null))
    }

    val trash: Flow<List<TrashRow>> get() = db.trashDao().observe()

    private suspend fun keep(kind: TrashKind, title: String, content: TrashContent, fileName: String? = null): Long =
        db.trashDao().insert(TrashEntity(0, kind, title, clock(), fileName, SongContentJson.json.encodeToString(content)))

    suspend fun deleteSong(id: String) {
        val song = db.songDao().getById(id) ?: return
        val kept = db.withTransaction {
            keep(
                TrashKind.SONG, song.title,
                TrashContent(
                    song = song,
                    songLinks = db.folderDao().getSongLinks().filter { it.songId == id },
                    entries = db.setlistDao().getEntriesWithSong(id),
                    versionIds = db.songDao().getVersions(song.versionGroup ?: song.id).map { it.id } - id,
                    history = db.historyDao().getOf(id),
                ),
            ).also { songs.deleteKeepingVersions(id) }
        }
        offer("\"${song.title}\" excluída") { restore(kept) }
    }

    suspend fun deleteScore(id: String) {
        val score = db.scoreDao().getById(id) ?: return
        val kept = db.withTransaction {
            keep(
                TrashKind.SCORE, score.title,
                TrashContent(
                    score = score,
                    scoreLinks = db.folderDao().getScoreLinks().filter { it.scoreId == id },
                    entries = db.setlistDao().getEntriesWithScore(id),
                ),
                score.fileName,
            ).also { db.scoreDao().deleteById(id) }
        }
        withContext(Dispatchers.IO) {
            val file = File(scoresFolder(), score.fileName)
            if (file.exists()) file.renameTo(File(trashFolder.apply { mkdirs() }, score.fileName))
        }
        offer("\"${score.title}\" excluída") { restore(kept) }
    }

    suspend fun deleteFolder(id: String) {
        val dao = db.folderDao()
        val folder = dao.getById(id) ?: return
        val kept = db.withTransaction {
            keep(
                TrashKind.FOLDER, folder.name,
                TrashContent(
                    folder = folder,
                    childFolders = dao.getAll().filter { it.parentId == id }.map { it.id },
                    songLinks = dao.getSongLinks().filter { it.folderId == id },
                    scoreLinks = dao.getScoreLinks().filter { it.folderId == id },
                ),
            ).also { dao.deleteKeepingSubfolders(id) }
        }
        offer("Pasta \"${folder.name}\" excluída") { restore(kept) }
    }

    suspend fun deleteSetlist(id: String) {
        val dao = db.setlistDao()
        val setlist = dao.getSetlist(id) ?: return
        val kept = db.withTransaction {
            keep(
                TrashKind.SETLIST, setlist.name,
                TrashContent(setlist = setlist, entries = dao.getEntriesOf(id), rehearsals = db.rehearsalDao().getOf(id)),
            ).also { dao.deleteSetlist(id) }
        }
        offer("Repertório \"${setlist.name}\" excluído") { restore(kept) }
    }

    /**
     * Traz um item de volta da lixeira. A biblioteca pode ter mudado desde a exclusão: o que ele
     * usava e não existe mais fica de fora, e nada que está na biblioteca é trocado.
     */
    suspend fun restore(trashId: Long) {
        val item = db.trashDao().get(trashId) ?: return
        val c = SongContentJson.json.decodeFromString<TrashContent>(item.content)
        if (item.fileName != null) withContext(Dispatchers.IO) {
            val trashed = File(trashFolder, item.fileName)
            val file = File(scoresFolder(), item.fileName)
            if (trashed.exists() && !file.exists()) check(trashed.renameTo(file)) { "sem espaço para restaurar" }
        }
        db.withTransaction {
            val groups = db.groupDao().getAll().map { it.id }
            c.song?.let { restoreSong(it.copy(groupId = it.groupId?.takeIf(groups::contains)), c) }
            c.score?.let { if (db.scoreDao().getById(it.id) == null) db.scoreDao().upsert(it.copy(groupId = it.groupId?.takeIf(groups::contains))) }
            c.setlist?.let { if (db.setlistDao().getSetlist(it.id) == null) db.setlistDao().upsertSetlist(it) }
            c.folder?.let { restoreFolder(it, c.childFolders) }

            val folders = db.folderDao().getAll().map { it.id }.toSet()
            db.folderDao().addSongs(c.songLinks.filter { it.folderId in folders && db.songDao().getById(it.songId) != null })
            db.folderDao().addScores(c.scoreLinks.filter { it.folderId in folders && db.scoreDao().getById(it.scoreId) != null })
            db.setlistDao().insertEntries(
                c.entries.filter { e ->
                    db.setlistDao().getEntry(e.entryId) == null && db.setlistDao().getSetlist(e.setlistId) != null &&
                        (e.songId == null || db.songDao().getById(e.songId) != null) &&
                        (e.scoreId == null || db.scoreDao().getById(e.scoreId) != null)
                }
            )
            db.rehearsalDao().upsertAll(c.rehearsals.filter { db.rehearsalDao().get(it.id) == null })
            db.trashDao().delete(trashId)
        }
    }

    private suspend fun restoreSong(song: SongEntity, c: TrashContent) {
        val dao = db.songDao()
        if (dao.getById(song.id) != null) return
        // As outras versões podem ter mudado de principal depois da exclusão.
        val root = c.versionIds.firstNotNullOfOrNull { dao.getById(it) }?.let { it.versionGroup ?: it.id }
        val versions = root?.let { dao.getVersions(it) }.orEmpty()
        if (song.versionGroup == null) {
            dao.upsert(song)
            versions.forEach { dao.setVersion(it.id, song.id, it.versionName) }
        } else {
            dao.upsert(song.copy(versionGroup = root))
        }
        c.history.forEach { db.historyDao().insert(it) }
    }

    private suspend fun restoreFolder(folder: FolderEntity, children: List<String>) {
        val dao = db.folderDao()
        if (dao.getById(folder.id) != null) return
        dao.upsert(folder.copy(parentId = folder.parentId?.takeIf { dao.getById(it) != null }))
        // Só as subpastas que ficaram onde a exclusão as deixou.
        children.filter { id -> dao.getById(id)?.let { it.parentId == folder.parentId } == true }.forEach { dao.setParent(it, folder.id) }
    }

    /** Apaga um item da lixeira de vez. */
    suspend fun deleteForever(trashId: Long) {
        db.trashDao().delete(trashId)
        deleteLooseFiles()
    }

    suspend fun deleteRehearsal(id: String) {
        val dao = db.rehearsalDao()
        val rehearsal = dao.get(id) ?: return
        dao.delete(id)
        offer("Ensaio excluído") { dao.upsert(rehearsal) }
    }

    suspend fun removeEntry(entryId: Long, title: String) {
        val dao = db.setlistDao()
        val entry = dao.getEntry(entryId) ?: return
        dao.deleteEntry(entryId)
        offer("\"$title\" tirada do repertório") { dao.insertEntries(listOf(entry)) }
    }

    /** Apaga de vez o que está na lixeira há [days] dias ou mais; 0 apaga tudo. */
    suspend fun emptyTrash(days: Int = TRASH_DAYS) {
        db.trashDao().deleteUntil(clock() - days * DAY_MS)
        deleteLooseFiles()
    }

    private suspend fun deleteLooseFiles() = withContext(Dispatchers.IO) {
        val files = trashFolder.listFiles().orEmpty()
        val kept = db.trashDao().fileNames().toSet()
        files.filter { it.name !in kept }.forEach { it.delete() }
    }

    companion object {
        const val TRASH_DAYS = 30
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}

/** Tudo o que some junto com um item excluído. */
@Serializable
data class TrashContent(
    val song: SongEntity? = null,
    val score: ScoreEntity? = null,
    val setlist: SetlistEntity? = null,
    val folder: FolderEntity? = null,
    val childFolders: List<String> = emptyList(),
    val songLinks: List<FolderSongEntity> = emptyList(),
    val scoreLinks: List<FolderScoreEntity> = emptyList(),
    val entries: List<SetlistSongEntity> = emptyList(),
    val versionIds: List<String> = emptyList(),
    val history: List<SongHistoryEntity> = emptyList(),
    val rehearsals: List<RehearsalEntity> = emptyList(),
)
