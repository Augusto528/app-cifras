package com.augusto.cifras.data.export

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.augusto.cifras.domain.export.ExportLayout
import com.augusto.cifras.domain.export.ExportLine
import com.augusto.cifras.domain.export.ExportMode
import com.augusto.cifras.domain.export.ExportSong
import com.augusto.cifras.domain.model.InkStroke
import com.augusto.cifras.domain.model.Song
import com.augusto.cifras.domain.model.SongInk
import com.augusto.cifras.domain.music.AccidentalPreference
import com.augusto.cifras.domain.music.ChordParser
import com.augusto.cifras.domain.model.ChordLyricLine
import com.augusto.cifras.domain.music.Transposer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

/** Item de um PDF exportado: uma cifra (já no tom de tocar) ou uma partitura. */
sealed interface PdfItem {
    /** [score] é a partitura ligada à cifra; sai logo depois dela. */
    data class SongItem(val song: ExportSong, val score: ScoreItem? = null) : PdfItem
    data class ScoreItem(val title: String, val file: File, val ink: SongInk = SongInk.EMPTY) : PdfItem
}

/** O que exportar: título do arquivo, um cabeçalho opcional (repertório) e os itens. */
data class ExportJob(val title: String, val heading: String?, val items: List<PdfItem>) {
    val hasScores: Boolean get() = items.any { it is PdfItem.ScoreItem || it is PdfItem.SongItem && it.score != null }
}

/** Monta a música no tom e no capo em que é tocada, como aparece na tela. */
object ExportBuilder {
    fun song(song: Song, transposeSteps: Int, playCapo: Int, pref: AccidentalPreference): ExportSong {
        val steps = Transposer.normalizeSteps(transposeSteps)
        val shown = Transposer.normalizeSteps(steps + song.capo - playCapo)
        val baseKey = song.originalKey ?: firstChord(song)
        val flats = Transposer.preferFlatsFor(baseKey, shown, pref)
        val content = Transposer.transposeContent(song.content, shown, flats)
        val key = Transposer.transposeKey(song.originalKey, steps, pref) ?: song.originalKey
        val info = listOfNotNull(
            key?.let { "Tom: $it" },
            if (playCapo > 0) "Capo na ${playCapo}ª casa" else null,
            song.bpm?.let { "$it bpm" },
        ).joinToString("  ·  ").ifBlank { null }
        return ExportSong(song.title, song.artist, info, song.notes.ifBlank { null }, content)
    }

    private fun firstChord(song: Song): String? =
        song.content.sections.asSequence().flatMap { it.lines.asSequence() }
            .filterIsInstance<ChordLyricLine>().flatMap { it.segments.asSequence() }
            .mapNotNull { ChordParser.parse(it.chord) }.firstOrNull()
            ?.let { it.root.toString() + if (it.isMinor) "m" else "" }
}

/** Gera o PDF (A4) com a cifra completa ou só a letra. Não usa internet. */
object PdfExporter {
    private const val W = 595
    private const val H = 842
    private const val MARGIN = 42f
    private val CHORD_COLOR = Color.rgb(21, 101, 192)
    private val MUTED = Color.rgb(100, 100, 100)

    suspend fun write(job: ExportJob, mode: ExportMode, includeScores: Boolean, out: OutputStream) = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val w = Writer(doc)
        try {
            job.heading?.let { heading ->
                w.newPage()
                paragraph(w, heading, paint(22f, bold = true), 30f)
                w.gap(8f)
                job.items.forEachIndexed { i, item ->
                    val name = when (item) {
                        is PdfItem.SongItem -> item.song.title + item.song.artist.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                        is PdfItem.ScoreItem -> item.title + " (partitura)"
                    }
                    paragraph(w, "${i + 1}. $name", paint(12f), 18f)
                }
            }
            for (item in job.items) {
                when (item) {
                    is PdfItem.SongItem -> {
                        song(w, item.song, mode, continuous = mode == ExportMode.LYRICS && job.heading != null)
                        if (includeScores) item.score?.let { score(w, it) }
                    }
                    // Sem partituras, elas continuam listadas no índice.
                    is PdfItem.ScoreItem -> if (includeScores) score(w, item)
                }
            }
            if (w.pages == 0) { w.newPage(); w.text("Nada para exportar.", paint(12f), 18f) }
            w.finish()
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun song(w: Writer, s: ExportSong, mode: ExportMode, continuous: Boolean) {
        val lines = ExportLayout.lines(s.content, mode)
        // Fonte da cifra: monoespaçada, do tamanho que faz a linha mais longa caber na largura.
        val longest = lines.maxOfOrNull {
            when (it) { is ExportLine.Chords -> it.text.length; is ExportLine.Lyrics -> it.text.length; is ExportLine.Tab -> it.text.length; else -> 0 }
        } ?: 0
        val width = W - 2 * MARGIN
        val size = if (mode == ExportMode.CHORDS) {
            val probe = mono(10f, false)
            val charW = probe.measureText("M") / 10f
            (if (longest == 0) 11f else width / (longest * charW)).coerceIn(6.5f, 11f)
        } else 13f

        if (!continuous || w.remaining < 140f) w.newPage() else w.gap(18f)
        paragraph(w, s.title, paint(20f, bold = true), 26f)
        if (s.artist.isNotBlank()) paragraph(w, s.artist, paint(12f, color = MUTED), 16f)
        if (mode == ExportMode.CHORDS) s.info?.let { w.text(it, paint(11f, color = MUTED), 15f) }
        s.notes?.let { paragraph(w, it, paint(11f, italic = true, color = MUTED), 15f) }
        w.gap(10f)

        val lyricPaint = if (mode == ExportMode.CHORDS) mono(size, false) else paint(size)
        val chordPaint = mono(size, true, CHORD_COLOR)
        val lineH = size * 1.3f
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            // Acordes e letra ficam juntos na mesma página.
            if (line is ExportLine.Chords && lines.getOrNull(i + 1) is ExportLine.Lyrics) w.ensure(lineH * 2)
            when (line) {
                is ExportLine.Section -> { w.ensure(lineH * 3); w.text(line.text, paint(size, bold = true, color = CHORD_COLOR), lineH * 1.1f) }
                is ExportLine.Chords -> w.text(line.text, chordPaint, lineH)
                is ExportLine.Lyrics -> wrapped(w, line.text, lyricPaint, lineH, width, mode)
                is ExportLine.Tab -> w.text(line.text, mono(size, false), lineH)
                is ExportLine.Comment -> wrapped(w, line.text, paint(size, italic = true, color = MUTED), lineH, width, ExportMode.LYRICS)
                ExportLine.Blank -> w.gap(lineH * 0.6f)
            }
            i++
        }
    }

