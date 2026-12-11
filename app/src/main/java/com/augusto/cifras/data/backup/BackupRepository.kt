package com.augusto.cifras.data.backup

import androidx.room.withTransaction
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.data.entity.SetlistEntity
import com.augusto.cifras.data.entity.SetlistSongEntity
import com.augusto.cifras.data.entity.SongEntity
import com.augusto.cifras.data.repository.SongContentJson
import com.augusto.cifras.data.repository.toDomain
import com.augusto.cifras.data.repository.toEntity
import com.augusto.cifras.domain.backup.BackupFile
import com.augusto.cifras.domain.backup.BackupPlanner
import com.augusto.cifras.domain.backup.BackupSetlist
import com.augusto.cifras.domain.backup.BackupSong
import com.augusto.cifras.domain.backup.ConflictStrategy
import com.augusto.cifras.domain.backup.ExistingSong
import com.augusto.cifras.domain.backup.RestorePlan
import com.augusto.cifras.domain.model.Song
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.UUID

class BackupException(message: String) : Exception(message)

data class RestoreResult(
    val added: Int,
    val replaced: Int,
    val skipped: Int,
    val setlists: Int,
)

/** Exporta e restaura a biblioteca inteira em um arquivo JSON. */
class BackupRepository(
    private val db: AppDatabase,
    private val appVersion: String?,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = Json(from = SongContentJson.json) {
        prettyPrint = true
        encodeDefaults = true
    }

    suspend fun export(): String {
        val songs = db.songDao().getAll()
        val setlists = db.setlistDao().getAll()
        val entries = db.setlistDao().getAllEntries().groupBy { it.setlistId }
        val file = BackupFile(
            exportedAt = clock(),
            appVersion = appVersion,
            songs = songs.map { it.toDomain().toBackup() },
            setlists = setlists.map { s ->
                BackupSetlist(
                    id = s.id,
                    name = s.name,
                    createdAt = s.createdAt,
                    updatedAt = s.updatedAt,
                    songIds = entries[s.id].orEmpty().sortedBy { it.position }.map { it.songId },
                )
            },
        )
        return json.encodeToString(BackupFile.serializer(), file)
    }

    fun parse(text: String): BackupFile {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: SerializationException) {
            throw BackupException("Este arquivo não é um backup do app de cifras.")
        } catch (e: IllegalArgumentException) {
            throw BackupException("Este arquivo não é um backup do app de cifras.")
        }
        if (file.format != BackupFile.FORMAT) throw BackupException("Este arquivo não é um backup do app de cifras.")
        if (file.formatVersion > BackupFile.CURRENT_VERSION) {
            throw BackupException("Este backup foi feito por uma versão mais nova do app. Atualize o app para restaurar.")
        }
        return file
    }

    suspend fun analyze(file: BackupFile): RestorePlan {
        val existing = db.songDao().getAll().map { e ->
            val content = SongContentJson.encode(SongContentJson.decode(e.content))
            ExistingSong(e.id, e.title, e.artist, BackupPlanner.fingerprint(e.title, e.artist, content))
        }
        return BackupPlanner.plan(file, existing) { s ->
            BackupPlanner.fingerprint(s.title, s.artist, SongContentJson.encode(s.content))
        }
    }

    suspend fun restore(plan: RestorePlan, strategy: ConflictStrategy): RestoreResult {
        val songDao = db.songDao()
        val setlistDao = db.setlistDao()
        var setlistCount = 0
        val existingIds = songDao.getAll().map { it.id }.toSet()
        val actions = BackupPlanner.resolve(plan, strategy, { UUID.randomUUID().toString() }, existingIds)

        db.withTransaction {
            actions.insert.forEach { songDao.upsert(it.toEntity()) }
            actions.replace.forEach { (_, song) -> songDao.upsert(song.toEntity()) }

            val existingSetlists = setlistDao.getAll().associateBy { it.id }
            for (s in plan.setlists) {
                val songIds = s.songIds.mapNotNull { actions.idMap[it] }
                val current = existingSetlists[s.id]
                val targetId = when {
                    current == null -> s.id
                    strategy == ConflictStrategy.REPLACE -> s.id
                    strategy == ConflictStrategy.KEEP_BOTH -> UUID.randomUUID().toString()
                    else -> null // SKIP: mantém o repertório da biblioteca.
                } ?: continue
                val name = if (current != null && strategy == ConflictStrategy.KEEP_BOTH) "${s.name} (backup)" else s.name
                setlistDao.upsertSetlist(SetlistEntity(targetId, name, s.createdAt.takeIf { it > 0 } ?: clock(), clock()))
                setlistDao.deleteEntriesOf(targetId)
                setlistDao.insertEntries(songIds.mapIndexed { i, id -> SetlistSongEntity(setlistId = targetId, songId = id, position = i) })
                setlistCount++
            }
        }
        val skipped = plan.identical.size + if (strategy == ConflictStrategy.SKIP) plan.conflicts.size else 0
        return RestoreResult(
            added = actions.insert.size,
            replaced = actions.replace.size,
            skipped = skipped,
            setlists = setlistCount,
        )
    }

    private fun Song.toBackup() = BackupSong(
        id = id, title = title, artist = artist, originalKey = originalKey, tuning = tuning, capo = capo,
        content = content, createdAt = createdAt, updatedAt = updatedAt, isFavorite = isFavorite,
        transposeSteps = transposeSteps, scrollSpeed = scrollSpeed,
        notes = notes, ink = ink, bpm = bpm, durationSeconds = durationSeconds, playCapo = playCapo,
    )

    private fun BackupSong.toEntity(): SongEntity {
        val now = clock()
        return Song(
            id = id, title = title.ifBlank { "Sem título" }, artist = artist, originalKey = originalKey,
            tuning = tuning, capo = capo.coerceIn(0, 12), content = content,
            createdAt = createdAt.takeIf { it > 0 } ?: now, updatedAt = updatedAt.takeIf { it > 0 } ?: now,
            isFavorite = isFavorite, transposeSteps = transposeSteps, scrollSpeed = scrollSpeed,
            notes = notes, ink = ink, bpm = bpm?.coerceIn(20, 300), durationSeconds = durationSeconds,
            playCapo = playCapo?.coerceIn(0, 12),
        ).toEntity()
    }
}
