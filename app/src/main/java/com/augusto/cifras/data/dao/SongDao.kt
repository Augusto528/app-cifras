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
        "SELECT id, title, artist, original_key, is_favorite, updated_at, search_text, last_opened_at, " +
            "play_count, last_played_at, version_group, version_name, listen_url, bpm, chord_text, group_id, study_status FROM songs " +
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

    @Query("UPDATE songs SET last_opened_at = :time WHERE id = :id")
    suspend fun setLastOpened(id: String, time: Long)

    @Query("UPDATE songs SET play_capo = :capo WHERE id = :id")
    suspend fun setPlayCapo(id: String, capo: Int?)

    @Query("UPDATE songs SET bpm = :bpm WHERE id = :id")
    suspend fun setBpm(id: String, bpm: Int?)

    @Query("UPDATE songs SET duration_seconds = :seconds WHERE id = :id")
    suspend fun setDuration(id: String, seconds: Int?)

    @Query("UPDATE songs SET ink = :ink WHERE id = :id")
    suspend fun setInk(id: String, ink: String)

    @Query("UPDATE songs SET notes = :notes WHERE id = :id")
    suspend fun setNotes(id: String, notes: String)

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE")
    suspend fun getAll(): List<SongEntity>

    /** Conta uma vez tocada; abrir de novo em menos de 30 minutos não conta outra vez. */
    @Query(
        "UPDATE songs SET play_count = play_count + " +
            "(CASE WHEN last_played_at IS NULL OR last_played_at < :time - 1800000 THEN 1 ELSE 0 END), " +
            "last_played_at = :time WHERE id = :id"
    )
    suspend fun markPlayed(id: String, time: Long)

    @Query("UPDATE songs SET listen_url = :url WHERE id = :id")
    suspend fun setListenUrl(id: String, url: String?)

    @Query("UPDATE songs SET version_group = :group, version_name = :name WHERE id = :id")
    suspend fun setVersion(id: String, group: String?, name: String?)

    @Query("SELECT * FROM songs WHERE version_group = :group OR id = :group ORDER BY created_at")
    suspend fun getVersions(group: String): List<SongEntity>

    @Query("SELECT * FROM songs WHERE version_group = :group OR id = :group ORDER BY created_at")
    fun observeVersions(group: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE chord_text IS NULL")
    suspend fun songsWithoutChordText(): List<SongEntity>

    @Query("UPDATE songs SET chord_text = :text WHERE id = :id")
    suspend fun setChordText(id: String, text: String)

    @Query("UPDATE songs SET score_id = :scoreId WHERE id = :id")
    suspend fun setScoreLink(id: String, scoreId: String?)

    /** Primeira cifra ligada à partitura (para alternar a partir da partitura). */
    @Query("SELECT * FROM songs WHERE score_id = :scoreId ORDER BY created_at LIMIT 1")
    fun observeByScore(scoreId: String): Flow<SongEntity?>

    @Query("UPDATE songs SET audio_uri = :uri WHERE id = :id")
    suspend fun setAudioUri(id: String, uri: String?)

    @Query("UPDATE songs SET group_id = :groupId WHERE id IN (:ids)")
    suspend fun setGroup(ids: List<String>, groupId: String?)

    @Query("UPDATE songs SET study_status = :status WHERE id = :id")
    suspend fun setStudyStatus(id: String, status: String?)

    @Query("SELECT COUNT(*) FROM songs")
    suspend fun count(): Int
}
