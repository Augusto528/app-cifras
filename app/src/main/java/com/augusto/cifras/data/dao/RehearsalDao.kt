package com.augusto.cifras.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.augusto.cifras.data.entity.RehearsalEntity
import com.augusto.cifras.data.entity.RehearsalRow
import kotlinx.coroutines.flow.Flow

@Dao
interface RehearsalDao {
    @Query(
        "SELECT r.id, r.day, r.title, r.setlist_id, s.name AS setlist_name FROM rehearsals r " +
            "LEFT JOIN setlists s ON s.id = r.setlist_id ORDER BY r.day"
    )
    fun observeAll(): Flow<List<RehearsalRow>>

    @Query("SELECT * FROM rehearsals WHERE setlist_id = :setlistId ORDER BY day")
    fun observeOf(setlistId: String): Flow<List<RehearsalEntity>>

    @Query("SELECT * FROM rehearsals ORDER BY day")
    suspend fun getAll(): List<RehearsalEntity>

    @Query("SELECT * FROM rehearsals WHERE setlist_id = :setlistId")
    suspend fun getOf(setlistId: String): List<RehearsalEntity>

    @Query("SELECT * FROM rehearsals WHERE id = :id")
    suspend fun get(id: String): RehearsalEntity?

    @Upsert
    suspend fun upsert(rehearsal: RehearsalEntity)

    @Upsert
    suspend fun upsertAll(rehearsals: List<RehearsalEntity>)

    @Query("DELETE FROM rehearsals WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM rehearsals WHERE setlist_id = :setlistId")
    suspend fun deleteOf(setlistId: String)
}
