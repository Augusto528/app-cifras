package com.augusto.cifras.presentation.viewer

import com.augusto.cifras.domain.model.ScoreMarker
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.AssistChip
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.appContainer
import com.augusto.cifras.presentation.components.isPresenter
import com.augusto.cifras.presentation.components.isNarrow
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import com.augusto.cifras.settings.PedalConfig
import com.augusto.cifras.settings.PedalAction
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.InputChip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.material.icons.automirrored.filled.QueueMusic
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
    pedal: PedalConfig = PedalConfig(),
    onPageChange: (Int) -> Unit = {},
    onCropChange: (Boolean) -> Unit = {},
    onOrderChange: (List<Int>) -> Unit = {},
    onMarkersChange: (List<ScoreMarker>) -> Unit = {},
    night: Boolean = false,
    /** Fundo preto no palco, em volta das páginas. */
    stageBlack: Boolean = false,
    onNightChange: (Boolean) -> Unit = {},
    /** Volta para a cifra ligada a esta partitura; nulo quando não há. */
    onSwitchLinked: (() -> Unit)? = null,
    /** Página na tela, na hora (o palco sincronizado usa). */
    onPageShown: (Int) -> Unit = {},
) {
    CompositionLocalProvider(LocalPdfNight provides night) {
        ScoreViewerContent(score, file, setlist, stage, onStageChange, onBack, onTurnItem, arrivedFrom, onInk, pedal, onPageChange, onCropChange, onOrderChange, onMarkersChange, night, stageBlack, onNightChange, onSwitchLinked, onPageShown)
    }
}

/** Partitura em modo noturno: cores invertidas (fundo preto, notas claras). */
private val LocalPdfNight = staticCompositionLocalOf { false }

