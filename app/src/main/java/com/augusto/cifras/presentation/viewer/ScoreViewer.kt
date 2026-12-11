package com.augusto.cifras.presentation.viewer

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.augusto.cifras.domain.model.InkStroke
import com.augusto.cifras.domain.model.Score
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import kotlin.math.roundToInt

/** Largura de uma página em "em" das anotações: os traços acompanham o tamanho da página. */
private const val PAGE_EM = 40f

/** Maior largura de renderização, para não estourar a memória em telas grandes. */
private const val MAX_RENDER_WIDTH = 2400

/**
 * Leitor de partitura em PDF. Mostra a página inteira na tela (duas lado a lado quando a tela
 * está deitada) ou as páginas em sequência ajustadas à largura. Toques nas laterais, o gesto
 * de arrastar e o pedal viram a página; depois da última, passa para o próximo item do
 * repertório. A S Pen anota por cima de cada página sem mexer no PDF.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoreViewer(
    score: Score,
    file: File,
    setlist: SetlistPosition?,
    stage: Boolean,
    onStageChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onTurnItem: (Int) -> Unit,
    arrivedFrom: Int,
    onInk: (page: Int, strokes: List<InkStroke>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val doc = remember(file.path) { runCatching { PdfDoc(file) }.getOrNull() }
    DisposableEffect(doc) { onDispose { doc?.close() } }

    var fitWidth by rememberSaveable { mutableStateOf(false) }
    var inkTool by remember { mutableStateOf<InkTool?>(null) }
    var inkColor by remember { mutableStateOf(INK_COLORS.first()) }
    var lastInkPage by remember(score.id) { mutableIntStateOf(0) }
    var showControls by remember { mutableStateOf(false) }
    LaunchedEffect(stage) { if (stage) inkTool = null; showControls = false }

    val pageCount = doc?.pageCount ?: score.pageCount
    val listState = remember(score.id) { LazyListState() }
    // Primeira página visível no modo "página inteira" (múltiplo de páginas por tela).
    var firstPage by rememberSaveable(score.id) {
        mutableIntStateOf(if (arrivedFrom < 0) (pageCount - 1).coerceAtLeast(0) else 0)
    }
    var perScreen by remember { mutableIntStateOf(1) }
    var pageDirection by remember { mutableIntStateOf(1) }
    var viewportPx by remember { mutableIntStateOf(0) }

    val visiblePages: () -> List<Int> = {
        if (fitWidth) listState.layoutInfo.visibleItemsInfo.map { it.index }
        else (firstPage until (firstPage + perScreen).coerceAtMost(pageCount)).toList()
    }

    val turnPage: (Int) -> Unit = { d ->
        if (fitWidth) {
            val atEnd = !listState.canScrollForward
            val atStart = !listState.canScrollBackward
            when {
                d > 0 && atEnd -> endOfScore(setlist, onTurnItem, context, 1)
                d < 0 && atStart -> endOfScore(setlist, onTurnItem, context, -1)
                else -> scope.launch { listState.animateScrollBy(d * viewportPx.coerceAtLeast(600) * 0.85f) }
            }
        } else {
            val next = (firstPage / perScreen) * perScreen + d * perScreen
            when {
                next >= pageCount -> endOfScore(setlist, onTurnItem, context, 1)
                next < 0 -> endOfScore(setlist, onTurnItem, context, -1)
                else -> { pageDirection = d; firstPage = next }
            }
        }
    }

    // Os gestos guardam a função mais recente (o item do repertório muda sem recriar a tela).
    val turn by rememberUpdatedState(turnPage)
    val inStage by rememberUpdatedState(stage)

    val pages: @Composable (Modifier) -> Unit = { modifier ->
        Box(
            modifier
                .fillMaxSize()
                .background(Color(0xFF3A3A3A))
                .pageTurnKeys { turn(it) }
                .swipeToTurnSong(enabled = true) { turn(it) }
                .reliableTap { pos, width ->
                    when {
                        pos.x < width * 0.2f -> turn(-1)
                        pos.x > width * 0.8f -> turn(1)
                        inStage -> showControls = !showControls
                    }
                }
                .padding(4.dp)
        ) {
            if (doc == null) {
                Text(
                    "Não foi possível abrir este PDF.",
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center),
                )
                return@Box
            }
            val ink: @Composable (Int, Int) -> Modifier = { page, widthPx ->
                Modifier.inkLayer(
                    strokes = score.ink.strokes(page),
                    emPx = widthPx / PAGE_EM,
                    tool = inkTool,
                    color = inkColor,
                    onChange = { lastInkPage = page; onInk(page, it) },
                )
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val boxW = maxWidth
                val boxH = maxHeight
                if (boxH.value > 0f) viewportPx = with(density) { boxH.roundToPx() }
                if (fitWidth) {
                    val width = if (boxW > boxH) boxW * 0.8f else boxW
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(pageCount) { page ->
                            val aspect = doc.aspect(page)
                            PdfPage(doc, page, width, width / aspect, ink)
                        }
                    }
                } else {
                    perScreen = if (boxW > boxH * 1.1f && pageCount > 1) 2 else 1
                    // Mantém a primeira página alinhada ao par certo ao girar a tela.
                    val start = (firstPage / perScreen) * perScreen
                    AnimatedContent(
                        targetState = start,
                        transitionSpec = {
                            (slideInHorizontally(tween(300)) { w -> pageDirection * w / 3 } + fadeIn(tween(200))) togetherWith
                                (scaleOut(tween(300), targetScale = 0.96f) + fadeOut(tween(250)))
                        },
                        label = "virar-pagina-pdf",
                    ) { first ->
                        Row(
                            Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val slotW = (boxW - 6.dp * (perScreen - 1)) / perScreen
                            for (page in first until (first + perScreen).coerceAtMost(pageCount)) {
                                val aspect = doc.aspect(page)
                                val (w, h) = fit(aspect, slotW, boxH)
                                PdfPage(doc, page, w, h, ink)
                            }
                        }
                    }
                    // Deixa a próxima tela pronta para a virada ser instantânea.
                    val prefetchWidth = with(density) { (minOf(slotWidth(boxW, perScreen), boxH * doc.aspect(0))).roundToPx() }
                    LaunchedEffect(start, perScreen, prefetchWidth) {
                        for (p in start + perScreen until (start + 2 * perScreen).coerceAtMost(pageCount)) {
                            doc.render(p, prefetchWidth)
                        }
                    }
                }
            }
        }
    }

    val pageLabel = run {
        val shown = visiblePagesLabel(fitWidth, firstPage, perScreen, pageCount, listState.firstVisibleItemIndex)
        "$shown de $pageCount"
    }

    val inkToolbar: @Composable () -> Unit = {
        inkTool?.let { tool ->
            InkToolbar(
                tool = tool,
                color = inkColor,
                onTool = { inkTool = it },
                onColor = { inkColor = it; if (inkTool == InkTool.ERASER) inkTool = InkTool.PEN },
                onUndo = {
                    val strokes = score.ink.strokes(lastInkPage)
                    if (strokes.isNotEmpty()) onInk(lastInkPage, strokes.dropLast(1))
                },
                onClear = { visiblePages().forEach { onInk(it, emptyList()) } },
                onDone = { inkTool = null },
                clearHint = "Apagar as anotações das páginas na tela",
            )
        }
    }

    if (stage) {
        Box(Modifier.fillMaxSize()) {
            pages(Modifier)
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
                ) {
                    Row(
                        Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${score.title}  ·  $pageLabel",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                        setlist?.let { Text("${it.index + 1}/${it.total}", style = MaterialTheme.typography.labelMedium) }
                        IconButton(onClick = { onStageChange(false) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Sair do modo palco")
                        }
                    }
                }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(score.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOf(score.artist, "Página $pageLabel").filter { it.isNotBlank() }.joinToString("  ·  "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
                actions = {
                    BarButton(
                        if (fitWidth) "Mostrar a página inteira" else "Ajustar à largura (rolar)",
                        { fitWidth = !fitWidth },
                    ) { Icon(if (fitWidth) Icons.Filled.ViewDay else Icons.Filled.SwapVert, contentDescription = null) }
                    BarButton(
                        "Anotar com a S Pen",
                        { inkTool = if (inkTool == null) InkTool.PEN else null },
                        highlighted = inkTool != null,
                    ) { Icon(Icons.Filled.Draw, contentDescription = null) }
                    TextButton(onClick = { onStageChange(true) }) {
                        Icon(Icons.Filled.Fullscreen, contentDescription = null)
                        Text("Palco", modifier = Modifier.padding(start = 4.dp))
                    }
                },
            )
        },
        bottomBar = {
            setlist?.let { pos -> SetlistBar(pos, onPrevious = { onTurnItem(-1) }, onNext = { onTurnItem(1) }) }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            inkToolbar()
            pages(Modifier.weight(1f))
        }
    }
}

private fun endOfScore(setlist: SetlistPosition?, onTurnItem: (Int) -> Unit, context: android.content.Context, d: Int) {
    when {
        d > 0 && setlist?.hasNext == true -> onTurnItem(1)
        d < 0 && setlist?.hasPrevious == true -> onTurnItem(-1)
        d > 0 -> pageToast(context, "Fim da partitura")
        else -> pageToast(context, "Início da partitura")
    }
}

private fun visiblePagesLabel(fitWidth: Boolean, firstPage: Int, perScreen: Int, pageCount: Int, firstVisible: Int): String {
    if (fitWidth) return "${firstVisible + 1}"
    val start = (firstPage / perScreen) * perScreen
    val end = (start + perScreen).coerceAtMost(pageCount)
    return if (end - start > 1) "${start + 1}–$end" else "${start + 1}"
}

private fun slotWidth(boxW: Dp, perScreen: Int): Dp = (boxW - 6.dp * (perScreen - 1)) / perScreen

/** Maior tamanho com a proporção da página que cabe na área. */
private fun fit(aspect: Float, maxW: Dp, maxH: Dp): Pair<Dp, Dp> =
    if (maxW / maxH > aspect) (maxH * aspect) to maxH else maxW to (maxW / aspect)

