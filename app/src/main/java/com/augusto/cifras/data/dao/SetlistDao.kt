package com.augusto.cifras.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.augusto.cifras.data.entity.SetlistEntity
import com.augusto.cifras.data.entity.SetlistEntryRow
import com.augusto.cifras.data.entity.SetlistSongEntity
import com.augusto.cifras.data.entity.SetlistSummaryRow
import kotlinx.coroutines.flow.Flow

@Dao
interface SetlistDao {

    @Query(
        "SELECT s.id, s.name, s.updated_at, s.event_date, " +
            "COUNT(e.song_id) + COUNT(e.score_id) AS song_count, " +
            "COALESCE(SUM(so.duration_seconds), 0) AS total_seconds, " +
            "COALESCE(SUM(CASE WHEN e.score_id IS NOT NULL OR (e.song_id IS NOT NULL AND so.duration_seconds IS NULL) THEN 1 ELSE 0 END), 0) AS untimed " +
            "FROM setlists s " +
            "LEFT JOIN setlist_songs e ON e.setlist_id = s.id " +
            "LEFT JOIN songs so ON so.id = e.song_id " +
            "GROUP BY s.id ORDER BY s.name COLLATE NOCASE"
    )
    fun observeSummaries(): Flow<List<SetlistSummaryRow>>

    @Query("SELECT * FROM setlists WHERE id = :id")
    fun observeById(id: String): Flow<SetlistEntity?>

    @Query(
        "SELECT e.entry_id, e.position, e.song_id, e.score_id, " +
            "COALESCE(s.title, p.title, e.label) AS title, COALESCE(s.artist, p.artist, '') AS artist, s.original_key, " +
            "e.transpose_steps, e.play_capo, e.label, e.note, e.color, e.collapsed, s.transpose_steps AS song_transpose, " +
            "COALESCE(e.play_capo, s.play_capo, s.capo) AS played_capo " +
            "FROM setlist_songs e LEFT JOIN songs s ON s.id = e.song_id LEFT JOIN scores p ON p.id = e.score_id " +
            "WHERE e.setlist_id = :setlistId AND (s.id IS NOT NULL OR p.id IS NOT NULL OR (e.song_id IS NULL AND e.score_id IS NULL AND e.label IS NOT NULL)) " +
            "ORDER BY e.position, e.entry_id"
    )
    fun observeEntries(setlistId: String): Flow<List<SetlistEntryRow>>

    @Insert
    suspend fun insertSetlist(setlist: SetlistEntity)

    @androidx.room.Upsert
    suspend fun upsertSetlist(setlist: SetlistEntity)

