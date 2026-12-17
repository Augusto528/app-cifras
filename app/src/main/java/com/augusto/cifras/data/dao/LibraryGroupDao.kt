package com.augusto.cifras.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.augusto.cifras.data.entity.LibraryGroupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryGroupDao {
    @Query("SELECT * FROM library_groups ORDER BY position, name COLLATE NOCASE")
    fun observeAll(): Flow<List<LibraryGroupEntity>>

    @Query("SELECT * FROM library_groups ORDER BY position, name COLLATE NOCASE")
    suspend fun getAll(): List<LibraryGroupEntity>

    @Upsert
    suspend fun upsert(group: LibraryGroupEntity)

    @Query("UPDATE library_groups SET name = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("UPDATE library_groups SET collapsed = :collapsed WHERE id = :id")
    suspend fun setCollapsed(id: String, collapsed: Boolean)

    @Query("UPDATE library_groups SET position = :position WHERE id = :id")
    suspend fun setPosition(id: String, position: Int)

    @Query("DELETE FROM library_groups WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE songs SET group_id = NULL WHERE group_id = :id")
    suspend fun clearSongs(id: String)

    @Query("UPDATE scores SET group_id = NULL WHERE group_id = :id")
    suspend fun clearScores(id: String)

    @Query("SELECT MAX(position) FROM library_groups")
    suspend fun maxPosition(): Int?
}
