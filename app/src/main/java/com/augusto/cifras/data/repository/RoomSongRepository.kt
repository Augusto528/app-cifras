package com.augusto.cifras.data.repository

import com.augusto.cifras.data.dao.SongDao
import com.augusto.cifras.data.entity.SongEntity
import com.augusto.cifras.data.entity.SongSummaryRow
import com.augusto.cifras.domain.model.Song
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
)

internal fun SongSummaryRow.toDomain() = SongSummary(
    id = id,
    title = title,
    artist = artist,
    originalKey = originalKey,
    isFavorite = isFavorite,
    updatedAt = updatedAt,
    searchText = searchText,
)
