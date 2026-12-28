package com.augusto.cifras.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.augusto.cifras.data.entity.FolderEntity
import com.augusto.cifras.data.entity.FolderScoreEntity
import com.augusto.cifras.data.entity.FolderSongEntity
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

    @Query("UPDATE folders SET position = :position WHERE id = :id")
    suspend fun setPosition(id: String, position: Int)

    @Query("UPDATE folders SET color = :color WHERE id = :id")
    suspend fun setColor(id: String, color: Long?)

    @Query("UPDATE folders SET parent_id = :parentId WHERE id = :id")
    suspend fun setParent(id: String, parentId: String?)

    @Query("UPDATE folders SET parent_id = :to WHERE parent_id = :from")
    suspend fun moveSubfolders(from: String, to: String?)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: String)

    /** Exclui a pasta; as subpastas sobem um nível. As cifras continuam na biblioteca. */
    @Transaction
    suspend fun deleteKeepingSubfolders(id: String) {
        val folder = getById(id) ?: return
        moveSubfolders(id, folder.parentId)
        deleteById(id)
    }

    @Query("SELECT * FROM folder_songs")
    fun observeSongLinks(): Flow<List<FolderSongEntity>>

    @Query("SELECT * FROM folder_scores")
    fun observeScoreLinks(): Flow<List<FolderScoreEntity>>

    @Query("SELECT * FROM folder_songs")
    suspend fun getSongLinks(): List<FolderSongEntity>

    @Query("SELECT * FROM folder_scores")
    suspend fun getScoreLinks(): List<FolderScoreEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSongs(links: List<FolderSongEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addScores(links: List<FolderScoreEntity>)

    @Query("DELETE FROM folder_songs WHERE folder_id = :folderId AND song_id = :songId")
    suspend fun removeSong(folderId: String, songId: String)

    @Query("DELETE FROM folder_scores WHERE folder_id = :folderId AND score_id = :scoreId")
    suspend fun removeScore(folderId: String, scoreId: String)

    @Query("DELETE FROM folder_songs WHERE song_id = :songId")
    suspend fun clearSong(songId: String)

    @Query("DELETE FROM folder_scores WHERE score_id = :scoreId")
    suspend fun clearScore(scoreId: String)
}