    private fun wrapped(w: Writer, text: String, p: Paint, lineH: Float, width: Float, mode: ExportMode) {
        if (mode == ExportMode.CHORDS || p.measureText(text) <= width) { w.text(text, p, lineH); return }
        val avg = (p.measureText(text) / text.length).coerceAtLeast(1f)
        ExportLayout.wrap(text, (width / avg).toInt().coerceAtLeast(10)).forEach { w.text(it, p, lineH) }
    }

    /** Texto que pode ter várias linhas ou ser comprido: quebra em vez de sair da folha. */
    private fun paragraph(w: Writer, text: String, p: Paint, lineH: Float) =
        text.lines().forEach { wrapped(w, it, p, lineH, W - 2 * MARGIN, ExportMode.LYRICS) }

    private fun score(w: Writer, item: PdfItem.ScoreItem) {
        if (!item.file.exists()) return
        ParcelFileDescriptor.open(item.file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                for (p in 0 until renderer.pageCount) {
                    renderer.openPage(p).use { page ->
                        // O dobro do tamanho na folha A4: uma página escaneada enorme não estoura a memória.
                        val fit = minOf(W / page.width.toFloat(), H / page.height.toFloat())
                        val scale = fit * 2
                        val bmp = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        w.newPage()
                        val dw = page.width * fit
                        val dh = page.height * fit
                        val left = (W - dw) / 2
                        val top = (H - dh) / 2
                        w.canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(left, top, left + dw, top + dh), Paint(Paint.FILTER_BITMAP_FLAG))
                        bmp.recycle()
                        ink(w.canvas, item.ink.strokes(p), left, top, dw)
                        w.y = H.toFloat()
                    }
                }
            }
        }
    }

    /** Anotações da caneta por cima da página, que começa em ([left], [top]) e tem [width] de largura. */
    internal fun ink(canvas: android.graphics.Canvas, strokes: List<InkStroke>, left: Float, top: Float, width: Float) {
        val em = width / SongInk.PAGE_EM
        for (s in strokes) {
            if (s.points.size < 4) continue
            val path = android.graphics.Path().apply {
                moveTo(left + s.points[0] * em, top + s.points[1] * em)
                for (i in 2 until s.points.size - 1 step 2) lineTo(left + s.points[i] * em, top + s.points[i + 1] * em)
            }
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = s.color.toInt()
                if (s.highlighter) alpha = 90
                style = Paint.Style.STROKE
                strokeWidth = s.width * em
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            })
        }
    }

    private fun paint(size: Float, bold: Boolean = false, italic: Boolean = false, color: Int = Color.BLACK) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.SANS_SERIF, when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        })
    }

    private fun mono(size: Float, bold: Boolean, color: Int = Color.BLACK) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    /** Escreve linha a linha, abrindo páginas novas quando acaba o espaço. */
    private class Writer(private val doc: PdfDocument) {
        var pages = 0
        private var page: PdfDocument.Page? = null
        lateinit var canvas: android.graphics.Canvas
        var y = 0f
        val remaining: Float get() = if (page == null) 0f else H - MARGIN - y

        fun newPage() {
            page?.let { finishPage(it) }
            pages++
            val p = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pages).create())
            page = p
            canvas = p.canvas
            y = MARGIN
        }

        private fun finishPage(p: PdfDocument.Page) {
            val n = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = MUTED; textAlign = Paint.Align.CENTER }
            p.canvas.drawText("$pages", W / 2f, H - 18f, n)
            doc.finishPage(p)
        }

        fun ensure(height: Float) {
            if (page == null || y + height > H - MARGIN) newPage()
        }

        fun text(text: String, paint: Paint, lineHeight: Float) {
            ensure(lineHeight)
            y += lineHeight
            canvas.drawText(text, MARGIN, y - lineHeight * 0.25f, paint)
        }

        fun gap(height: Float) {
            if (page == null) return
            y = (y + height).coerceAtMost(H - MARGIN)
        }

        fun finish() {
            page?.let { finishPage(it) }
            page = null
        }
    }
}
