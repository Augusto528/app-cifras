package com.augusto.cifras.data.repository

import androidx.room.withTransaction
import com.augusto.cifras.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.io.File

/** Aviso de "excluído", com a ação de desfazer. */
class UndoEvent(val message: String, val undo: (suspend () -> Unit)?)

/**
 * Exclusões que podem ser desfeitas: antes de apagar, guarda tudo o que some junto (pastas,
 * itens de repertório, o PDF) e oferece "Desfazer" no aviso da parte de baixo da tela.
 */
class Deletions(
    private val db: AppDatabase,
    private val scoresFolder: () -> File,
    private val trashFolder: File,
    private val songs: com.augusto.cifras.domain.repository.SongRepository,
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

    suspend fun deleteSong(id: String) {
        val song = db.songDao().getById(id) ?: return
        val links = db.folderDao().getSongLinks().filter { it.songId == id }
        val entries = db.setlistDao().getEntriesWithSong(id)
        // As outras versões podem mudar de principal; guarda como estavam.
        val versions = db.songDao().getVersions(song.versionGroup ?: song.id)
        val history = db.historyDao().getOf(id)
        songs.deleteKeepingVersions(id)
        offer("\"${song.title}\" excluída") {
            db.withTransaction {
                db.songDao().upsert(song)
                versions.forEach { db.songDao().upsert(it) }
                history.forEach { db.historyDao().insert(it) }
                db.folderDao().addSongs(links)
                if (entries.isNotEmpty()) db.setlistDao().insertEntries(entries)
            }
        }
    }

    suspend fun deleteScore(id: String) {
        val score = db.scoreDao().getById(id) ?: return
        val links = db.folderDao().getScoreLinks().filter { it.scoreId == id }
        val entries = db.setlistDao().getEntriesWithScore(id)
        db.scoreDao().deleteById(id)
        // O PDF vai para uma lixeira do app até o app ser aberto de novo.
        val file = File(scoresFolder(), score.fileName)
        val trashed = File(trashFolder.apply { mkdirs() }, score.fileName)
        withContext(Dispatchers.IO) { if (file.exists()) file.renameTo(trashed) }
        offer("\"${score.title}\" excluída") {
            withContext(Dispatchers.IO) { if (trashed.exists()) trashed.renameTo(file) }
            db.withTransaction {
                db.scoreDao().upsert(score)
                db.folderDao().addScores(links)
                if (entries.isNotEmpty()) db.setlistDao().insertEntries(entries)
            }
        }
    }

    suspend fun deleteFolder(id: String) {
        val dao = db.folderDao()
        val folder = dao.getById(id) ?: return
        val children = dao.getAll().filter { it.parentId == id }.map { it.id }
        val songLinks = dao.getSongLinks().filter { it.folderId == id }
        val scoreLinks = dao.getScoreLinks().filter { it.folderId == id }
        dao.deleteKeepingSubfolders(id)
        offer("Pasta \"${folder.name}\" excluída") {
            db.withTransaction {
                dao.upsert(folder)
                children.forEach { dao.setParent(it, id) }
                dao.addSongs(songLinks)
                dao.addScores(scoreLinks)
            }
        }
    }

    suspend fun deleteSetlist(id: String) {
        val dao = db.setlistDao()
        val setlist = dao.getSetlist(id) ?: return
        val entries = dao.getEntriesOf(id)
        val rehearsals = db.rehearsalDao().getOf(id)
        dao.deleteSetlist(id)
        offer("Repertório \"${setlist.name}\" excluído") {
            db.withTransaction {
                dao.upsertSetlist(setlist)
                if (entries.isNotEmpty()) dao.insertEntries(entries)
                if (rehearsals.isNotEmpty()) db.rehearsalDao().upsertAll(rehearsals)
            }
        }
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

    /** Esvazia a lixeira de PDFs (chamado ao abrir o app). */
    fun emptyTrash() {
        trashFolder.listFiles()?.forEach { it.delete() }
    }
}
