package com.augusto.cifras.data.repository

import com.augusto.cifras.data.dao.LibraryGroupDao
import com.augusto.cifras.data.entity.LibraryGroupEntity
import com.augusto.cifras.domain.model.LibraryGroup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Separadores da tela inicial: cada cifra fica em um ou em nenhum. */
class LibraryGroupRepository(private val dao: LibraryGroupDao) {

    fun observeAll(): Flow<List<LibraryGroup>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getAll(): List<LibraryGroup> = dao.getAll().map { it.toDomain() }

    /** Cria no fim da lista e devolve o id. */
    suspend fun create(name: String): String {
        val id = UUID.randomUUID().toString()
        dao.upsert(LibraryGroupEntity(id, name.trim().ifEmpty { "Separador" }, (dao.maxPosition() ?: -1) + 1))
        return id
    }

    suspend fun rename(id: String, name: String) {
        name.trim().takeIf { it.isNotEmpty() }?.let { dao.rename(id, it) }
    }

    suspend fun setCollapsed(id: String, collapsed: Boolean) = dao.setCollapsed(id, collapsed)

    /** Nova ordem dos separadores. */
    suspend fun reorder(ids: List<String>) = ids.forEachIndexed { i, id -> dao.setPosition(id, i) }

    /** Exclui o separador; as músicas dele continuam na biblioteca, sem separador. */
    suspend fun delete(id: String) {
        dao.clearSongs(id)
        dao.clearScores(id)
        dao.delete(id)
    }

    suspend fun saveFromBackup(group: LibraryGroup) =
        dao.upsert(LibraryGroupEntity(group.id, group.name, group.position, group.collapsed))

    private fun LibraryGroupEntity.toDomain() = LibraryGroup(id, name, position, collapsed)
}