/** Uma página do PDF desenhada na largura exata em que aparece, com as anotações por cima. */
@Composable
private fun PdfPage(doc: PdfDoc, page: Int, width: Dp, height: Dp, ink: @Composable (Int, Int) -> Modifier) {
    val widthPx = with(LocalDensity.current) { width.roundToPx() }.coerceAtLeast(1)
    val bitmap by produceState<ImageBitmap?>(doc.cached(page, widthPx), doc, page, widthPx) {
        if (value == null) value = doc.render(page, widthPx)
    }
    Box(
        Modifier
            .size(width, height)
            .background(Color.White)
            .then(ink(page, widthPx))
    ) {
        val image = bitmap
        if (image == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else {
            Image(image, contentDescription = "Página ${page + 1}", contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * PDF aberto com o leitor do Android. O leitor só desenha uma página por vez, então as
 * chamadas são feitas uma de cada vez; as últimas páginas desenhadas ficam guardadas.
 */
private class PdfDoc(file: File) : Closeable {
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(fd)
    private var closed = false
    val pageCount: Int = renderer.pageCount

    private val aspects: FloatArray = FloatArray(pageCount) { i ->
        val p = renderer.openPage(i)
        try { p.width.toFloat() / p.height.coerceAtLeast(1) } finally { p.close() }
    }

    private val cache = object : LruCache<String, ImageBitmap>(96 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun aspect(page: Int): Float = aspects.getOrElse(page) { 0.707f }.takeIf { it > 0f } ?: 0.707f

    fun cached(page: Int, widthPx: Int): ImageBitmap? = cache.get(key(page, widthPx))

    suspend fun render(page: Int, widthPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val w = widthPx.coerceIn(1, MAX_RENDER_WIDTH)
        cache.get(key(page, w))?.let { return@withContext it }
        synchronized(this@PdfDoc) {
            if (closed || page !in 0 until pageCount) return@withContext null
            runCatching {
                val p = renderer.openPage(page)
                try {
                    val h = (w / aspect(page)).roundToInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp.asImageBitmap().also { cache.put(key(page, w), it) }
                } finally {
                    p.close()
                }
            }.getOrNull()
        }
    }

    private fun key(page: Int, widthPx: Int) = "$page:${widthPx.coerceIn(1, MAX_RENDER_WIDTH)}"

    override fun close() {
        synchronized(this) {
            if (closed) return
            closed = true
            renderer.close()
            fd.close()
        }
        cache.evictAll()
    }
}
