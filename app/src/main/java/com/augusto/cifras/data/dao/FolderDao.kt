package com.augusto.cifras.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.augusto.cifras.data.entity.FolderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getAll(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun getById(id: String): FolderEntity?

    @Upsert
    suspend fun upsert(folder: FolderEntity)

    @Query("UPDATE folders SET name = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("UPDATE folders SET parent_id = :parentId WHERE id = :id")
    suspend fun setParent(id: String, parentId: String?)

    @Query("UPDATE folders SET parent_id = :to WHERE parent_id = :from")
    suspend fun moveSubfolders(from: String, to: String?)

    @Query("UPDATE songs SET folder_id = :to WHERE folder_id = :from")
    suspend fun moveSongs(from: String, to: String?)

    @Query("UPDATE scores SET folder_id = :to WHERE folder_id = :from")
    suspend fun moveScores(from: String, to: String?)

    @Query("UPDATE songs SET folder_id = :folderId WHERE id IN (:ids)")
    suspend fun setSongsFolder(ids: List<String>, folderId: String?)

    @Query("UPDATE scores SET folder_id = :folderId WHERE id IN (:ids)")
    suspend fun setScoresFolder(ids: List<String>, folderId: String?)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: String)

    /** Exclui a pasta; o que estava dentro dela (cifras, partituras e subpastas) sobe um nível. */
    @Transaction
    suspend fun deleteKeepingContent(id: String) {
        val folder = getById(id) ?: return
        moveSubfolders(id, folder.parentId)
        moveSongs(id, folder.parentId)
        moveScores(id, folder.parentId)
        deleteById(id)
    }
}
