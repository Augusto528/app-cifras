package com.augusto.cifras.data.repository

import com.augusto.cifras.data.dao.SongDao
import com.augusto.cifras.data.entity.SongEntity
import com.augusto.cifras.data.entity.SongSummaryRow
import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.domain.model.SongInk
import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.domain.music.SearchIndex
import com.augusto.cifras.domain.repository.SongRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomSongRepository(private val dao: SongDao) : SongRepository {

    override fun observeSummaries(): Flow<List<SongSummary>> =
        dao.observeSummaries().map { rows -> rows.map { it.toDomain() } }

    override fun observeSong(id: String): Flow<Song?> = dao.observeById(id).map { it?.toDomain() }

    override suspend fun getSong(id: String): Song? = dao.getById(id)?.toDomain()

    override suspend fun save(song: Song) = dao.upsert(song.toEntity())

    override suspend fun delete(id: String) = dao.deleteById(id)

    override suspend fun setFavorite(id: String, favorite: Boolean) = dao.setFavorite(id, favorite)

    override suspend fun setTransposeSteps(id: String, steps: Int) = dao.setTransposeSteps(id, steps)

    override suspend fun setScrollSpeed(id: String, speed: Float?) = dao.setScrollSpeed(id, speed)
    override suspend fun markOpened(id: String, time: Long) {
        dao.setLastOpened(id, time)
        dao.markPlayed(id, time)
    }

    override suspend fun setListenUrl(id: String, url: String?) =
        dao.setListenUrl(id, url?.trim()?.takeIf { it.isNotEmpty() })

    override fun observeVersions(rootId: String): Flow<List<Song>> =
        dao.observeVersions(rootId).map { list -> list.map { it.toDomain() }.sortedBy { if (it.versionGroup == null) 0 else 1 } }

    override suspend fun createVersion(fromId: String, name: String, newId: String, now: Long): Song? {
        val from = dao.getById(fromId)?.toDomain() ?: return null
        val copy = from.copy(
            id = newId,
            versionGroup = from.versionRoot,
            versionName = name.trim().ifBlank { "Nova versão" },
            createdAt = now,
            updatedAt = now,
            isFavorite = false,
            playCount = 0,
            lastPlayedAt = null,
            lastOpenedAt = null,
        )
        dao.upsert(copy.toEntity())
        return copy
    }

    override suspend fun renameVersion(id: String, name: String?) {
        val song = dao.getById(id) ?: return
        dao.setVersion(id, song.versionGroup, name?.trim()?.takeIf { it.isNotEmpty() })
    }

    override suspend fun makeMainVersion(id: String) {
        val song = dao.getById(id) ?: return
        val oldRoot = song.versionGroup ?: return
        // Todas as versões passam a apontar para a nova principal.
        dao.getVersions(oldRoot).forEach { v ->
            if (v.id == id) dao.setVersion(v.id, null, v.versionName)
            else dao.setVersion(v.id, id, v.versionName ?: if (v.id == oldRoot) "Original" else null)
        }
    }

    override suspend fun deleteKeepingVersions(id: String) {
        val song = dao.getById(id) ?: return
        if (song.versionGroup == null) {
            // Excluir a principal: a versão mais antiga que sobrar vira a principal.
            val rest = dao.getVersions(id).filter { it.id != id }
            val next = rest.firstOrNull()
            if (next != null) {
                rest.forEach { v -> dao.setVersion(v.id, if (v.id == next.id) null else next.id, v.versionName) }
            }
        }
        dao.deleteById(id)
    }
    override suspend fun setPlayCapo(id: String, capo: Int?) = dao.setPlayCapo(id, capo)
    override suspend fun setBpm(id: String, bpm: Int?) = dao.setBpm(id, bpm)
    override suspend fun setDuration(id: String, seconds: Int?) = dao.setDuration(id, seconds)
    override suspend fun setInk(id: String, ink: SongInk) = dao.setInk(id, SongContentJson.encodeInk(ink))
    override suspend fun setNotes(id: String, notes: String) = dao.setNotes(id, notes)

    /** Preenche o texto de pesquisa de músicas salvas antes de ele existir (versão 1 do banco). */
    suspend fun backfillSearchText() {
        for (entity in dao.songsWithoutSearchText()) {
            val song = entity.toDomain()
            dao.setSearchText(song.id, SearchIndex.build(song.title, song.artist, song.content))
        }
    }
}

internal fun SongEntity.toDomain() = Song(
    id = id,
    title = title,
    artist = artist,
    originalKey = originalKey,
    tuning = tuning,
    capo = capo,
    content = SongContentJson.decode(content),
    createdAt = createdAt,
    updatedAt = updatedAt,
    isFavorite = isFavorite,
    transposeSteps = transposeSteps,
    scrollSpeed = scrollSpeed,
    notes = notes,
    ink = SongContentJson.decodeInk(ink),
    bpm = bpm,
    durationSeconds = durationSeconds,
    playCapo = playCapo,
    lastOpenedAt = lastOpenedAt,
    listenUrl = listenUrl,
    playCount = playCount,
    lastPlayedAt = lastPlayedAt,
    versionGroup = versionGroup,
    versionName = versionName,
)

internal fun Song.toEntity() = SongEntity(
    id = id,
    title = title,
    artist = artist,
    originalKey = originalKey,
    tuning = tuning,
    capo = capo,
    content = SongContentJson.encode(content),
    createdAt = createdAt,
    updatedAt = updatedAt,
    isFavorite = isFavorite,
    transposeSteps = transposeSteps,
    scrollSpeed = scrollSpeed,
    searchText = SearchIndex.build(title, artist, content),
    notes = notes,
    ink = SongContentJson.encodeInk(ink),
    bpm = bpm,
    durationSeconds = durationSeconds,
    playCapo = playCapo,
    lastOpenedAt = lastOpenedAt,
    listenUrl = listenUrl?.trim()?.takeIf { it.isNotEmpty() },
    playCount = playCount,
    lastPlayedAt = lastPlayedAt,
    versionGroup = versionGroup,
    versionName = versionName?.trim()?.takeIf { it.isNotEmpty() },
)

internal fun SongSummaryRow.toDomain() = SongSummary(
    id = id,
    title = title,
    artist = artist,
    originalKey = originalKey,
    isFavorite = isFavorite,
    updatedAt = updatedAt,
    searchText = searchText,
    lastOpenedAt = lastOpenedAt,
    playCount = playCount,
    lastPlayedAt = lastPlayedAt,
    versionGroup = versionGroup,
    versionName = versionName,
    listenUrl = listenUrl,
)