    @Query("SELECT * FROM setlists ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<SetlistEntity>

    @Query("SELECT * FROM setlist_songs ORDER BY setlist_id, position, entry_id")
    suspend fun getAllEntries(): List<SetlistSongEntity>

    @Query("DELETE FROM setlist_songs WHERE setlist_id = :setlistId")
    suspend fun deleteEntriesOf(setlistId: String)

    @Query("UPDATE setlists SET name = :name, updated_at = :now WHERE id = :id")
    suspend fun rename(id: String, name: String, now: Long)

    @Query("UPDATE setlists SET updated_at = :now WHERE id = :id")
    suspend fun touch(id: String, now: Long)

    @Query("DELETE FROM setlists WHERE id = :id")
    suspend fun deleteSetlist(id: String)

    @Query("SELECT MAX(position) FROM setlist_songs WHERE setlist_id = :setlistId")
    suspend fun maxPosition(setlistId: String): Int?

    @Insert
    suspend fun insertEntries(entries: List<SetlistSongEntity>)

    @Query("DELETE FROM setlist_songs WHERE entry_id = :entryId")
    suspend fun deleteEntry(entryId: Long)

    @Query("UPDATE setlist_songs SET transpose_steps = :steps WHERE entry_id = :entryId")
    suspend fun setEntryTranspose(entryId: Long, steps: Int?)

    @Query("UPDATE setlist_songs SET play_capo = :capo WHERE entry_id = :entryId")
    suspend fun setEntryCapo(entryId: Long, capo: Int?)

    @Query("UPDATE setlist_songs SET note = :note WHERE entry_id = :entryId")
    suspend fun setEntryNote(entryId: Long, note: String?)

    @Query("UPDATE setlists SET event_date = :day WHERE id = :id")
    suspend fun setEventDate(id: String, day: Long?)

    @Query("UPDATE setlist_songs SET collapsed = :collapsed WHERE entry_id = :entryId")
    suspend fun setEntryCollapsed(entryId: Long, collapsed: String?)

    @Query("UPDATE setlist_songs SET label = :label, color = :color WHERE entry_id = :entryId")
    suspend fun setSeparator(entryId: Long, label: String, color: Long?)

    @Query("UPDATE setlist_songs SET song_id = :songId WHERE entry_id = :entryId")
    suspend fun setEntrySong(entryId: Long, songId: String)

    @Insert
    suspend fun insertEntry(entry: SetlistSongEntity): Long

    @Query("SELECT * FROM setlist_songs WHERE entry_id = :entryId")
    suspend fun getEntry(entryId: Long): SetlistSongEntity?

    @Query("SELECT * FROM setlist_songs WHERE setlist_id = :setlistId ORDER BY position, entry_id")
    suspend fun getEntriesOf(setlistId: String): List<SetlistSongEntity>

    @Query("SELECT * FROM setlist_songs WHERE song_id = :songId")
    suspend fun getEntriesWithSong(songId: String): List<SetlistSongEntity>

    @Query("SELECT * FROM setlist_songs WHERE score_id = :scoreId")
    suspend fun getEntriesWithScore(scoreId: String): List<SetlistSongEntity>

    @Query("SELECT * FROM setlists WHERE id = :id")
    suspend fun getSetlist(id: String): SetlistEntity?

    @Query("UPDATE setlist_songs SET position = :position WHERE entry_id = :entryId")
    suspend fun setPosition(entryId: Long, position: Int)

    /** Repertórios com data em que a música (qualquer versão dela) entrou, do mais recente ao mais antigo. */
    @Query(
        "SELECT s.name, s.event_date FROM setlist_songs e " +
            "JOIN setlists s ON s.id = e.setlist_id JOIN songs so ON so.id = e.song_id " +
            "WHERE s.event_date IS NOT NULL AND (so.id = :root OR so.version_group = :root) " +
            "GROUP BY s.id ORDER BY s.event_date DESC"
    )
    fun observeEvents(root: String): Flow<List<com.augusto.cifras.data.entity.SongEventRow>>

    /** Dia do último evento até [today] de cada música, pela versão principal. */
    @Query(
        "SELECT COALESCE(so.version_group, so.id) AS root, MAX(s.event_date) AS day FROM setlist_songs e " +
            "JOIN setlists s ON s.id = e.setlist_id JOIN songs so ON so.id = e.song_id " +
            "WHERE s.event_date IS NOT NULL AND s.event_date <= :today GROUP BY root"
    )
    fun observeLastEvents(today: Long): Flow<List<com.augusto.cifras.data.entity.LastEventRow>>

    /** Músicas dos repertórios com data entre [from] e [to] e em quantos deles entraram (versões contam juntas). */
    @Query(
        "SELECT COALESCE(m.title, so.title) AS title, COUNT(DISTINCT s.id) AS times FROM setlist_songs e " +
            "JOIN setlists s ON s.id = e.setlist_id JOIN songs so ON so.id = e.song_id " +
            "LEFT JOIN songs m ON m.id = so.version_group " +
            "WHERE s.event_date BETWEEN :from AND :to GROUP BY COALESCE(so.version_group, so.id) ORDER BY times DESC, title COLLATE NOCASE"
    )
    suspend fun playedBetween(from: Long, to: Long): List<com.augusto.cifras.domain.model.PlayedSong>

    @Transaction
    suspend fun addSongs(setlistId: String, songIds: List<String>, now: Long) {
        val start = (maxPosition(setlistId) ?: -1) + 1
        insertEntries(songIds.mapIndexed { i, songId -> SetlistSongEntity(setlistId = setlistId, songId = songId, position = start + i) })
        touch(setlistId, now)
    }

    @Transaction
    suspend fun addScores(setlistId: String, scoreIds: List<String>, now: Long) {
        val start = (maxPosition(setlistId) ?: -1) + 1
        insertEntries(scoreIds.mapIndexed { i, id -> SetlistSongEntity(setlistId = setlistId, scoreId = id, position = start + i) })
        touch(setlistId, now)
    }

    @Transaction
    suspend fun reorder(setlistId: String, orderedEntryIds: List<Long>, now: Long) {
        orderedEntryIds.forEachIndexed { index, entryId -> setPosition(entryId, index) }
        touch(setlistId, now)
    }
}
