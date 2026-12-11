package com.augusto.cifras.data.repository

import com.augusto.cifras.data.dao.FolderDao
import com.augusto.cifras.data.entity.FolderEntity
import com.augusto.cifras.domain.model.Folder
import com.augusto.cifras.domain.model.FolderTree
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Pastas e subpastas da biblioteca, para cifras e partituras. */
class FolderRepository(
    private val dao: FolderDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun observeAll(): Flow<List<Folder>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getAll(): List<Folder> = dao.getAll().map { it.toDomain() }

    suspend fun create(name: String, parentId: String?): String {
        val id = UUID.randomUUID().toString()
        dao.upsert(FolderEntity(id, name.trim().ifBlank { "Nova pasta" }, parentId, clock()))
        return id
    }

    suspend fun rename(id: String, name: String) {
        if (name.isNotBlank()) dao.rename(id, name.trim())
    }

    /** Move a pasta para dentro de outra (nulo = raiz). Recusa mover para dentro dela mesma. */
    suspend fun move(id: String, parentId: String?): Boolean {
        val tree = FolderTree(getAll())
        if (!tree.canMove(id, parentId)) return false
        dao.setParent(id, parentId)
        return true
    }

    suspend fun delete(id: String) = dao.deleteKeepingContent(id)

    suspend fun moveSongs(ids: List<String>, folderId: String?) {
        if (ids.isNotEmpty()) dao.setSongsFolder(ids, folderId)
    }

    suspend fun moveScores(ids: List<String>, folderId: String?) {
        if (ids.isNotEmpty()) dao.setScoresFolder(ids, folderId)
    }

    suspend fun saveFromBackup(folder: Folder) =
        dao.upsert(FolderEntity(folder.id, folder.name, folder.parentId, folder.createdAt))
}

internal fun FolderEntity.toDomain() = Folder(id, name, parentId, createdAt)
