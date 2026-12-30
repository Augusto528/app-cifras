package com.augusto.cifras.data.repository

import com.augusto.cifras.data.entity.SetlistSongEntity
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
        rows.map { Setlist(it.id, it.name, it.songCount, it.updatedAt, it.eventDate, it.totalSeconds, it.untimed) }
    }

    override fun observeName(id: String): Flow<String?> = dao.observeById(id).map { it?.name }

    override fun observeEntries(setlistId: String): Flow<List<SetlistEntry>> =
        dao.observeEntries(setlistId).map { rows ->
            rows.map { SetlistEntry(
                    it.entryId, it.position, it.songId, it.title, it.artist, it.originalKey, it.scoreId,
                    it.transposeSteps, it.playCapo,
                    separator = it.label.takeIf { _ -> it.songId == null && it.scoreId == null },
                    note = it.note?.takeIf { n -> n.isNotBlank() },
                    color = it.color,
                    collapsed = com.augusto.cifras.domain.model.SectionFolding.decode(it.collapsed),
                    songTransposeSteps = it.songTranspose ?: 0,
                    playedCapo = it.playedCapo ?: 0,
                ) }
        }

    override suspend fun create(name: String): String {
        val now = clock()
        val id = UUID.randomUUID().toString()
        dao.insertSetlist(SetlistEntity(id, name.trim(), now, now))
        return id
    }

    override suspend fun rename(id: String, name: String) = dao.rename(id, name.trim(), clock())

    override fun observeEventDate(id: String): Flow<Long?> = dao.observeById(id).map { it?.eventDate }

    override suspend fun setEventDate(id: String, day: Long?) = dao.setEventDate(id, day)

    override suspend fun duplicate(id: String, name: String): String? {
        val original = dao.getSetlist(id) ?: return null
        val now = clock()
        val copyId = UUID.randomUUID().toString()
        dao.insertSetlist(original.copy(id = copyId, name = name.trim().ifEmpty { original.name }, createdAt = now, updatedAt = now))
        dao.insertEntries(dao.getEntriesOf(id).sortedBy { it.position }.map { it.copy(entryId = 0, setlistId = copyId) })
        return copyId
    }

    override suspend fun delete(id: String) = dao.deleteSetlist(id)

    override suspend fun setEntryTranspose(entryId: Long, steps: Int?) = dao.setEntryTranspose(entryId, steps)

    override suspend fun setEntryCapo(entryId: Long, capo: Int?) = dao.setEntryCapo(entryId, capo)

    override suspend fun setEntryCollapsed(entryId: Long, collapsed: Set<Int>) =
        dao.setEntryCollapsed(entryId, com.augusto.cifras.domain.model.SectionFolding.encode(collapsed))

    override suspend fun setEntryNote(entryId: Long, note: String?) =
        dao.setEntryNote(entryId, note?.trim()?.takeIf { it.isNotEmpty() })

    override suspend fun addSeparator(setlistId: String, label: String, color: Long?, atPosition: Int?) {
        val entries = dao.getEntriesOf(setlistId)
        val id = dao.insertEntry(
            SetlistSongEntity(setlistId = setlistId, position = (dao.maxPosition(setlistId) ?: -1) + 1, label = label.trim(), color = color),
        )
        if (atPosition != null && atPosition in 0..entries.size) {
            val order = entries.map { it.entryId }.toMutableList().apply { add(atPosition, id) }
            dao.reorder(setlistId, order, clock())
        } else {
            dao.touch(setlistId, clock())
        }
    }

    override suspend fun editSeparator(entryId: Long, label: String, color: Long?) =
        dao.setSeparator(entryId, label.trim(), color)

    override suspend fun setEntrySong(entryId: Long, songId: String) = dao.setEntrySong(entryId, songId)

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

    override fun observeSongEvents(rootId: String): Flow<List<com.augusto.cifras.domain.model.SongEvent>> =
        dao.observeEvents(rootId).map { rows -> rows.map { com.augusto.cifras.domain.model.SongEvent(it.name, it.eventDate) } }

    override fun observeLastEvents(today: Long): Flow<Map<String, Long>> =
        dao.observeLastEvents(today).map { rows -> rows.associate { it.root to it.day } }

    override suspend fun playedBetween(from: Long, to: Long) = dao.playedBetween(from, to)
}
