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
    suspend fun setStudyStatus(id: String, status: com.augusto.cifras.domain.model.StudyStatus?)
    suspend fun setTransposeSteps(id: String, steps: Int)
    suspend fun setScrollSpeed(id: String, speed: Float?)
    suspend fun markOpened(id: String, time: Long)
    suspend fun setPlayCapo(id: String, capo: Int?)
    suspend fun setBpm(id: String, bpm: Int?)
    suspend fun setDuration(id: String, seconds: Int?)
    suspend fun setInk(id: String, ink: SongInk)
    suspend fun setNotes(id: String, notes: String)
    suspend fun setListenUrl(id: String, url: String?)
    /** Todas as versões do grupo [rootId] (o id da principal), a principal primeiro. */
    fun observeVersions(rootId: String): Flow<List<Song>>
    /** Copia a música como nova versão dela (letra, acordes, tom e notas próprios). */
    suspend fun createVersion(fromId: String, name: String, newId: String, now: Long): Song?
    suspend fun renameVersion(id: String, name: String?)
    /** Esta versão passa a ser a que aparece na biblioteca. */
    suspend fun makeMainVersion(id: String)
    /** Exclui; se era a principal, outra versão assume o lugar dela. */
    suspend fun deleteKeepingVersions(id: String)
    /** Salva uma edição e guarda no histórico como a cifra estava antes. */
    suspend fun saveEdited(song: Song)
    fun observeHistory(songId: String): Flow<List<com.augusto.cifras.domain.model.SongHistoryItem>>
    /** Volta a cifra a uma edição anterior (a atual entra no histórico). */
    suspend fun restoreHistory(historyId: Long)
    suspend fun setScoreLink(id: String, scoreId: String?)
    /** Cifra ligada a uma partitura, se houver. */
    fun observeSongForScore(scoreId: String): Flow<Song?>
    suspend fun setAudioUri(id: String, uri: String?)
    suspend fun setGroup(ids: List<String>, groupId: String?)
}
