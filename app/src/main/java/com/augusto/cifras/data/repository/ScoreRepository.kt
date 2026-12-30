package com.augusto.cifras.data.repository

import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.augusto.cifras.data.dao.ScoreDao
import com.augusto.cifras.data.entity.ScoreEntity
import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.domain.model.ScoreMarker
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

    /** Miniatura da primeira página (guardada em cache; refeita se o PDF mudar). */
    suspend fun thumbnail(score: Score, widthPx: Int = 480): Bitmap? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "thumbs").apply { mkdirs() }
        val cached = File(dir, "${score.id}-${score.updatedAt}-$widthPx.png")
        // Uma miniatura gravada pela metade não abre: aí ela é desenhada de novo.
        BitmapFactory.decodeFile(cached.path)?.let { return@withContext it }
        runCatching {
            ParcelFileDescriptor.open(fileOf(score), ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    if (renderer.pageCount == 0) return@use null
                    renderer.openPage(0).use { page ->
                        val h = (widthPx * page.height / page.width.toFloat()).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(widthPx, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        dir.listFiles { f -> f.name.startsWith(score.id + "-") }?.forEach { it.delete() }
                        cached.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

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

    suspend fun setPageOrder(id: String, order: List<Int>) = dao.setPageOrder(id, order.joinToString(","))

    suspend fun setMarkers(id: String, markers: List<ScoreMarker>) = dao.setMarkers(id, SongContentJson.encodeMarkers(markers))

    suspend fun setFavorite(id: String, favorite: Boolean) = dao.setFavorite(id, favorite)

    suspend fun setGroup(ids: List<String>, groupId: String?) = dao.setGroup(ids, groupId)

    /** Uma página do PDF como imagem, para a prévia na biblioteca. */
    suspend fun renderPage(score: Score, page: Int, widthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(fileOf(score), ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    if (page !in 0 until renderer.pageCount) return@use null
                    renderer.openPage(page).use { p ->
                        val w = widthPx.coerceIn(100, 1400)
                        val bmp = Bitmap.createBitmap(w, (w * p.height / p.width.toFloat()).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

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
    Score(id, title, artist, fileName, pageCount, createdAt, updatedAt, lastOpenedAt, SongContentJson.decodeInk(ink), lastPage, cropMargins, playCount, lastPlayedAt, isFavorite, groupId, pageOrder.split(',').mapNotNull { it.toIntOrNull() }, SongContentJson.decodeMarkers(markers))
internal fun Score.toEntity() =
    ScoreEntity(id, title, artist, fileName, pageCount, createdAt, updatedAt, lastOpenedAt, SongContentJson.encodeInk(ink), null, lastPage, cropMargins, playCount, lastPlayedAt, isFavorite, groupId, pageOrder.joinToString(","), SongContentJson.encodeMarkers(markers))
