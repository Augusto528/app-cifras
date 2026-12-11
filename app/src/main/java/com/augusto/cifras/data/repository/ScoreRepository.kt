package com.augusto.cifras.data.repository

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.augusto.cifras.data.dao.ScoreDao
import com.augusto.cifras.data.entity.ScoreEntity
import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.domain.model.SongInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Partituras em PDF: o arquivo fica numa pasta do app, para abrir sem internet. */
class ScoreRepository(
    private val context: Context,
    private val dao: ScoreDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    val folder: File get() = File(context.filesDir, "scores").apply { mkdirs() }

    fun fileOf(score: Score): File = File(folder, score.fileName)

    fun observeAll(): Flow<List<Score>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observe(id: String): Flow<Score?> = dao.observeById(id).map { it?.toDomain() }

    suspend fun get(id: String): Score? = dao.getById(id)?.toDomain()

    /**
     * Copia um PDF escolhido pelo usuário para o app. Devolve nulo se o arquivo não for um PDF
     * que o Android consiga abrir.
     */
    suspend fun import(uri: Uri): Score? = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val file = File(folder, "$id.pdf")
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
        }.getOrNull() != null
        val pages = if (ok) pageCount(file) else null
        if (pages == null || pages == 0) {
            file.delete()
            return@withContext null
        }
        val name = displayName(uri)?.removeSuffix(".pdf")?.removeSuffix(".PDF")?.replace('_', ' ')?.trim()
        val now = clock()
        val score = Score(id, name?.ifBlank { null } ?: "Partitura", "", file.name, pages, now, now)
        dao.upsert(score.toEntity())
        score
    }

    /** Grava uma partitura vinda do backup, com o arquivo já na pasta do app. */
    suspend fun saveFromBackup(score: Score) = dao.upsert(score.toEntity())

    suspend fun rename(id: String, title: String, artist: String) = dao.rename(id, title.trim(), artist.trim(), clock())

    suspend fun delete(id: String) {
        val score = dao.getById(id) ?: return
        dao.deleteById(id)
        withContext(Dispatchers.IO) { File(folder, score.fileName).delete() }
    }

    suspend fun setInk(id: String, ink: SongInk) = dao.setInk(id, SongContentJson.encodeInk(ink))

    suspend fun setLastPage(id: String, page: Int) = dao.setLastPage(id, page)

    suspend fun setCropMargins(id: String, crop: Boolean) = dao.setCropMargins(id, crop)

    suspend fun markOpened(id: String) {
        val now = clock()
        dao.setLastOpened(id, now)
        dao.markPlayed(id, now)
    }

    suspend fun getAll(): List<Score> = dao.getAll().map { it.toDomain() }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    companion object {
        /** Número de páginas, ou nulo se o arquivo não for um PDF legível. */
        fun pageCount(file: File): Int? = runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { it.pageCount }
            }
        }.getOrNull()
    }
}

internal fun ScoreEntity.toDomain() =
    Score(id, title, artist, fileName, pageCount, createdAt, updatedAt, lastOpenedAt, SongContentJson.decodeInk(ink), lastPage, cropMargins, playCount, lastPlayedAt)
internal fun Score.toEntity() =
    ScoreEntity(id, title, artist, fileName, pageCount, createdAt, updatedAt, lastOpenedAt, SongContentJson.encodeInk(ink), null, lastPage, cropMargins, playCount, lastPlayedAt)
