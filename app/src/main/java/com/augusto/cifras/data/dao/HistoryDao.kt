package com.augusto.cifras.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.augusto.cifras.data.entity.SongHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(item: SongHistoryEntity)

    @Query("SELECT * FROM song_history WHERE song_id = :songId ORDER BY saved_at DESC, id DESC")
    fun observe(songId: String): Flow<List<SongHistoryEntity>>

    @Query("SELECT * FROM song_history WHERE id = :id")
    suspend fun get(id: Long): SongHistoryEntity?

    @Query("SELECT * FROM song_history WHERE song_id = :songId")
    suspend fun getOf(songId: String): List<SongHistoryEntity>

    /** Guarda só as [keep] edições mais recentes de cada música. */
    @Query(
        "DELETE FROM song_history WHERE song_id = :songId AND id NOT IN " +
            "(SELECT id FROM song_history WHERE song_id = :songId ORDER BY saved_at DESC, id DESC LIMIT :keep)"
    )
    suspend fun prune(songId: String, keep: Int)
}
