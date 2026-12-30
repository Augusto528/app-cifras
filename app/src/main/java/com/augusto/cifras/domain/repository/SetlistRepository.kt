package com.augusto.cifras.domain.repository

import com.augusto.cifras.domain.model.Setlist
import com.augusto.cifras.domain.model.SetlistEntry
import kotlinx.coroutines.flow.Flow

interface SetlistRepository {
    fun observeSetlists(): Flow<List<Setlist>>
    /** Nome do repertório, ou nulo se ele não existe mais. */
    fun observeName(id: String): Flow<String?>
    fun observeEntries(setlistId: String): Flow<List<SetlistEntry>>
    suspend fun create(name: String): String
    suspend fun rename(id: String, name: String)
    fun observeEventDate(id: String): Flow<Long?>
    suspend fun setEventDate(id: String, day: Long?)
    /** Cria uma cópia com os mesmos itens, tons e notas; devolve o id da cópia. */
    suspend fun duplicate(id: String, name: String): String?
    suspend fun delete(id: String)
    /** Ids das cifras e partituras que já estão no repertório. */
    suspend fun itemIds(setlistId: String): Set<String>
    suspend fun nameOf(setlistId: String): String?
    suspend fun addSongs(setlistId: String, songIds: List<String>)
    suspend fun addScores(setlistId: String, scoreIds: List<String>)
    /** Tom e capo só deste item do repertório (nulo volta ao da música). */
    suspend fun setEntryTranspose(entryId: Long, steps: Int?)
    suspend fun setEntryCapo(entryId: Long, capo: Int?)
    suspend fun setEntryNote(entryId: Long, note: String?)
    suspend fun setEntryCollapsed(entryId: Long, collapsed: Set<Int>)
    /** Separador com título e cor; sem [atPosition], vai para o fim. */
    suspend fun addSeparator(setlistId: String, label: String, color: Long?, atPosition: Int? = null)
    suspend fun editSeparator(entryId: Long, label: String, color: Long?)
    /** Troca a versão da música tocada neste item. */
    suspend fun setEntrySong(entryId: Long, songId: String)
    suspend fun removeEntry(setlistId: String, entryId: Long)
    suspend fun reorder(setlistId: String, orderedEntryIds: List<Long>)
    /** Eventos (repertórios com data) em que a música entrou, do mais recente ao mais antigo. */
    fun observeSongEvents(rootId: String): Flow<List<com.augusto.cifras.domain.model.SongEvent>>
    /** Dia do último evento já acontecido de cada música (chave = id da versão principal). */
    fun observeLastEvents(today: Long): Flow<Map<String, Long>>
    /** Músicas tocadas entre dois dias, da mais para a menos tocada. */
    suspend fun playedBetween(from: Long, to: Long): List<com.augusto.cifras.domain.model.PlayedSong>
}
