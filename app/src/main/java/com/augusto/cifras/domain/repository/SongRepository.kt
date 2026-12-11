package com.augusto.cifras.domain.repository

import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.domain.model.SongInk
import com.augusto.cifras.domain.model.SongSummary
import kotlinx.coroutines.flow.Flow

interface SongRepository {
    fun observeSummaries(): Flow<List<SongSummary>>
    fun observeSong(id: String): Flow<Song?>
    suspend fun getSong(id: String): Song?
    suspend fun save(song: Song)
    suspend fun delete(id: String)
    suspend fun setFavorite(id: String, favorite: Boolean)
    suspend fun setTransposeSteps(id: String, steps: Int)
    suspend fun setScrollSpeed(id: String, speed: Float?)
    suspend fun markOpened(id: String, time: Long)
    suspend fun setPlayCapo(id: String, capo: Int?)
    suspend fun setBpm(id: String, bpm: Int?)
    suspend fun setDuration(id: String, seconds: Int?)
    suspend fun setInk(id: String, ink: SongInk)
    suspend fun setNotes(id: String, notes: String)
}
