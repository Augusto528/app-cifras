package com.augusto.cifras.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.augusto.cifras.data.entity.TrashEntity
import com.augusto.cifras.data.entity.TrashRow
import kotlinx.coroutines.flow.Flow

@Dao
interface TrashDao {
    @Query("SELECT id, kind, title, deleted_at FROM trash ORDER BY deleted_at DESC, id DESC")
    fun observe(): Flow<List<TrashRow>>

    @Query("SELECT * FROM trash WHERE id = :id")
    suspend fun get(id: Long): TrashEntity?

    @Insert
    suspend fun insert(item: TrashEntity): Long

    @Query("DELETE FROM trash WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM trash WHERE deleted_at <= :time")
    suspend fun deleteUntil(time: Long)

    @Query("SELECT file_name FROM trash WHERE file_name IS NOT NULL")
    suspend fun fileNames(): List<String>
}
