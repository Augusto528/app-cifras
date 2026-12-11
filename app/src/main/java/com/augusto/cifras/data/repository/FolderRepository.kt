package com.augusto.cifras.data.repository

import com.augusto.cifras.data.dao.FolderDao
import com.augusto.cifras.data.entity.FolderEntity
import com.augusto.cifras.data.entity.FolderScoreEntity
import com.augusto.cifras.data.entity.FolderSongEntity
import com.augusto.cifras.domain.model.Folder
import com.augusto.cifras.domain.model.FolderLinks
import com.augusto.cifras.domain.model.FolderTree
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Pastas e subpastas da biblioteca. As pastas agrupam cifras e partituras (uma mesma cifra pode
 * estar em várias pastas), sem tirá-las da lista principal.
 */
class FolderRepository(
    private val dao: FolderDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun observeAll(): Flow<List<Folder>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    /** Quais cifras e partituras estão em cada pasta. */
    fun observeLinks(): Flow<FolderLinks> =
        combine(dao.observeSongLinks(), dao.observeScoreLinks()) { songs, scores ->
            FolderLinks(
                songs.groupBy({ it.folderId }, { it.songId }).mapValues { it.value.toSet() },
                scores.groupBy({ it.folderId }, { it.scoreId }).mapValues { it.value.toSet() },
            )
        }

    suspend fun getAll(): List<Folder> = dao.getAll().map { it.toDomain() }

    suspend fun create(name: String, parentId: String?): String {
        val id = UUID.randomUUID().toString()
        // Com as pastas já ordenadas à mão, a nova vai para o fim.
        val last = dao.getAll().filter { it.parentId == parentId }.maxOfOrNull { it.position } ?: 0
        dao.upsert(FolderEntity(id, name.trim().ifBlank { "Nova pasta" }, parentId, clock(), position = if (last > 0) last + 1 else 0))
        return id
    }

    suspend fun rename(id: String, name: String) {
        if (name.isNotBlank()) dao.rename(id, name.trim())
    }

    /** Move a pasta para dentro de outra (nulo = início). Recusa mover para dentro dela mesma. */
    suspend fun move(id: String, parentId: String?): Boolean {
        val tree = FolderTree(getAll())
        if (!tree.canMove(id, parentId)) return false
        dao.setParent(id, parentId)
        return true
    }

    suspend fun setColor(id: String, color: Long?) = dao.setColor(id, color)

    /** Grava a nova ordem das pastas irmãs (1, 2, 3...). */
    suspend fun reorder(orderedIds: List<String>) {
        orderedIds.forEachIndexed { i, id -> dao.setPosition(id, i + 1) }
    }

    suspend fun delete(id: String) = dao.deleteKeepingSubfolders(id)

    suspend fun addSongs(folderId: String, songIds: List<String>) {
        if (songIds.isNotEmpty()) dao.addSongs(songIds.map { FolderSongEntity(folderId, it) })
    }

    suspend fun addScores(folderId: String, scoreIds: List<String>) {
        if (scoreIds.isNotEmpty()) dao.addScores(scoreIds.map { FolderScoreEntity(folderId, it) })
    }

    /** Cifras e partituras que já estão na pasta. */
    suspend fun memberIds(folderId: String): Set<String> =
        dao.getSongLinks().filter { it.folderId == folderId }.map { it.songId }.toSet() +
            dao.getScoreLinks().filter { it.folderId == folderId }.map { it.scoreId }

    suspend fun nameOf(folderId: String): String? = dao.getById(folderId)?.name

    suspend fun removeSong(folderId: String, songId: String) = dao.removeSong(folderId, songId)

    suspend fun removeScore(folderId: String, scoreId: String) = dao.removeScore(folderId, scoreId)

    suspend fun saveFromBackup(folder: Folder) =
        dao.upsert(FolderEntity(folder.id, folder.name, folder.parentId, folder.createdAt, folder.color, folder.position))
}

internal fun FolderEntity.toDomain() = Folder(id, name, parentId, createdAt, color, position)
