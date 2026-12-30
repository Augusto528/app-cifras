package com.augusto.cifras.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.augusto.cifras.data.entity.ScoreEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScoreDao {
    @Query("SELECT * FROM scores ORDER BY title COLLATE NOCASE")
    fun observeAll(): Flow<List<ScoreEntity>>

    @Query("SELECT * FROM scores WHERE id = :id")
    fun observeById(id: String): Flow<ScoreEntity?>

    @Query("SELECT * FROM scores WHERE id = :id")
    suspend fun getById(id: String): ScoreEntity?

    @Query("SELECT * FROM scores ORDER BY title COLLATE NOCASE")
    suspend fun getAll(): List<ScoreEntity>

    @Upsert
    suspend fun upsert(score: ScoreEntity)

    @Query("DELETE FROM scores WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE scores SET title = :title, artist = :artist, updated_at = :now WHERE id = :id")
    suspend fun rename(id: String, title: String, artist: String, now: Long)

    @Query("UPDATE scores SET ink = :ink WHERE id = :id")
    suspend fun setInk(id: String, ink: String)

    @Query("UPDATE scores SET last_page = :page WHERE id = :id")
    suspend fun setLastPage(id: String, page: Int)

    @Query("UPDATE scores SET group_id = :groupId WHERE id IN (:ids)")
    suspend fun setGroup(ids: List<String>, groupId: String?)

    @Query("UPDATE scores SET is_favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE scores SET page_order = :order WHERE id = :id")
    suspend fun setPageOrder(id: String, order: String)

    @Query("UPDATE scores SET markers = :markers WHERE id = :id")
    suspend fun setMarkers(id: String, markers: String)

    @Query("UPDATE scores SET crop_margins = :crop WHERE id = :id")
    suspend fun setCropMargins(id: String, crop: Boolean)

    @Query(
        "UPDATE scores SET play_count = play_count + " +
            "(CASE WHEN last_played_at IS NULL OR last_played_at < :time - 1800000 THEN 1 ELSE 0 END), " +
            "last_played_at = :time WHERE id = :id"
    )
    suspend fun markPlayed(id: String, time: Long)

    @Query("UPDATE scores SET last_opened_at = :time WHERE id = :id")
    suspend fun setLastOpened(id: String, time: Long)
}
