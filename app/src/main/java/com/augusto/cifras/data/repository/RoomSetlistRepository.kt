package com.augusto.cifras.data.repository

import com.augusto.cifras.data.dao.SetlistDao
import com.augusto.cifras.data.entity.SetlistEntity
import com.augusto.cifras.domain.model.Setlist
import com.augusto.cifras.domain.model.SetlistEntry
import com.augusto.cifras.domain.repository.SetlistRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class RoomSetlistRepository(
    private val dao: SetlistDao,
    private val clock: () -> Long = System::currentTimeMillis,
) : SetlistRepository {

    override fun observeSetlists(): Flow<List<Setlist>> = dao.observeSummaries().map { rows ->
        rows.map { Setlist(it.id, it.name, it.songCount, it.updatedAt) }
    }

    override fun observeName(id: String): Flow<String?> = dao.observeById(id).map { it?.name }

    override fun observeEntries(setlistId: String): Flow<List<SetlistEntry>> =
        dao.observeEntries(setlistId).map { rows ->
            rows.map { SetlistEntry(
                    it.entryId, it.position, it.songId, it.title, it.artist, it.originalKey, it.scoreId,
                    it.transposeSteps, it.playCapo,
                ) }
        }

    override suspend fun create(name: String): String {
        val now = clock()
        val id = UUID.randomUUID().toString()
        dao.insertSetlist(SetlistEntity(id, name.trim(), now, now))
        return id
    }

    override suspend fun rename(id: String, name: String) = dao.rename(id, name.trim(), clock())

    override suspend fun delete(id: String) = dao.deleteSetlist(id)

    override suspend fun setEntryTranspose(entryId: Long, steps: Int?) = dao.setEntryTranspose(entryId, steps)

    override suspend fun setEntryCapo(entryId: Long, capo: Int?) = dao.setEntryCapo(entryId, capo)

    override suspend fun itemIds(setlistId: String): Set<String> =
        dao.getEntriesOf(setlistId).mapNotNull { it.songId ?: it.scoreId }.toSet()

    override suspend fun nameOf(setlistId: String): String? = dao.getSetlist(setlistId)?.name

    override suspend fun addSongs(setlistId: String, songIds: List<String>) {
        if (songIds.isNotEmpty()) dao.addSongs(setlistId, songIds, clock())
    }

    override suspend fun addScores(setlistId: String, scoreIds: List<String>) {
        if (scoreIds.isNotEmpty()) dao.addScores(setlistId, scoreIds, clock())
    }

    override suspend fun removeEntry(setlistId: String, entryId: Long) {
        dao.deleteEntry(entryId)
        dao.touch(setlistId, clock())
    }

    override suspend fun reorder(setlistId: String, orderedEntryIds: List<Long>) =
        dao.reorder(setlistId, orderedEntryIds, clock())
}