private val NIGHT_FILTER = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        )
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScoreViewerContent(
    score: Score,
    file: File,
    setlist: SetlistPosition?,
    stage: Boolean,
    onStageChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onTurnItem: (Int) -> Unit,
    arrivedFrom: Int,
    onInk: (page: Int, strokes: List<InkStroke>) -> Unit,
    pedal: PedalConfig,
    onPageChange: (Int) -> Unit,
    onCropChange: (Boolean) -> Unit,
    onOrderChange: (List<Int>) -> Unit,
    onMarkersChange: (List<ScoreMarker>) -> Unit,
    night: Boolean,
    stageBlack: Boolean,
    onNightChange: (Boolean) -> Unit,
    onSwitchLinked: (() -> Unit)?,
    onPageShown: (Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Uma partitura que chega pela sincronização com a tela aberta é aberta na hora.
    val arrivals by context.appContainer.driveSync.arrivals.collectAsStateWithLifecycle()
    val arrived = remember(file.path, arrivals) { file.exists() }
    val doc = remember(file.path, arrived) { runCatching { PdfDoc(file) }.getOrNull() }
    DisposableEffect(doc) { onDispose { doc?.close() } }

    var fitWidth by rememberSaveable { mutableStateOf(false) }
    var inkTool by remember { mutableStateOf<InkTool?>(null) }
    var inkColor by remember { mutableStateOf(INK_COLORS.first()) }
    var lastInkPage by remember(score.id) { mutableIntStateOf(0) }
    var showControls by remember { mutableStateOf(false) }
    LaunchedEffect(stage) { if (stage) inkTool = null; showControls = false }

    // Página do PDF em cada posição da leitura; uma repetição aparece mais de uma vez.
    val order = remember(doc, score.pageOrder, score.pageCount) { score.playOrder(doc?.pageCount ?: score.pageCount) }
    val currentOrder by rememberUpdatedState(order)
    val pageCount = order.size
    var ordering by remember { mutableStateOf(false) }
    val listState = remember(score.id) { LazyListState() }
    // Primeira página visível no modo "página inteira" (múltiplo de páginas por tela).
    var firstPage by rememberSaveable(score.id) {
        mutableIntStateOf(
            when {
                arrivedFrom < 0 -> (pageCount - 1).coerceAtLeast(0)
                // Aberta sozinha, volta à última página lida; no repertório, começa do início.
                setlist == null -> (score.lastPage ?: 0).coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                else -> 0
            }
        )
    }
    // Meia página: a metade de cima já mostra a próxima página, a de baixo ainda a atual.
    var halfShown by remember(score.id) { mutableStateOf(false) }
    // Zoom com pinça (só no modo de página inteira).
    var zoom by remember(score.id) { mutableFloatStateOf(1f) }
    var panOffset by remember(score.id) { mutableStateOf(Offset.Zero) }
    val resetZoom = { zoom = 1f; panOffset = Offset.Zero }
    // Guarda a página lida, para abrir nela da próxima vez.
    LaunchedEffect(score.id) {
        snapshotFlow { if (fitWidth) listState.firstVisibleItemIndex else firstPage }
            .collectLatest { position -> onPageShown(currentOrder.getOrElse(position) { 0 }); delay(800); onPageChange(position) }
    }
    // Com a ordem nova mais curta, a posição atual pode não existir mais.
    LaunchedEffect(pageCount) { firstPage = firstPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)) }
    LaunchedEffect(fitWidth) {
        if (fitWidth) listState.scrollToItem(firstPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)))
    }
    var perScreen by remember { mutableIntStateOf(1) }
    var pageDirection by remember { mutableIntStateOf(1) }
    var viewportPx by remember { mutableIntStateOf(0) }

    val visiblePages: () -> List<Int> = {
        if (fitWidth) listState.layoutInfo.visibleItemsInfo.map { order[it.index] }
        else order.drop((firstPage / perScreen) * perScreen).take(perScreen)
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
            resetZoom()
            val half = pedal.scoreHalfTurn && perScreen == 1
            val next = (firstPage / perScreen) * perScreen + d * perScreen
            when {
                half && d > 0 && !halfShown && next < pageCount -> halfShown = true
                half && d < 0 && halfShown -> halfShown = false
                next >= pageCount -> endOfScore(setlist, onTurnItem, context, 1)
                next < 0 -> endOfScore(setlist, onTurnItem, context, -1)
                else -> { pageDirection = d; halfShown = false; firstPage = next }
            }
        }
    }

    // Os gestos guardam a função mais recente (o item do repertório muda sem recriar a tela).
    val turn by rememberUpdatedState(turnPage)
    val inStage by rememberUpdatedState(stage)
    val pedalAction: (PedalAction) -> Unit = { a ->
        when (a) {
            PedalAction.NEXT_PAGE -> turn(1)
            PedalAction.PREV_PAGE -> turn(-1)
            PedalAction.NEXT_SONG -> if (setlist?.hasNext == true) onTurnItem(1) else pageToast(context, "Último item")
            PedalAction.PREV_SONG -> if (setlist?.hasPrevious == true) onTurnItem(-1) else pageToast(context, "Primeiro item")
            PedalAction.TOGGLE_LINKED -> onSwitchLinked?.invoke()
            PedalAction.TOGGLE_SCROLL, PedalAction.NONE -> {}
        }
    }

    var marking by remember { mutableStateOf(false) }
    val jumpTo: (ScoreMarker) -> Unit = { marker ->
        val current = if (fitWidth) listState.firstVisibleItemIndex else (firstPage / perScreen) * perScreen + perScreen - 1
        score.markerPosition(marker.page, order, current)?.let { position ->
            if (fitWidth) scope.launch { listState.scrollToItem(position) }
            else {
                resetZoom()
                pageDirection = if (position >= firstPage) 1 else -1
                halfShown = false
                firstPage = position
            }
        }
    }

    val pages: @Composable (Modifier) -> Unit = { modifier ->
        Box(
            modifier
                .fillMaxSize()
                .background(if (stage && stageBlack) Color.Black else Color(0xFF3A3A3A))
                .pedalKeys(pedal, pedalAction)
                .swipeToTurnSong(enabled = zoom <= 1.01f) { turn(it) }
                .then(if (fitWidth) Modifier else Modifier.pinchZoom(zoom, panOffset) { z, o -> zoom = z; panOffset = o })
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
                    if (arrived) "Não foi possível abrir este PDF."
                    else "O PDF desta partitura ainda não chegou neste aparelho. Com a sincronização ligada, ele vem pelo Wi-Fi.",
                    textAlign = TextAlign.Center,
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
                        items(pageCount) { position ->
                            val page = order[position]
                            val crop = rememberCrop(doc, page, score.cropMargins)
                            val aspect = doc.aspect(page) * (crop?.aspectFactor ?: 1f)
                            PdfPage(doc, page, width, width / aspect, ink, crop)
                        }
                    }
                } else {
                    perScreen = if (boxW > boxH * 1.1f && pageCount > 1) 2 else 1
                    // Mantém a primeira página alinhada ao par certo ao girar a tela.
                    val start = (firstPage / perScreen) * perScreen
                    val halfOn = halfShown && perScreen == 1 && start + 1 < pageCount
                    AnimatedContent(
                        targetState = start to halfOn,
                        transitionSpec = {
                            (slideInHorizontally(tween(300)) { w -> pageDirection * w / 3 } + fadeIn(tween(200))) togetherWith
                                (scaleOut(tween(300), targetScale = 0.96f) + fadeOut(tween(250)))
                        },
                        label = "virar-pagina-pdf",
                    ) { (first, half) ->
                        // A animação de saída ainda pode mostrar uma posição da ordem antiga.
                        if (first + (if (half) 1 else 0) >= pageCount) return@AnimatedContent
                        Row(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = panOffset.x
                                    translationY = panOffset.y
                                },
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val slotW = (boxW - 6.dp * (perScreen - 1)) / perScreen
                            if (half) {
                                HalfTurn(doc, order[first], order[first + 1], slotW, boxH, ink, score.cropMargins, zoom)
                            } else {
                                for (page in order.drop(first).take(perScreen)) {
                                    val crop = rememberCrop(doc, page, score.cropMargins)
                                    val aspect = doc.aspect(page) * (crop?.aspectFactor ?: 1f)
                                    val (w, h) = fit(aspect, slotW, boxH)
                                    PdfPage(doc, page, w, h, ink, crop, zoom)
                                }
                            }
                        }
                    }
                    if (zoom > 1.01f) {
                        SmallFloatingActionButton(
                            onClick = resetZoom,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                        ) { Icon(Icons.Filled.ZoomOutMap, contentDescription = "Ajustar à tela") }
                    }
                    // Deixa a próxima tela pronta para a virada ser instantânea.
                    val prefetchWidth = with(density) { (minOf(slotWidth(boxW, perScreen), boxH * doc.aspect(0))).roundToPx() }
                    LaunchedEffect(start, perScreen, prefetchWidth, order) {
                        for (p in start + perScreen until (start + 2 * perScreen).coerceAtMost(pageCount)) {
                            doc.render(order[p], prefetchWidth)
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

    if (ordering && doc != null) PageOrderDialog(
        doc = doc,
        current = order,
        onSave = { onOrderChange(it); ordering = false },
        onDismiss = { ordering = false },
    )

    if (marking) MarkersDialog(
        markers = score.markers,
        pages = visiblePages().distinct(),
        onChange = onMarkersChange,
        onJump = { marking = false; jumpTo(it) },
        onDismiss = { marking = false },
    )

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
                    Column {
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
                            IconButton(onClick = { onNightChange(!night) }) {
                                Icon(Icons.Filled.DarkMode, contentDescription = if (night) "Partitura clara" else "Modo noturno")
                            }
                            onSwitchLinked?.let { switch ->
                                TextButton(onClick = switch) { Text("Cifra") }
                            }
                            IconButton(onClick = { onStageChange(false) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Sair do modo palco")
                            }
                        }
                        if (score.markers.isNotEmpty()) Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            score.markers.forEach { m -> AssistChip(onClick = { jumpTo(m) }, label = { Text(m.label) }) }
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
                            listOf("Página $pageLabel", score.artist).filter { it.isNotBlank() }.joinToString("  ·  "),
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
                    val presenter = isPresenter()
                    val narrow = isNarrow()
                    onSwitchLinked?.let { switch ->
                        if (narrow) BarButton("Ver a cifra", switch) { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) }
                        else TextButton(onClick = switch) {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null)
                            Text("Cifra", modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                    BarButton(
                        if (fitWidth) "Mostrar a página inteira" else "Ajustar à largura (rolar)",
                        {
                            // Ao voltar para a página inteira, continua na página que estava na tela.
                            if (fitWidth) firstPage = listState.firstVisibleItemIndex
                            fitWidth = !fitWidth
                        },
                    ) { Icon(if (fitWidth) Icons.Filled.ViewDay else Icons.Filled.SwapVert, contentDescription = null) }
                    if (narrow) {
                        // No celular, para o título caber.
                        var menu by remember { mutableStateOf(false) }
                        Box {
                            BarButton("Mais opções", { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = null) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(if (score.cropMargins) "Mostrar as margens" else "Cortar as margens brancas") },
                                    leadingIcon = { Icon(Icons.Filled.Crop, contentDescription = null) },
                                    onClick = { menu = false; onCropChange(!score.cropMargins) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Ordem das páginas") },
                                    leadingIcon = { Icon(Icons.Filled.Repeat, contentDescription = null) },
                                    enabled = doc != null,
                                    onClick = { menu = false; ordering = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Marcadores") },
                                    leadingIcon = { Icon(Icons.Filled.Bookmarks, contentDescription = null) },
                                    enabled = doc != null,
                                    onClick = { menu = false; marking = true },
                                )
                                if (presenter) DropdownMenuItem(
                                    text = { Text(if (night) "Partitura clara" else "Modo noturno") },
                                    leadingIcon = { Icon(Icons.Filled.DarkMode, contentDescription = null) },
                                    onClick = { menu = false; onNightChange(!night) },
                                )
                            }
                        }
                    } else {
                        BarButton(
                            if (score.cropMargins) "Mostrar as margens" else "Cortar as margens brancas",
                            { onCropChange(!score.cropMargins) },
                            highlighted = score.cropMargins,
                        ) { Icon(Icons.Filled.Crop, contentDescription = null) }
                        BarButton(
                            "Ordem das páginas, com repetições",
                            { ordering = true },
                            enabled = doc != null,
                            highlighted = score.pageOrder.isNotEmpty(),
                        ) { Icon(Icons.Filled.Repeat, contentDescription = null) }
                        BarButton(
                            "Marcadores: pular ao refrão, à coda…",
                            { marking = true },
                            enabled = doc != null,
                            highlighted = score.markers.isNotEmpty(),
                        ) { Icon(Icons.Filled.Bookmarks, contentDescription = null) }
                        if (presenter) BarButton(
                            if (night) "Partitura clara" else "Modo noturno (fundo escuro)",
                            { onNightChange(!night) },
                            highlighted = night,
                        ) { Icon(Icons.Filled.DarkMode, contentDescription = null) }
                    }
                    if (presenter) BarButton(
                        "Anotar com a S Pen",
                        { inkTool = if (inkTool == null) InkTool.PEN else null },
                        highlighted = inkTool != null,
                    ) { Icon(Icons.Filled.Draw, contentDescription = null) }
                    if (presenter && narrow) {
                        BarButton("Modo palco", { onStageChange(true) }) { Icon(Icons.Filled.Fullscreen, contentDescription = null) }
                    } else if (presenter) TextButton(onClick = { onStageChange(true) }) {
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

/** Escolhe em que ordem as páginas são tocadas: tocar numa página a põe no fim da lista. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PageOrderDialog(doc: PdfDoc, current: List<Int>, onSave: (List<Int>) -> Unit, onDismiss: () -> Unit) {
    var order by remember { mutableStateOf(current) }
    val natural = (0 until doc.pageCount).toList()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ordem das páginas") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Toque nas páginas na ordem em que você toca. Para repetir uma página, toque nela de novo. Toque num número da ordem para tirar a página.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (order.isEmpty()) Text("Nenhuma página escolhida ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    order.forEachIndexed { i, page ->
                        InputChip(
                            selected = true,
                            onClick = { order = order.filterIndexed { j, _ -> j != i } },
                            label = { Text("${page + 1}") },
                            modifier = Modifier.semantics { contentDescription = "Tirar a página ${page + 1}, posição ${i + 1}" },
                        )
                    }
                }
                Row {
                    TextButton(onClick = { order = emptyList() }) { Text("Começar do zero") }
                    TextButton(onClick = { order = natural }) { Text("Ordem do PDF") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    natural.forEach { page ->
                        Column(
                            Modifier.clickable(onClickLabel = "Pôr no fim da ordem") { if (order.size < MAX_ORDER) order = order + page },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PdfPage(doc, page, 72.dp, 72.dp / doc.aspect(page), { _, _ -> Modifier })
                            Text("${page + 1}", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(if (order == natural) emptyList() else order) }, enabled = order.isNotEmpty()) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Lista de marcadores: tocar pula para a página; embaixo, marca uma das [pages] que estão na tela. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarkersDialog(
    markers: List<ScoreMarker>,
    pages: List<Int>,
    onChange: (List<ScoreMarker>) -> Unit,
    onJump: (ScoreMarker) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(pages.firstOrNull() ?: 0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Marcadores") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (markers.isEmpty()) Text("Marque o refrão ou a coda para pular direto para essa página, também no palco.")
                markers.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onJump(m) }, modifier = Modifier.weight(1f)) {
                            Text("${m.label}  ·  página ${m.page + 1}", modifier = Modifier.fillMaxWidth())
                        }
                        IconButton(onClick = { onChange(markers - m) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Apagar o marcador ${m.label}")
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(20) },
                    label = { Text("Novo marcador") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Refrão", "Coda", "Segno", "Solo", "Final").forEach { s ->
                        AssistChip(onClick = { name = s }, label = { Text(s) })
                    }
                }
                if (pages.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pages.forEach { p -> FilterChip(page == p, { page = p }, { Text("Página ${p + 1}") }) }
                }
                Button(
                    onClick = { onChange((markers + ScoreMarker(name.trim(), page)).distinct().sortedBy { it.page }); name = "" },
                    enabled = name.isNotBlank(),
                ) { Text("Marcar a página ${page + 1}") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

private const val MAX_ORDER = 200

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

/** Área útil da página (sem as margens brancas), em frações de 0 a 1. */
private data class CropBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = (right - left).coerceAtLeast(0.05f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.05f)
    /** Quanto a proporção da página muda ao cortar. */
    val aspectFactor: Float get() = width / height
}

@Composable
private fun rememberCrop(doc: PdfDoc, page: Int, enabled: Boolean): CropBox? {
    if (!enabled) return null
    val state = produceState(doc.cachedCrop(page), doc, page) { if (value == null) value = doc.crop(page) }
    return state.value
}

/** Nitidez extra ao dar zoom: renderiza em degraus para não redesenhar a cada movimento. */
private fun zoomStep(zoom: Float): Float = when {
    zoom < 1.4f -> 1f
    zoom < 2.2f -> 2f
    else -> 3f
}

/**
 * Uma página do PDF desenhada no tamanho em que aparece, com as anotações por cima. Com
 * [crop], só a área útil aparece; a página inteira continua por baixo (as anotações ficam no
 * mesmo lugar, com ou sem corte).
 */
@Composable
private fun PdfPage(
    doc: PdfDoc,
    page: Int,
    width: Dp,
    height: Dp,
    ink: @Composable (Int, Int) -> Modifier,
    crop: CropBox? = null,
    zoom: Float = 1f,
) {
    val density = LocalDensity.current
    val c = crop ?: CropBox(0f, 0f, 1f, 1f)
    val fullW = width / c.width
    val fullH = height / c.height
    val fullWidthPx = with(density) { fullW.roundToPx() }.coerceAtLeast(1)
    val renderPx = (fullWidthPx * zoomStep(zoom)).roundToInt()
    var bitmap by remember(doc, page) { mutableStateOf(doc.cached(page, renderPx)) }
    LaunchedEffect(doc, page, renderPx) {
        // Mantém a imagem atual enquanto a nova (mais nítida) é desenhada.
        doc.render(page, renderPx)?.let { bitmap = it }
    }
    val night = LocalPdfNight.current
    Box(Modifier.size(width, height).clipToBounds().background(if (night) Color.Black else Color.White)) {
        Box(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .offset(x = -fullW * c.left, y = -fullH * c.top)
                .size(fullW, fullH)
                .then(ink(page, fullWidthPx))
        ) {
            val image = bitmap
            if (image == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                Image(
                    image,
                    contentDescription = "Página ${page + 1}",
                    contentScale = ContentScale.FillBounds,
                    colorFilter = if (night) NIGHT_FILTER else null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * Meia página virada: em cima, a metade de cima da próxima página; embaixo, a metade de baixo
 * da atual, que ainda está sendo tocada.
 */
@Composable
private fun HalfTurn(doc: PdfDoc, page: Int, next: Int, slotW: Dp, boxH: Dp, ink: @Composable (Int, Int) -> Modifier, cropOn: Boolean, zoom: Float) {
    val cropNow = rememberCrop(doc, page, cropOn)
    val cropNext = rememberCrop(doc, next, cropOn)
    val (w, h) = fit(doc.aspect(page) * (cropNow?.aspectFactor ?: 1f), slotW, boxH)
    val (w2, h2) = fit(doc.aspect(next) * (cropNext?.aspectFactor ?: 1f), slotW, boxH)
    Column(Modifier.width(maxOf(w, w2)), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(w2, h2 / 2).clipToBounds()) {
            Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)) {
                PdfPage(doc, next, w2, h2, ink, cropNext, zoom)
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(MaterialTheme.colorScheme.primary))
        Box(Modifier.size(w, h / 2).clipToBounds()) {
            Box(Modifier.wrapContentSize(Alignment.BottomStart, unbounded = true).align(Alignment.BottomStart)) {
                PdfPage(doc, page, w, h, ink, cropNow, zoom)
            }
        }
    }
}

/**
 * Pinça com dois dedos para dar zoom; com zoom, um dedo arrasta a página. A S Pen não entra
 * aqui (ela anota). Um dedo sem zoom fica livre para virar a página.
 */
@Composable
private fun Modifier.pinchZoom(zoom: Float, offset: Offset, onChange: (Float, Offset) -> Unit): Modifier {
    val currentZoom by rememberUpdatedState(zoom)
    val currentOffset by rememberUpdatedState(offset)
    val change by rememberUpdatedState(onChange)
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var z = currentZoom
            var o = currentOffset
            do {
                val event = awaitPointerEvent()
                val fingers = event.changes.count { it.pressed && it.type == PointerType.Touch }
                val center = Offset(size.width / 2f, size.height / 2f)
                if (fingers >= 2) {
                    val newZ = (z * event.calculateZoom()).coerceIn(1f, 4f)
                    val applied = newZ / z
                    val centroid = event.calculateCentroid(useCurrent = true)
                    o = (o * applied) + (centroid - center) * (1 - applied) + event.calculatePan()
                    z = newZ
                    o = clampPan(o, z, size.width.toFloat(), size.height.toFloat())
                    change(z, o)
                    event.changes.forEach { it.consume() }
                } else if (fingers == 1 && z > 1.01f) {
                    val pan = event.calculatePan()
                    if (pan != Offset.Zero) {
                        o = clampPan(o + pan, z, size.width.toFloat(), size.height.toFloat())
                        change(z, o)
                        event.changes.forEach { it.consume() }
                    }
                }
            } while (event.changes.any { it.pressed })
            if (z <= 1.01f) change(1f, Offset.Zero)
        }
    }
}

private fun clampPan(o: Offset, zoom: Float, w: Float, h: Float): Offset {
    val maxX = w * (zoom - 1) / 2
    val maxY = h * (zoom - 1) / 2
    return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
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

    private val crops = HashMap<Int, CropBox>()

    fun cachedCrop(page: Int): CropBox? = synchronized(crops) { crops[page] }

    /** Acha a área com conteúdo da página (fora das margens brancas), numa versão pequena dela. */
    suspend fun crop(page: Int): CropBox = withContext(Dispatchers.IO) {
        cachedCrop(page)?.let { return@withContext it }
        val full = CropBox(0f, 0f, 1f, 1f)
        val box = synchronized(this@PdfDoc) {
            if (closed || page !in 0 until pageCount) return@withContext full
            runCatching {
                val p = renderer.openPage(page)
                try {
                    val w = 300
                    val h = (w / aspect(page)).roundToInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val px = IntArray(w * h)
                    bmp.getPixels(px, 0, w, 0, 0, w, h)
                    bmp.recycle()
                    var minX = w; var minY = h; var maxX = -1; var maxY = -1
                    for (y in 0 until h) for (x in 0 until w) {
                        val c = px[y * w + x]
                        val lum = ((c shr 16 and 0xFF) * 3 + (c shr 8 and 0xFF) * 6 + (c and 0xFF)) / 10
                        if (lum < 225) {
                            if (x < minX) minX = x
                            if (x > maxX) maxX = x
                            if (y < minY) minY = y
                            if (y > maxY) maxY = y
                        }
                    }
                    if (maxX < 0) full else {
                        val pad = 0.015f
                        CropBox(
                            (minX / w.toFloat() - pad).coerceAtLeast(0f),
                            (minY / h.toFloat() - pad).coerceAtLeast(0f),
                            ((maxX + 1) / w.toFloat() + pad).coerceAtMost(1f),
                            ((maxY + 1) / h.toFloat() + pad).coerceAtMost(1f),
                        )
                    }
                } finally {
                    p.close()
                }
            }.getOrDefault(full)
        }
        synchronized(crops) { crops[page] = box }
        box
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
