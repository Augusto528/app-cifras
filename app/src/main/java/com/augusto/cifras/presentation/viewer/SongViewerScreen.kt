package com.augusto.cifras.presentation.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.augusto.cifras.appContainer
import com.augusto.cifras.domain.music.AccidentalPreference
import com.augusto.cifras.domain.model.SheetColumns
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.ui.draw.rotate
import com.augusto.cifras.presentation.chords.ChordDialog
import com.augusto.cifras.presentation.chords.ChordStrip
import com.augusto.cifras.presentation.components.ChordSheet
import com.augusto.cifras.presentation.setlists.AddToSetlistDialog
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongViewerScreen(
    songId: String,
    setlistId: String?,
    startIndex: Int,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val container = LocalContext.current.appContainer
    val viewModel: SongViewerViewModel = viewModel(
        key = "viewer-$songId-$setlistId-$startIndex",
        factory = viewModelFactory {
            initializer {
                SongViewerViewModel(
                    initialSongId = songId,
                    setlistId = setlistId,
                    startIndex = startIndex,
                    songs = container.songRepository,
                    setlists = container.setlistRepository,
                    settingsRepository = container.settingsRepository,
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val allSetlists by viewModel.allSetlists.collectAsStateWithLifecycle()
    val song = state.song

    var addingToSetlist by remember { mutableStateOf(false) }
    var openChord by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingKey by rememberSaveable { mutableStateOf(false) }
    val keyPicker: @Composable () -> Unit = {
        if (pickingKey) {
            KeyPickerDialog(
                baseKey = state.baseKey,
                currentSteps = state.transposeSteps,
                preference = state.settings.accidentalPreference,
                onPick = { steps -> viewModel.setTranspose(steps); pickingKey = false },
                onDismiss = { pickingKey = false },
            )
        }
    }
    var stageMode by rememberSaveable { mutableStateOf(false) }
    var scrolling by remember { mutableStateOf(false) }

    // Ao trocar de música no repertório, volta ao topo e pausa a rolagem.
    val verticalScroll = remember(song?.id) { ScrollState(0) }
    LaunchedEffect(song?.id) { scrolling = false }

    AutoScrollEffect(
        scrollState = verticalScroll,
        running = scrolling && song != null,
        speedLevel = state.scrollSpeed,
        onReachedEnd = { scrolling = false },
    )
    KeepScreenOn(enabled = stageMode || scrolling)
    ImmersiveMode(enabled = stageMode)
    BackHandler(enabled = stageMode) { stageMode = false }

    if (stageMode && song != null) {
        StageMode(
            state = state,
            scrollState = verticalScroll,
            scrolling = scrolling,
            onToggleScroll = { scrolling = !scrolling },
            onSpeed = viewModel::changeScrollSpeed,
            onFontSize = viewModel::changeFontSize,
            onTranspose = viewModel::transposeBy,
            onPrevious = viewModel::previous,
            onNext = viewModel::next,
            onExit = { stageMode = false },
            onChordClick = { openChord = it },
            onToggleChords = viewModel::toggleChordStrip,
            onPickKey = { pickingKey = true },
            onCycleColumns = viewModel::cycleColumns,
        )
        keyPicker()
        // No palco, o diagrama segue o instrumento escolhido fora dele, sem troca.
        openChord?.let { symbol ->
            ChordDialog(symbol, state.settings.chordInstrument, onInstrumentChange = null, onDismiss = { openChord = null })
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(song?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        if (!song?.artist.isNullOrBlank()) {
                            Text(
                                song!!.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
                actions = {
                    if (song != null) {
                        TextButton(onClick = { stageMode = true }) {
                            Icon(Icons.Filled.Fullscreen, contentDescription = null)
                            Text("Modo palco", modifier = Modifier.padding(start = 4.dp))
                        }
                        IconButton(onClick = viewModel::toggleFavorite) {
                            Icon(
                                if (song.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = if (song.isFavorite) "Remover dos favoritos" else "Adicionar aos favoritos",
                                tint = if (song.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = { addingToSetlist = true }) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Adicionar a um repertório")
                        }
                        IconButton(onClick = { scrolling = false; onEdit(song.id) }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar cifra")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (song != null) Column {
                state.setlist?.let { pos ->
                    SetlistBar(pos, onPrevious = viewModel::previous, onNext = viewModel::next)
                }
                ViewerControls(
                    state = state,
                    scrolling = scrolling,
                    onToggleScroll = { scrolling = !scrolling },
                    onSpeed = viewModel::changeScrollSpeed,
                    onTranspose = viewModel::transposeBy,
                    onPickKey = { pickingKey = true },
                    onCycleColumns = viewModel::cycleColumns,
                    onFontSize = viewModel::changeFontSize,
                    onCycleAccidentals = viewModel::cycleAccidentals,
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.notFound || song == null -> Text("Esta música não existe mais.", Modifier.align(Alignment.Center))
                else -> Column(Modifier.fillMaxSize()) {
                    ChordStrip(
                        state.chords,
                        expanded = state.settings.showChordStrip,
                        onToggle = viewModel::toggleChordStrip,
                        onChordClick = { openChord = it },
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    SheetArea(
                        state,
                        verticalScroll,
                        Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        onChordClick = { openChord = it },
                    )
                }
            }
        }
    }

    openChord?.let { symbol ->
        ChordDialog(
            symbol = symbol,
            instrument = state.settings.chordInstrument,
            onInstrumentChange = viewModel::setChordInstrument,
            onDismiss = { openChord = null },
        )
    }

    keyPicker()

    if (addingToSetlist) {
        AddToSetlistDialog(
            setlists = allSetlists,
            onDismiss = { addingToSetlist = false },
            onPick = { id -> viewModel.addToSetlist(id); addingToSetlist = false },
            onCreate = { name -> viewModel.createSetlistWith(name); addingToSetlist = false },
        )
    }
}

/** Área rolável com as informações e a cifra. */
@Composable
private fun SheetArea(
    state: SongViewerUiState,
    scrollState: ScrollState,
    contentPadding: Modifier,
    showInfo: Boolean = true,
    onChordClick: ((String) -> Unit)? = null,
) {
    val song = state.song ?: return
    val columns = state.settings.sheetColumns
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            // Em uma coluna, a cifra inteira rola para o lado; em várias, cada coluna rola sozinha.
            .then(if (columns == 1) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .then(contentPadding)
    ) {
        if (showInfo) SongInfo(state)
        if (song.content.isEmpty) {
            Text(
                "Esta música ainda não tem cifra. Toque no lápis para escrever.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        } else if (columns == 1) {
            ChordSheet(
                content = state.content,
                fontSize = state.settings.sheetFontSize,
                onChordClick = onChordClick,
                // Espaço no fim para a última linha poder subir até o meio da tela.
                modifier = Modifier.padding(top = 16.dp, bottom = 320.dp),
            )
        } else {
            // Colunas de altura parecida, lidas da esquerda para a direita.
            // Sem tablaturas: elas ocupam mais da metade da largura e só aparecem em uma coluna.
            val parts = remember(state.content, columns) {
                SheetColumns.split(SheetColumns.withoutTabs(state.content), columns)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                repeat(columns) { i ->
                    Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                        parts.getOrNull(i)?.let { part ->
                            ChordSheet(content = part, fontSize = state.settings.sheetFontSize, onChordClick = onChordClick)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modo palco: tela cheia só com a cifra. Um toque mostra ou esconde os controles, que
 * somem sozinhos depois de alguns segundos enquanto a rolagem está ligada.
 */
@Composable
private fun StageMode(
    state: SongViewerUiState,
    scrollState: ScrollState,
    scrolling: Boolean,
    onToggleScroll: () -> Unit,
    onSpeed: (Float) -> Unit,
    onFontSize: (Float) -> Unit,
    onTranspose: (Int) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onExit: () -> Unit,
    onChordClick: (String) -> Unit,
    onToggleChords: () -> Unit,
    onPickKey: () -> Unit,
    onCycleColumns: () -> Unit,
) {
    val song = state.song ?: return
    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteraction by remember { mutableStateOf(0L) }
    fun touch() { controlsVisible = true; lastInteraction = System.nanoTime() }

    LaunchedEffect(controlsVisible, scrolling, lastInteraction) {
        if (controlsVisible && scrolling) {
            delay(4_000)
            controlsVisible = false
        }
    }

    // Surface garante a cor do texto certa em cada tema (preto no claro, branco no escuro).
    Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { if (controlsVisible) controlsVisible = false else touch() })
            }
    ) {
        Column(Modifier.fillMaxSize()) {
            // Cabeçalho fixo: nome centralizado e tom no canto direito, sempre visíveis.
            Box(Modifier.fillMaxWidth().padding(start = 40.dp, end = 24.dp, top = 16.dp)) {
                Column(
                    Modifier.align(Alignment.Center).padding(horizontal = 140.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    if (song.artist.isNotBlank()) {
                        Text(
                            song.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (state.chords.isNotEmpty()) {
                    // Só o "V", sem texto: aponta para baixo com os acordes recolhidos.
                    val rotation by animateFloatAsState(if (state.settings.showChordStrip) 180f else 0f, label = "chevron")
                    IconButton(
                        onClick = onToggleChords,
                        modifier = Modifier.align(Alignment.TopStart).offset(x = (-12).dp, y = (-8).dp),
                    ) {
                        Icon(
                            Icons.Filled.ExpandMore,
                            contentDescription = if (state.settings.showChordStrip) "Recolher acordes" else "Mostrar acordes",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.rotate(rotation),
                        )
                    }
                }
                Column(Modifier.align(Alignment.TopEnd), horizontalAlignment = Alignment.End) {
                    state.displayedKey?.let { key ->
                        Text(
                            key,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    if (song.capo > 0) {
                        Text(
                            "Capo ${song.capo}ª casa",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            ChordStrip(
                state.chords,
                expanded = state.settings.showChordStrip,
                onToggle = onToggleChords,
                onChordClick = onChordClick,
                modifier = Modifier.padding(top = 8.dp),
                startPadding = 40.dp,
                showToggle = false,
            )
            SheetArea(state, scrollState, Modifier.padding(horizontal = 40.dp, vertical = 12.dp), showInfo = false)
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onExit) { Icon(Icons.Filled.FullscreenExit, contentDescription = "Sair do modo palco") }
                    state.setlist?.let { pos ->
                        IconButton(onClick = { touch(); onPrevious() }, enabled = pos.hasPrevious) {
                            Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "Música anterior")
                        }
                        Text("${pos.index + 1}/${pos.total}", style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = { touch(); onNext() }, enabled = pos.hasNext) {
                            Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Próxima música")
                        }
                    }
                    StageDivider()
                    ScrollControls(state.scrollSpeed, scrolling, onToggle = { touch(); onToggleScroll() }, onSpeed = { touch(); onSpeed(it) })
                    StageDivider()
                    IconButton(onClick = { touch(); onTranspose(-1) }) { Icon(Icons.Filled.Remove, contentDescription = "Diminuir meio tom") }
                    TextButton(onClick = { touch(); onPickKey() }) {
                        Text(state.displayedKey ?: "Tom", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { touch(); onTranspose(1) }) { Icon(Icons.Filled.Add, contentDescription = "Aumentar meio tom") }
                    StageDivider()
                    IconButton(onClick = { touch(); onFontSize(-2f) }) { Icon(Icons.Filled.TextDecrease, contentDescription = "Diminuir fonte") }
                    IconButton(onClick = { touch(); onFontSize(2f) }) { Icon(Icons.Filled.TextIncrease, contentDescription = "Aumentar fonte") }
                    StageDivider()
                    ColumnsButton(state.settings.sheetColumns) { touch(); onCycleColumns() }
                }
            }
        }
    }
    }
}

/** Alterna 1, 2 e 3 colunas; mostra quantas estão em uso. */
@Composable
private fun ColumnsButton(columns: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(Icons.Filled.ViewColumn, contentDescription = "Colunas")
        Text("$columns", fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun StageDivider() = ControlDivider(8.dp)

/** Separador vertical de altura fixa entre grupos de controles. */
@Composable
private fun ControlDivider(horizontal: androidx.compose.ui.unit.Dp = 12.dp) {
    Box(
        Modifier
            .padding(horizontal = horizontal)
            .width(1.dp)
            .height(28.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

/** Iniciar ou pausar a rolagem e ajustar a velocidade. */
@Composable
private fun ScrollControls(speed: Float, scrolling: Boolean, onToggle: () -> Unit, onSpeed: (Float) -> Unit) {
    IconButton(onClick = { onSpeed(-1f) }) { Icon(Icons.Filled.Remove, contentDescription = "Rolagem mais lenta") }
    FilledIconButton(onClick = onToggle) {
        Icon(
            if (scrolling) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (scrolling) "Pausar rolagem" else "Iniciar rolagem",
        )
    }
    IconButton(onClick = { onSpeed(1f) }) { Icon(Icons.Filled.Add, contentDescription = "Rolagem mais rápida") }
    Text("Vel. ${speed.toInt()}", style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun SetlistBar(pos: SetlistPosition, onPrevious: () -> Unit, onNext: () -> Unit) {
    Column {
        HorizontalDivider()
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onPrevious, enabled = pos.hasPrevious) {
                Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = null)
                Text("Anterior")
            }
            Text(
                "${pos.name}  ·  ${pos.index + 1} de ${pos.total}",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = onNext, enabled = pos.hasNext) {
                Text("Próxima")
                Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = null)
            }
        }
    }
}

@Composable
private fun SongInfo(state: SongViewerUiState) {
    val song = state.song ?: return
    val parts = buildList {
        state.displayedKey?.let { key ->
            val original = song.originalKey
            add(if (state.transposeSteps != 0 && original != null) "Tom: $key (original $original)" else "Tom: $key")
        }
        if (song.capo > 0) add("Capotraste na ${song.capo}ª casa")
        song.tuning?.takeIf { it.isNotBlank() }?.let { add("Afinação: $it") }
    }
    if (parts.isNotEmpty()) {
        Text(
            parts.joinToString("   ·   "),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ViewerControls(
    state: SongViewerUiState,
    scrolling: Boolean,
    onToggleScroll: () -> Unit,
    onSpeed: (Float) -> Unit,
    onTranspose: (Int) -> Unit,
    onPickKey: () -> Unit,
    onCycleColumns: () -> Unit,
    onFontSize: (Float) -> Unit,
    onCycleAccidentals: () -> Unit,
) {
    Column {
        HorizontalDivider()
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text("Rolagem", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 4.dp))
            ScrollControls(state.scrollSpeed, scrolling, onToggleScroll, onSpeed)

            ControlDivider()

            Text("Tom", style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { onTranspose(-1) }) { Icon(Icons.Filled.Remove, contentDescription = "Diminuir meio tom") }
            TextButton(onClick = onPickKey) {
                val steps = state.transposeSteps
                Text(
                    (state.displayedKey ?: "") + when {
                        steps > 0 -> "  (+$steps)"
                        steps < 0 -> "  ($steps)"
                        else -> if (state.displayedKey == null) "Original" else ""
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
            IconButton(onClick = { onTranspose(1) }) { Icon(Icons.Filled.Add, contentDescription = "Aumentar meio tom") }

            ControlDivider()

            AssistChip(
                onClick = onCycleAccidentals,
                label = {
                    Text(
                        when (state.settings.accidentalPreference) {
                            AccidentalPreference.AUTO -> "♯/♭ automático"
                            AccidentalPreference.SHARPS -> "Sustenidos ♯"
                            AccidentalPreference.FLATS -> "Bemóis ♭"
                        }
                    )
                },
            )

            ControlDivider()

            IconButton(onClick = { onFontSize(-2f) }) { Icon(Icons.Filled.TextDecrease, contentDescription = "Diminuir fonte") }
            Text("${state.settings.sheetFontSize.toInt()}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(28.dp))
            IconButton(onClick = { onFontSize(2f) }) { Icon(Icons.Filled.TextIncrease, contentDescription = "Aumentar fonte") }

            ControlDivider()

            ColumnsButton(state.settings.sheetColumns, onCycleColumns)
        }
    }
}
