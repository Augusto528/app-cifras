package com.augusto.cifras.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.augusto.cifras.data.entity.SongEntity
import com.augusto.cifras.data.entity.SongSummaryRow
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {

    @Query(
        "SELECT id, title, artist, original_key, is_favorite, updated_at, search_text FROM songs " +
            "ORDER BY title COLLATE NOCASE, artist COLLATE NOCASE"
    )
    fun observeSummaries(): Flow<List<SongSummaryRow>>

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun getById(id: String): SongEntity?

    @Query("SELECT * FROM songs WHERE id = :id")
    fun observeById(id: String): Flow<SongEntity?>

    @Upsert
    suspend fun upsert(song: SongEntity)

    @Query("DELETE FROM songs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE songs SET is_favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE songs SET transpose_steps = :steps WHERE id = :id")
    suspend fun setTransposeSteps(id: String, steps: Int)

    @Query("SELECT * FROM songs WHERE search_text = ''")
    suspend fun songsWithoutSearchText(): List<SongEntity>

    @Query("UPDATE songs SET search_text = :text WHERE id = :id")
    suspend fun setSearchText(id: String, text: String)

    @Query("UPDATE songs SET scroll_speed = :speed WHERE id = :id")
    suspend fun setScrollSpeed(id: String, speed: Float?)

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE")
    suspend fun getAll(): List<SongEntity>

    @Query("SELECT COUNT(*) FROM songs")
    suspend fun count(): Int
}
