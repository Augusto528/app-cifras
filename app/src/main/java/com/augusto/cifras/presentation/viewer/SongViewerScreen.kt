package com.augusto.cifras.presentation.viewer

import androidx.compose.runtime.key
import com.augusto.cifras.presentation.components.isPresenter
import com.augusto.cifras.presentation.components.isNarrow
import androidx.compose.material3.Button
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.derivedStateOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import com.augusto.cifras.domain.model.SectionFolding
import com.augusto.cifras.presentation.components.SheetFolding
import com.augusto.cifras.presentation.theme.AccentTheme
import com.augusto.cifras.presentation.components.ExportDialog
import com.augusto.cifras.presentation.components.rememberOnline
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Headphones
import com.augusto.cifras.presentation.setlists.DuplicateAddDialog
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.sp
import com.augusto.cifras.domain.model.InkStroke
import com.augusto.cifras.domain.music.formatDuration
import kotlinx.coroutines.launch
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
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.rotate
import com.augusto.cifras.presentation.chords.ChordDialog
import com.augusto.cifras.presentation.chords.ChordStrip
import com.augusto.cifras.presentation.components.ChordSheet
import com.augusto.cifras.presentation.setlists.AddToSetlistDialog
import com.augusto.cifras.presentation.components.StudyStatusDialog
import com.augusto.cifras.presentation.theme.StageTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongViewerScreen(
    songId: String?,
    setlistId: String?,
    startIndex: Int,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    scoreId: String? = null,
    folderId: String? = null,
) {
    val container = LocalContext.current.appContainer
    val viewModel: SongViewerViewModel = viewModel(
        key = "viewer-$songId-$scoreId-$setlistId-$folderId-$startIndex",
        factory = viewModelFactory {
            initializer {
                SongViewerViewModel(
                    initialSongId = songId,
                    setlistId = setlistId,
                    startIndex = startIndex,
                    songs = container.songRepository,
                    scores = container.scoreRepository,
                    initialScoreId = scoreId,
                    setlists = container.setlistRepository,
                    settingsRepository = container.settingsRepository,
                    folderId = folderId,
                    folders = container.folderRepository,
                )
            }
        },
    )
    DuplicateAddDialog(viewModel.adder)
    val presenter = isPresenter()
    val narrow = isNarrow()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val allSetlists by viewModel.allSetlists.collectAsStateWithLifecycle()
    val song = state.song

    var addingToSetlist by remember { mutableStateOf(false) }
    var showingVersions by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var linkingScore by remember { mutableStateOf(false) }
    var tuning by remember { mutableStateOf(false) }
    var pickingStatus by remember { mutableStateOf(false) }
    var showingHistory by remember { mutableStateOf(false) }
    var showingEvents by remember { mutableStateOf(false) }
    var syncDialog by remember { mutableStateOf(false) }
    var rehearsal by rememberSaveable { mutableStateOf(false) }
    var adjusting by remember { mutableStateOf(false) }
    // Página da partitura na tela, para o palco sincronizado.
    var scorePage by remember { mutableIntStateOf(0) }
    val online = rememberOnline()
    var openChord by rememberSaveable { mutableStateOf<String?>(null) }
    val collapsedBySong by viewModel.collapsed.collectAsStateWithLifecycle()
    var renamingSection by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val foldingFor: (SongViewerUiState) -> SheetFolding = { s ->
        val songId = s.song?.id.orEmpty()
        SheetFolding(
            collapsed = s.entryCollapsed ?: collapsedBySong[songId].orEmpty(),
            onToggle = { key -> viewModel.toggleSection(songId, key) },
            onRename = { key -> renamingSection = songId to key },
        )
    }
    renamingSection?.let { (songId, key) ->
        val current = state.song?.takeIf { it.id == songId }?.content?.sections?.getOrNull(key)?.label
        if (current != null) {
            SectionLabelDialog(
                initial = current,
                onDismiss = { renamingSection = null },
                onSave = { label -> viewModel.renameSection(key, label); renamingSection = null },
            )
        }
    }
    var pickingKey by rememberSaveable { mutableStateOf(false) }
    val keyPicker: @Composable () -> Unit = {
        if (pickingKey) {
            KeyPickerDialog(
                baseKey = state.baseKey,
                currentSteps = state.transposeSteps,
                preference = state.settings.accidentalPreference,
                onPick = { steps -> viewModel.setTranspose(steps); pickingKey = false },
                onDismiss = { pickingKey = false },
                setlistNote = if (state.setlistKey) "Vale só para o repertório \"${state.setlist?.name.orEmpty()}\"; a música não muda." else null,
                onUseSongKey = if (state.hasSetlistOverride) {
                    { viewModel.clearSetlistKey(); pickingKey = false }
                } else null,
            )
        }
    }
    var stageMode by rememberSaveable { mutableStateOf(false) }
    var scrolling by remember { mutableStateOf(false) }
    var metronomeOn by remember { mutableStateOf(false) }
    val beat = rememberMetronomeBeat(metronomeOn, song?.bpm, state.settings.metronomeSound)
    var inkTool by remember { mutableStateOf<InkTool?>(null) }
    var inkColor by remember { mutableStateOf(INK_COLORS.first()) }
    var dialog by remember { mutableStateOf<ViewerDialog?>(null) }
    // Direção da última troca de música (1 = próxima, -1 = anterior), para a animação.
    var turnDirection by remember { mutableIntStateOf(1) }
    val turnSong: (Int) -> Unit = { d ->
        val pos = state.setlist
        if (pos != null && ((d > 0 && pos.hasNext) || (d < 0 && pos.hasPrevious))) {
            turnDirection = d
            if (d > 0) viewModel.next() else viewModel.previous()
        }
    }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val fallbackPagePx = with(LocalDensity.current) { 600.dp.toPx() }

    // Ao trocar de música no repertório, volta ao topo e pausa a rolagem.
    // Cada música tem a sua rolagem. Durante a animação de troca as duas aparecem juntas; se
    // dividissem a mesma rolagem, a que sai podia deixar o limite errado e a nova ficava travada.
    val scrollStates = remember { HashMap<String?, ScrollState>() }
    val verticalScroll = remember(song?.id) { ScrollState(0).also { scrollStates[song?.id] = it } }
    val scrollFor: (SongViewerUiState) -> ScrollState = { s -> scrollStates[s.song?.id] ?: verticalScroll }
    LaunchedEffect(song?.id) { scrolling = false; metronomeOn = false }
    // Contagem de um compasso antes de a rolagem sair do começo; 0 = já está rolando.
    var countIn by remember { mutableIntStateOf(0) }
    val toggleScroll = {
        countIn = if (!scrolling && state.settings.countIn && verticalScroll.value <= 4 && verticalScroll.maxValue > 0) 1 else 0
        scrolling = !scrolling
    }
    LaunchedEffect(scrolling) {
        while (scrolling && countIn in 1..4) {
            delay(60_000L / (song?.bpm ?: 60))
            countIn = (countIn + 1) % 5
        }
        countIn = 0
    }
    LaunchedEffect(stageMode) { if (stageMode) inkTool = null }

    /**
     * Vira uma "página": rola quase uma tela para baixo (1) ou para cima (-1). No fim da música
     * (ou quando ela cabe inteira na tela), passa para a próxima do repertório; no começo, volta
     * para a anterior, como num livro.
     */
    val turnPage: (Int) -> Unit = { direction ->
        val atEnd = verticalScroll.value >= verticalScroll.maxValue - 4
        val atStart = verticalScroll.value <= 4
        val pos = state.setlist
        when {
            direction > 0 && atEnd ->
                if (pos?.hasNext == true) turnSong(1) else pageToast(context, "Fim da música")
            direction < 0 && atStart ->
                if (pos?.hasPrevious == true) turnSong(-1) else pageToast(context, "Início da música")
            else -> scope.launch {
                val page = verticalScroll.viewportSize.takeIf { it > 0 }?.toFloat() ?: fallbackPagePx
                verticalScroll.animateScrollBy(direction * page * state.settings.pedal.turnPercent / 100f)
            }
        }
    }
    // O que cada botão do pedal faz (configurável nas configurações).
    val pedalAction: (com.augusto.cifras.settings.PedalAction) -> Unit = { a ->
        when (a) {
            com.augusto.cifras.settings.PedalAction.NEXT_PAGE -> turnPage(1)
            com.augusto.cifras.settings.PedalAction.PREV_PAGE -> turnPage(-1)
            com.augusto.cifras.settings.PedalAction.NEXT_SONG -> turnSong(1)
            com.augusto.cifras.settings.PedalAction.PREV_SONG -> turnSong(-1)
            com.augusto.cifras.settings.PedalAction.TOGGLE_SCROLL -> toggleScroll()
            com.augusto.cifras.settings.PedalAction.TOGGLE_LINKED -> viewModel.toggleLinked()
            com.augusto.cifras.settings.PedalAction.NONE -> {}
        }
    }
    val dialogs: @Composable () -> Unit = {
        val current = song
        when (dialog) {
            ViewerDialog.CAPO -> if (current != null) CapoDialog(
                current = state.playCapo,
                writtenCapo = current.capo,
                realKey = state.displayedKey,
                shapeKeyFor = { n ->
                    com.augusto.cifras.domain.music.Transposer.transposeKey(state.displayedKey, -n, state.settings.accidentalPreference)
                },
                onPick = { viewModel.setPlayCapo(it); dialog = null },
                onDismiss = { dialog = null },
                setlistNote = if (state.setlistKey) "Vale só para o repertório \"${state.setlist?.name.orEmpty()}\"." else null,
            )
            ViewerDialog.BPM -> BpmDialog(current?.bpm, onSave = { viewModel.setBpm(it); dialog = null }, onDismiss = { dialog = null })
            ViewerDialog.DURATION -> DurationDialog(
                current?.durationSeconds,
                onSave = { viewModel.setDuration(it); dialog = null },
                onDismiss = { dialog = null },
            )
            null -> {}
        }
    }

    // Palco sincronizado: este aparelho conduz e publica o que está na tela.
    val sync = container.stageSync
    val syncRole by sync.role.collectAsStateWithLifecycle()
    LaunchedEffect(syncRole, state.song?.id, state.content, state.displayedKey, state.playCapo, state.score?.id, scorePage, state.setlist) {
        if (syncRole != com.augusto.cifras.data.sync.SyncRole.LEADING) return@LaunchedEffect
        val position = state.setlist?.let { "${it.index + 1}/${it.total} · ${it.name}" }
        val score = state.score
        if (score != null) {
            sync.publish(com.augusto.cifras.data.sync.StageMessage(scoreTitle = score.title, artist = score.artist, page = scorePage, position = position))
            return@LaunchedEffect
        }
        val current = song ?: return@LaunchedEffect
        val scroll = verticalScroll
        snapshotFlow { if (scroll.maxValue > 0) scroll.value.toFloat() / scroll.maxValue else 0f }
            .map { (it * 400).toInt() / 400f }
            .distinctUntilChanged()
            .collect { fraction ->
                sync.publish(
                    com.augusto.cifras.data.sync.StageMessage(
                        title = current.title,
                        artist = current.artist,
                        key = state.displayedKey,
                        info = if (state.playCapo > 0) "Capo ${state.playCapo}ª" else null,
                        content = state.content,
                        scroll = fraction,
                        position = position,
                    )
                )
            }
    }

    AutoScrollEffect(
        scrollState = verticalScroll,
        running = scrolling && countIn == 0 && song != null,
        speedLevel = state.scrollSpeed,
        onReachedEnd = { scrolling = false },
        durationSeconds = song?.durationSeconds,
    )
    KeepScreenOn(enabled = stageMode || scrolling || state.score != null)
    ImmersiveMode(enabled = stageMode)
    BackHandler(enabled = stageMode) { stageMode = false }

    // Partitura em PDF (aberta sozinha ou como item do repertório).
    state.score?.let { score ->
        AccentTheme(state.settings.scoreAccentColor) { ScoreViewer(
            score = score,
            file = container.scoreRepository.fileOf(score),
            setlist = state.setlist,
            stage = stageMode,
            onStageChange = { stageMode = it },
            onBack = onBack,
            onTurnItem = turnSong,
            arrivedFrom = turnDirection,
            onInk = viewModel::setScoreInk,
            pedal = state.settings.pedal,
            onPageChange = viewModel::setScorePage,
            onCropChange = viewModel::setScoreCrop,
            onOrderChange = viewModel::setScoreOrder,
            onMarkersChange = viewModel::setScoreMarkers,
            night = state.settings.pdfNight,
            stageBlack = state.settings.stageBlack,
            onNightChange = viewModel::setPdfNight,
            onSwitchLinked = if (state.hasLinked) viewModel::toggleLinked else null,
            onPageShown = { scorePage = it },
        ) }
        return
    }

    val adjustments: @Composable () -> Unit = {
        if (adjusting && song != null) {
            AdjustmentsSheet(
                state = state,
                onDismiss = { adjusting = false },
                pickKey = { adjusting = false; pickingKey = true },
                pickCapo = { adjusting = false; dialog = ViewerDialog.CAPO },
                cycleAccidentals = viewModel::cycleAccidentals,
                fontSize = viewModel::changeFontSize,
                cycleColumns = viewModel::cycleColumns,
                editBpm = { adjusting = false; dialog = ViewerDialog.BPM },
                editDuration = { adjusting = false; dialog = ViewerDialog.DURATION },
                toggleLyrics = viewModel::toggleLyricsOnly,
                toggleDegrees = viewModel::toggleDegrees,
                transpose = viewModel::transposeBy,
                speed = viewModel::changeScrollSpeed,
                metronomeOn = metronomeOn,
                toggleMetronome = if (stageMode && song.bpm != null) ({ metronomeOn = !metronomeOn }) else null,
            )
        }
    }

    if (stageMode && song != null) {
        StageTheme(state.settings) {
            StageMode(
                state = state,
                scrollState = verticalScroll,
                scrollFor = scrollFor,
                scrolling = scrolling,
                onToggleScroll = toggleScroll,
                countIn = countIn,
                onSpeed = viewModel::changeScrollSpeed,
                onPrevious = { turnSong(-1) },
                onNext = { turnSong(1) },
                onExit = { stageMode = false },
                onChordClick = { openChord = it },
                onToggleChords = viewModel::toggleChordStrip,
                onPickKey = { pickingKey = true },
                onAdjust = { adjusting = true },
                onTurnPage = turnPage,
                onPedal = pedalAction,
                metronomeOn = metronomeOn,
                beat = beat,
                turnDirection = turnDirection,
                folding = foldingFor,
                onSwitchLinked = if (state.hasLinked) viewModel::toggleLinked else null,
            )
            keyPicker()
            dialogs()
            adjustments()
            // No palco, o diagrama segue o instrumento escolhido fora dele, sem troca.
            openChord?.let { symbol ->
                ChordDialog(symbol, state.settings.chordInstrument, onInstrumentChange = null, onDismiss = { openChord = null })
            }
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
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
                actions = {
                    if (song != null) {
                        val listenUrl = song.listenUrl
                        val listen = { scrolling = false; listenUrl?.let { openListenUrl(context, it) }; Unit }
                        // No celular, só palco e editar ficam na barra; o resto vai para o menu.
                        // "Ouvir" só aparece com link salvo e com internet.
                        if (listenUrl != null && online && !narrow) {
                            TextButton(onClick = listen) {
                                Icon(Icons.Filled.Headphones, contentDescription = null)
                                Text("Ouvir", modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                        if (state.hasLinked && !narrow) {
                            TextButton(onClick = viewModel::toggleLinked) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                                Text("Partitura", modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                        if (presenter && syncRole == com.augusto.cifras.data.sync.SyncRole.LEADING) {
                            IconButton(onClick = { syncDialog = true }) {
                                Icon(Icons.Filled.Wifi, contentDescription = "Conduzindo o palco sincronizado", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (presenter && narrow) {
                            IconButton(onClick = { stageMode = true }) { Icon(Icons.Filled.Fullscreen, contentDescription = "Modo palco") }
                        } else if (presenter) TextButton(onClick = { stageMode = true }) {
                            Icon(Icons.Filled.Fullscreen, contentDescription = null)
                            Text("Modo palco", modifier = Modifier.padding(start = 4.dp))
                        }
                        if (!narrow) IconButton(onClick = viewModel::toggleFavorite) {
                            Icon(
                                if (song.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = if (song.isFavorite) "Remover dos favoritos" else "Adicionar aos favoritos",
                                tint = if (song.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (!narrow) IconButton(onClick = { addingToSetlist = true }) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Adicionar a um repertório")
                        }
                        IconButton(onClick = { scrolling = false; onEdit(song.id) }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar cifra")
                        }
                        Box {
                            IconButton(onClick = { moreMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções") }
                            DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                                MenuGroup("Tocar", first = true)
                                if (narrow && state.hasLinked) DropdownMenuItem(
                                    text = { Text("Ver a partitura") },
                                    leadingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                                    onClick = { moreMenu = false; viewModel.toggleLinked() },
                                )
                                if (narrow && listenUrl != null && online) DropdownMenuItem(
                                    text = { Text("Ouvir") },
                                    leadingIcon = { Icon(Icons.Filled.Headphones, contentDescription = null) },
                                    onClick = { moreMenu = false; listen() },
                                )
                                if (presenter) DropdownMenuItem(
                                    text = { Text("Palco sincronizado (Wi-Fi)") },
                                    leadingIcon = { Icon(Icons.Filled.Wifi, contentDescription = null) },
                                    onClick = { moreMenu = false; syncDialog = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Afinador") },
                                    leadingIcon = { Icon(Icons.Filled.GraphicEq, contentDescription = null) },
                                    onClick = { moreMenu = false; scrolling = false; tuning = true },
                                )
                                MenuGroup("Organizar")
                                if (narrow) DropdownMenuItem(
                                    text = { Text("Adicionar a um repertório") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                                    onClick = { moreMenu = false; addingToSetlist = true },
                                )
                                if (narrow) DropdownMenuItem(
                                    text = { Text(if (song.isFavorite) "Remover dos favoritos" else "Adicionar aos favoritos") },
                                    leadingIcon = { Icon(if (song.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = null) },
                                    onClick = { moreMenu = false; viewModel.toggleFavorite() },
                                )
                                DropdownMenuItem(
                                    text = { Text(song.studyStatus?.let { "Situação: ${it.label}" } ?: "Situação") },
                                    leadingIcon = { Icon(Icons.Filled.School, contentDescription = null) },
                                    onClick = { moreMenu = false; pickingStatus = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (state.versions.size > 1) "Versões (${state.versions.size})" else "Versões") },
                                    leadingIcon = { Icon(Icons.Filled.Layers, contentDescription = null) },
                                    onClick = { moreMenu = false; showingVersions = true },
                                )
                                if (state.setlistKey) DropdownMenuItem(
                                    text = { Text(if (state.entryNote == null) "Nota neste repertório" else "Editar a nota do repertório") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.StickyNote2, contentDescription = null) },
                                    onClick = { moreMenu = false; editingNote = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (song.scoreId != null) "Partitura ligada" else "Ligar a uma partitura") },
                                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                                    onClick = { moreMenu = false; linkingScore = true },
                                )
                                MenuGroup("Histórico")
                                DropdownMenuItem(
                                    text = { Text("Edições anteriores") },
                                    leadingIcon = { Icon(Icons.Filled.History, contentDescription = null) },
                                    onClick = { moreMenu = false; showingHistory = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Em quais eventos foi tocada") },
                                    leadingIcon = { Icon(Icons.Filled.Event, contentDescription = null) },
                                    onClick = { moreMenu = false; showingEvents = true },
                                )
                                MenuGroup("Exportar")
                                DropdownMenuItem(
                                    text = { Text("Exportar PDF") },
                                    leadingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                                    onClick = { moreMenu = false; scrolling = false; exporting = true },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (song != null) Column {
                // Uma gravação é da música aberta: ao trocar de música, o painel recomeça.
                if (rehearsal) key(song.id) {
                    RehearsalPanel(song.id, song.audioUri, onAudioChange = viewModel::setAudio, onClose = { rehearsal = false })
                }
                state.setlist?.let { pos ->
                    SetlistBar(pos, onPrevious = { turnSong(-1) }, onNext = { turnSong(1) })
                }
                ViewerControls(
                    state = state,
                    scrolling = scrolling,
                    metronomeOn = metronomeOn,
                    beat = beat,
                    inking = inkTool != null,
                    actions = ViewerActions(
                        toggleScroll = toggleScroll,
                        speed = viewModel::changeScrollSpeed,
                        editDuration = { dialog = ViewerDialog.DURATION },
                        transpose = viewModel::transposeBy,
                        pickKey = { pickingKey = true },
                        pickCapo = { dialog = ViewerDialog.CAPO },
                        cycleAccidentals = viewModel::cycleAccidentals,
                        fontSize = viewModel::changeFontSize,
                        cycleColumns = viewModel::cycleColumns,
                        editBpm = { dialog = ViewerDialog.BPM },
                        toggleMetronome = {
                            if (song.bpm == null) dialog = ViewerDialog.BPM else metronomeOn = !metronomeOn
                        },
                        toggleInk = { inkTool = if (inkTool == null) InkTool.PEN else null },
                        toggleRehearsal = { rehearsal = !rehearsal },
                        openAdjustments = { adjusting = true },
                    ),
                    rehearsing = rehearsal,
                )
            }
        },
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .pedalKeys(state.settings.pedal) { a -> pedalAction(a) }
                .swipeToTurnSong(enabled = state.setlist != null && inkTool == null, onTurn = turnSong)
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.notFound || song == null -> Text("Esta música não existe mais.", Modifier.align(Alignment.Center))
                else -> Column(Modifier.fillMaxSize()) {
                    if (!state.settings.lyricsOnly) ChordStrip(
                        state.chords,
                        expanded = state.settings.showChordStrip,
                        onToggle = viewModel::toggleChordStrip,
                        onChordClick = { openChord = it },
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (inkTool != null) {
                        InkToolbar(
                            tool = inkTool!!,
                            color = inkColor,
                            onTool = { inkTool = it },
                            onColor = { inkColor = it; if (inkTool == InkTool.ERASER) inkTool = InkTool.PEN },
                            onUndo = {
                                val cols = state.settings.sheetColumns
                                val strokes = song.ink.strokes(cols)
                                if (strokes.isNotEmpty()) viewModel.setInk(song.ink.with(cols, strokes.dropLast(1)))
                            },
                            onClear = { viewModel.setInk(song.ink.with(state.settings.sheetColumns, emptyList())) },
                            onDone = { inkTool = null },
                        )
                    }
                    Box(Modifier.fillMaxSize()) {
                        SongTurnAnimation(state, turnDirection) { s -> SheetArea(
                            s,
                            scrollFor(s),
                            Modifier.padding(horizontal = if (narrow) 16.dp else 24.dp, vertical = 16.dp),
                            onChordClick = { openChord = it },
                            folding = foldingFor,
                            inkTool = inkTool,
                            inkColor = inkColor,
                            onInkChange = { strokes -> viewModel.setInk(song.ink.with(state.settings.sheetColumns, strokes)) },
                        ) }
                        ReadingBand(visible = scrolling, fontSize = state.settings.sheetFontSize)
                        if (presenter && scrollFor(state).maxValue > 0) TurnMarker(state.settings.pedal.turnPercent / 100f)
                        CountIn(countIn, Modifier.align(Alignment.Center))
                    }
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
    dialogs()

    if (showingVersions && song != null) {
        VersionsDialog(
            versions = state.versions,
            current = song,
            inSetlist = state.setlistKey,
            onOpen = { id -> viewModel.openVersion(id); showingVersions = false },
            onCreate = { name -> viewModel.createVersion(name); showingVersions = false },
            onRename = viewModel::renameVersion,
            onMakeMain = viewModel::makeMainVersion,
            onDismiss = { showingVersions = false },
        )
    }
    if (editingNote) {
        EntryNoteDialog(
            current = state.entryNote,
            onSave = { viewModel.setEntryNote(it); editingNote = false },
            onDismiss = { editingNote = false },
        )
    }
    if (exporting && song != null) {
        ExportDialog(
            title = song.title,
            onDismiss = { exporting = false },
            build = { mode -> viewModel.exportSong(mode) },
        )
    }

    if (linkingScore && song != null) {
        LinkScoreDialog(
            current = song.scoreId,
            onPick = { viewModel.setLinkedScore(it); linkingScore = false },
            onDismiss = { linkingScore = false },
        )
    }
    if (tuning) com.augusto.cifras.presentation.chords.TunerDialog(onDismiss = { tuning = false })
    if (pickingStatus && song != null) {
        StudyStatusDialog(song.studyStatus, onPick = { viewModel.setStudyStatus(it); pickingStatus = false }, onDismiss = { pickingStatus = false })
    }
    if (showingHistory && song != null) {
        HistoryDialog(song, onRestore = { id -> viewModel.restoreHistory(id); showingHistory = false }, onDismiss = { showingHistory = false })
    }
    if (showingEvents && song != null) {
        EventsDialog(song, onDismiss = { showingEvents = false })
    }
    if (syncDialog) {
        com.augusto.cifras.presentation.sync.StageSyncDialog(onFollow = null, onDismiss = { syncDialog = false })
    }
    adjustments()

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
    folding: ((SongViewerUiState) -> SheetFolding)? = null,
    inkTool: InkTool? = null,
    inkColor: Color = Color.Red,
    onInkChange: (List<InkStroke>) -> Unit = {},
) {
    val song = state.song ?: return
    val columns = state.settings.sheetColumns
    val emPx = with(LocalDensity.current) { state.settings.sheetFontSize.sp.toPx() }
    val fold = folding?.invoke(state)
    val collapsed = fold?.collapsed.orEmpty()
    // Com partes recolhidas o texto muda de lugar; as anotações à mão voltam ao abrir tudo.
    val lyricsOnly = state.settings.lyricsOnly
    // No celular a linha comprida continua embaixo. As anotações à mão dependem do lugar das linhas:
    // no apresentador, uma música anotada fica como no tablet; no editor, elas só não aparecem.
    val strokes = song.ink.strokes(columns)
    val wrap = isNarrow() && columns == 1 && inkTool == null && (!isPresenter() || strokes.isEmpty())
    // Só letra: as anotações à mão ficariam fora do lugar, então somem enquanto isso.
    val ink = if (collapsed.isEmpty() && !lyricsOnly && !wrap) Modifier.inkLayer(strokes, emPx, inkTool, inkColor, onInkChange) else Modifier
    val sheet = remember(state.content, collapsed, lyricsOnly) {
        val keyed = SectionFolding.keyed(state.content)
        SectionFolding.fold(if (lyricsOnly) com.augusto.cifras.domain.export.ExportLayout.lyricsContent(keyed) else keyed, collapsed)
    }
    // Com a S Pen encostada no modo de anotação, a rolagem fica parada para a caneta escrever.
    var penDown by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .then(if (inkTool != null) Modifier.holdScrollForPen { penDown = it } else Modifier)
            .verticalScroll(scrollState, enabled = !penDown)
            // Em uma coluna, a cifra inteira rola para o lado; em várias, cada coluna rola sozinha.
            .then(if (columns == 1 && !wrap) Modifier.horizontalScroll(rememberScrollState(), enabled = !penDown) else Modifier)
            .then(contentPadding)
    ) {
        if (showInfo) SongInfo(state)
        state.entryNote?.let { EntryNoteBanner(it, Modifier.padding(top = 8.dp)) }
        if (song.content.isEmpty) {
            Text(
                "Esta música ainda não tem cifra. Toque no lápis para escrever.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        } else if (columns == 1) {
            ChordSheet(
                content = sheet,
                fontSize = state.settings.sheetFontSize,
                onChordClick = onChordClick,
                folding = fold,
                wrap = wrap,
                // Espaço no fim para a última linha poder subir até o meio da tela.
                modifier = Modifier.padding(top = 16.dp, bottom = if (state.next != null) 48.dp else 320.dp).then(ink),
            )
            state.next?.let { NextUp(it, Modifier.padding(bottom = 320.dp)) }
        } else {
            // Colunas de altura parecida, lidas da esquerda para a direita.
            // Sem tablaturas: elas ocupam mais da metade da largura e só aparecem em uma coluna.
            val parts = remember(sheet, columns) {
                SheetColumns.split(SheetColumns.withoutTabs(sheet), columns)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = if (state.next != null) 48.dp else 120.dp).then(ink),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                repeat(columns) { i ->
                    Box(Modifier.weight(1f).horizontalScroll(rememberScrollState(), enabled = !penDown)) {
                        parts.getOrNull(i)?.let { part ->
                            ChordSheet(content = part, fontSize = state.settings.sheetFontSize, onChordClick = onChordClick, folding = fold)
                        }
                    }
                }
            }
            state.next?.let { NextUp(it, Modifier.padding(bottom = 120.dp)) }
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
    scrollFor: (SongViewerUiState) -> ScrollState,
    scrolling: Boolean,
    onToggleScroll: () -> Unit,
    onSpeed: (Float) -> Unit,
    countIn: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onExit: () -> Unit,
    onChordClick: (String) -> Unit,
    onToggleChords: () -> Unit,
    onPickKey: () -> Unit,
    onAdjust: () -> Unit,
    onTurnPage: (Int) -> Unit,
    onPedal: (com.augusto.cifras.settings.PedalAction) -> Unit,
    metronomeOn: Boolean,
    beat: Int,
    turnDirection: Int,
    folding: (SongViewerUiState) -> SheetFolding,
    onSwitchLinked: (() -> Unit)? = null,
) {
    val song = state.song ?: return
    val narrow = isNarrow()
    val side = if (narrow) 16.dp else 40.dp
    val stageStartedAt = remember { System.currentTimeMillis() }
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
            .pedalKeys(state.settings.pedal, onPedal)
            .swipeToTurnSong(enabled = state.setlist != null) { d -> touch(); if (d > 0) onNext() else onPrevious() }
            .reliableTap { pos, width ->
                // Laterais viram a página (como um livro); o meio mostra ou esconde os controles.
                val edge = width * 0.2f
                when {
                    pos.x < edge -> onTurnPage(-1)
                    pos.x > width - edge -> onTurnPage(1)
                    controlsVisible -> controlsVisible = false
                    else -> touch()
                }
            }
    ) {
        // Barra fina no topo: quanto da música já passou.
        val progress by remember(scrollState) {
            derivedStateOf { if (scrollState.maxValue > 0) scrollState.value.toFloat() / scrollState.maxValue else 0f }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(3.dp).align(Alignment.TopCenter),
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
        Column(Modifier.fillMaxSize()) {
            // Cabeçalho fixo: nome centralizado e tom no canto direito, sempre visíveis.
            Box(Modifier.fillMaxWidth().padding(start = side, end = if (narrow) 16.dp else 24.dp, top = 16.dp)) {
                Column(
                    if (narrow) Modifier.fillMaxWidth().padding(start = 36.dp, end = 100.dp) else Modifier.align(Alignment.Center).padding(horizontal = 140.dp),
                    horizontalAlignment = if (narrow) Alignment.Start else Alignment.CenterHorizontally,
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
                    if (song.notes.isNotBlank()) {
                        Text(
                            song.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                    state.entryNote?.let { note ->
                        Text(
                            note,
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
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
                    if (state.playCapo > 0) {
                        Text(
                            "Capo ${state.playCapo}ª" + (state.shapeKey?.takeUnless { narrow }?.let { " · formas de $it" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StageClock(stageStartedAt, Modifier.padding(top = 2.dp))
                    if (metronomeOn) {
                        // Pulso discreto do metrônomo: acende a cada batida.
                        val on = beat % 2 == 1
                        Box(
                            Modifier
                                .padding(top = 6.dp)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    if (on) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }
            }
            if (!state.settings.lyricsOnly) ChordStrip(
                state.chords,
                expanded = state.settings.showChordStrip,
                onToggle = onToggleChords,
                onChordClick = onChordClick,
                modifier = Modifier.padding(top = 8.dp),
                startPadding = side,
                showToggle = false,
            )
            Box(Modifier.fillMaxSize()) {
                SongTurnAnimation(state, turnDirection) { s ->
                    SheetArea(s, scrollFor(s), Modifier.padding(horizontal = side, vertical = 12.dp), showInfo = false, folding = folding)
                }
                ReadingBand(visible = scrolling, fontSize = state.settings.sheetFontSize)
                if (scrollFor(state).maxValue > 0) TurnMarker(state.settings.pedal.turnPercent / 100f)
                CountIn(countIn, Modifier.align(Alignment.Center))
            }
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
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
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
                    ScrollControls(state.scrollSpeed.takeUnless { narrow }, scrolling, onToggle = { touch(); onToggleScroll() }, onSpeed = { touch(); onSpeed(it) })
                    StageDivider()
                    TextButton(onClick = { touch(); onPickKey() }) {
                        Text(state.displayedKey ?: "Tom", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    onSwitchLinked?.let { switch ->
                        TextButton(onClick = { touch(); switch() }) { Text("Partitura") }
                    }
                    StageDivider()
                    TextButton(onClick = { touch(); onAdjust() }) {
                        Icon(Icons.Filled.Tune, contentDescription = null)
                        Text("Ajustes", modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
    }
    }
}

/** Número grande da contagem antes da rolagem. */
@Composable
private fun CountIn(count: Int, modifier: Modifier) {
    if (count == 0) return
    Surface(modifier.size(140.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
        Box(contentAlignment = Alignment.Center) { Text("$count", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold) }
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

/** Iniciar ou pausar a rolagem e ajustar a velocidade (sem ela no celular, onde fica nos Ajustes). */
@Composable
private fun ScrollControls(speed: Float?, scrolling: Boolean, onToggle: () -> Unit, onSpeed: (Float) -> Unit) {
    if (speed != null) IconButton(onClick = { onSpeed(-1f) }) { Icon(Icons.Filled.Remove, contentDescription = "Rolagem mais lenta") }
    FilledIconButton(onClick = onToggle) {
        Icon(
            if (scrolling) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (scrolling) "Pausar rolagem" else "Iniciar rolagem",
        )
    }
    if (speed == null) return
    IconButton(onClick = { onSpeed(1f) }) { Icon(Icons.Filled.Add, contentDescription = "Rolagem mais rápida") }
    Text("Vel. ${speed.toInt()}", style = MaterialTheme.typography.labelLarge)
}

@Composable
internal fun SetlistBar(pos: SetlistPosition, onPrevious: () -> Unit, onNext: () -> Unit) {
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
        if (state.playCapo > 0) add("Capo ${state.playCapo}ª" + (state.shapeKey?.let { " (formas de $it)" } ?: ""))
        if (state.hasSetlistOverride) add("tom deste repertório")
        song.tuning?.takeIf { it.isNotBlank() }?.let { add("Afinação: $it") }
    }
    if (song.notes.isNotBlank()) {
        Text(
            song.notes,
            style = MaterialTheme.typography.bodyLarge,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 4.dp),
        )
    }
    if (parts.isNotEmpty()) {
        Text(
            parts.joinToString("   ·   "),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Ações da barra de controles da cifra (fora do modo palco). */
class ViewerActions(
    val toggleScroll: () -> Unit,
    val speed: (Float) -> Unit,
    val editDuration: () -> Unit,
    val transpose: (Int) -> Unit,
    val pickKey: () -> Unit,
    val pickCapo: () -> Unit,
    val cycleAccidentals: () -> Unit,
    val fontSize: (Float) -> Unit,
    val cycleColumns: () -> Unit,
    val editBpm: () -> Unit,
    val toggleMetronome: () -> Unit,
    val toggleInk: () -> Unit,
    val toggleRehearsal: () -> Unit = {},
    val openAdjustments: () -> Unit = {},
)

/**
 * Barra de baixo enxuta: rolagem, tom, metrônomo, anotação, ensaio e "Ajustes", que junta o resto
 * (capo, sustenidos, fonte, colunas, andamento, só letra). Segurar um botão mostra o que ele faz.
 */
@Composable
private fun ViewerControls(
    state: SongViewerUiState,
    scrolling: Boolean,
    metronomeOn: Boolean,
    beat: Int,
    inking: Boolean,
    actions: ViewerActions,
    rehearsing: Boolean = false,
) {
    val song = state.song ?: return
    val presenter = isPresenter()
    Column {
        HorizontalDivider()
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (presenter) {
            // Rolagem
            BarButton(if (scrolling) "Pausar rolagem" else "Iniciar rolagem", actions.toggleScroll, highlighted = true) {
                Icon(if (scrolling) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
            }
            BarButton("Rolagem mais lenta", { actions.speed(-1f) }, enabled = song.durationSeconds == null) {
                Icon(Icons.Filled.Remove, contentDescription = null)
            }
            BarButton(
                if (song.durationSeconds != null) "Duração da música (a rolagem se ajusta a ela)" else "Velocidade; toque para usar a duração da música",
                actions.editDuration,
            ) {
                BarValue(song.durationSeconds?.let { "⏱ " + formatDuration(it) } ?: "${state.scrollSpeed.toInt()}")
            }
            BarButton("Rolagem mais rápida", { actions.speed(1f) }, enabled = song.durationSeconds == null) {
                Icon(Icons.Filled.Add, contentDescription = null)
            }

            ControlDivider(6.dp)
            }

            // Tom
            BarButton("Meio tom abaixo", { actions.transpose(-1) }) { Icon(Icons.Filled.Remove, contentDescription = null) }
            BarButton("Escolher o tom", actions.pickKey) {
                val steps = state.transposeSteps
                BarValue(
                    (state.displayedKey ?: "Tom") + (if (steps != 0) " (${if (steps > 0) "+" else ""}$steps)" else "") +
                        (if (state.playCapo > 0) " · capo ${state.playCapo}" else "")
                )
            }
            BarButton("Meio tom acima", { actions.transpose(1) }) { Icon(Icons.Filled.Add, contentDescription = null) }

            ControlDivider(6.dp)

            if (presenter) {
            BarButton(
                if (metronomeOn) "Parar metrônomo" else "Ligar metrônomo",
                actions.toggleMetronome,
                highlighted = metronomeOn && beat % 2 == 1,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (metronomeOn) Icons.Filled.TimerOff else Icons.Filled.Timer, contentDescription = null)
                    BarValue(" ${song.bpm ?: "–"}")
                }
            }
            BarButton("Anotar com a S Pen", actions.toggleInk, highlighted = inking) {
                Icon(Icons.Filled.Draw, contentDescription = null)
            }
            BarButton("Ensaio: áudio da música e gravações", actions.toggleRehearsal, highlighted = rehearsing) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Mic, contentDescription = null)
                    BarValue(" Ensaio")
                }
            }

            ControlDivider(6.dp)
            }

            BarButton("Ajustes: capo, fonte, colunas, andamento, só letra", actions.openAdjustments) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Tune, contentDescription = null)
                    BarValue(" Ajustes")
                }
            }
        }
    }
}

/** Faixa de leitura: com a rolagem ligada, marca a altura da tela onde se lê a linha atual. */
@Composable
private fun ReadingBand(visible: Boolean, fontSize: Float) {
    if (!visible) return
    val bandHeight = with(LocalDensity.current) { (fontSize * 2.6f).sp.toDp() }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset(y = maxHeight * 0.3f)
                .fillMaxWidth()
                .height(bandHeight)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
        )
    }
}

/**
 * Triângulos pequenos nas duas bordas apontando a linha que vai para o topo ao virar a página
 * (pedal ou toque nas laterais), para saber até onde dá para ler antes de virar.
 */
@Composable
internal fun TurnMarker(fraction: Float) {
    val color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val y = size.height * fraction
        val h = 7.dp.toPx()
        val w = 9.dp.toPx()
        listOf(0f to w, size.width to size.width - w).forEach { (edge, tip) ->
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(edge, y - h)
                    lineTo(tip, y)
                    lineTo(edge, y + h)
                    close()
                },
                color,
            )
        }
    }
}

/** Título de um grupo do menu "Mais opções". */
@Composable
private fun MenuGroup(title: String, first: Boolean = false) {
    if (!first) HorizontalDivider()
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
    )
}

private enum class ViewerDialog { CAPO, BPM, DURATION }

/** Cores da caneta: vermelho, azul, verde e o amarelo do marca-texto. */
internal val INK_COLORS = listOf(Color(0xFFD32F2F), Color(0xFF1E6FD9), Color(0xFF2E8B57))
internal val HIGHLIGHTER_COLOR = Color(0xFFFFD54F)


/** Ferramentas de anotação com a S Pen (o dedo continua rolando a cifra). */
@Composable
internal fun InkToolbar(
    tool: InkTool,
    color: Color,
    onTool: (InkTool) -> Unit,
    onColor: (Color) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
    clearHint: String = "Apagar tudo desta música",
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Escreva com a S Pen",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp),
        )
        INK_COLORS.forEach { c ->
            val selected = tool == InkTool.PEN && c == color
            Box(
                Modifier
                    .padding(4.dp)
                    .size(if (selected) 30.dp else 24.dp)
                    .clip(CircleShape)
                    .background(c)
                    .clickable { onColor(c); onTool(InkTool.PEN) }
                    .semantics { contentDescription = "Caneta" }
            )
        }
        BarButton("Marca-texto", { onTool(InkTool.HIGHLIGHTER); onColor(HIGHLIGHTER_COLOR) }, highlighted = tool == InkTool.HIGHLIGHTER) {
            Icon(Icons.Filled.Highlight, contentDescription = null)
        }
        BarButton("Borracha (ou o botão da S Pen)", { onTool(InkTool.ERASER) }, highlighted = tool == InkTool.ERASER) {
            Icon(Icons.Filled.CleaningServices, contentDescription = null)
        }
        BarButton("Desfazer o último traço", onUndo) { Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null) }
        BarButton(clearHint, onClear) { Icon(Icons.Filled.DeleteSweep, contentDescription = null) }
        BarButton("Concluir", onDone) { Icon(Icons.Filled.Check, contentDescription = null) }
    }
}

/**
 * Toque simples que funciona mesmo com a rolagem automática ligada. O detector padrão ignora
 * o toque quando a área está rolando (a rolagem "segura" o dedo para parar), e era isso que
 * impedia as laterais do modo palco de virar a página. Aqui o toque é observado antes da
 * rolagem; só não conta se um botão por cima já tiver usado o toque.
 */
/**
 * Vê a S Pen antes da rolagem e marca o toque como usado, para a rolagem não andar com a caneta.
 * A camada de anotação, mais abaixo, continua recebendo os pontos.
 */
private fun Modifier.holdScrollForPen(onPen: (Boolean) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.type != PointerType.Stylus && down.type != PointerType.Eraser) return@awaitEachGesture
        onPen(true)
        try {
            down.consume()
            while (true) {
                val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) break
                c.consume()
            }
        } finally {
            onPen(false)
        }
    }
}

@Composable
internal fun Modifier.reliableTap(onTap: (Offset, Float) -> Unit): Modifier {
    // O gesto fica vivo entre trocas de música; sem isto ele usava a rolagem da primeira música.
    val tap by rememberUpdatedState(onTap)
    return reliableTapWith { pos, width -> tap(pos, width) }
}

private fun Modifier.reliableTapWith(onTap: (Offset, Float) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.type == PointerType.Stylus || down.type == PointerType.Eraser) return@awaitEachGesture
        var moved = false
        var up: PointerInputChange? = null
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            val c = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
            if (!c.pressed) { up = c; break }
        }
        val change = up ?: return@awaitEachGesture
        if (!moved && !change.isConsumed && change.uptimeMillis - down.uptimeMillis < 500) {
            onTap(down.position, size.width.toFloat())
        }
    }
}

private var lastToast: android.widget.Toast? = null

/** Aviso curto ao virar a página no começo ou no fim de uma música fora de repertório. */
internal fun pageToast(context: android.content.Context, text: String) {
    lastToast?.cancel()
    lastToast = android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).also { it.show() }
}

/** Renomear a etiqueta de uma parte (Refrão, Parte 1...). */
@Composable
private fun SectionLabelDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nome da parte") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(40) },
                singleLine = true,
                supportingText = { Text("Aparece na etiqueta. Toque nela para recolher a parte.") },
            )
        },
        confirmButton = { Button(onClick = { onSave(text) }, enabled = text.isNotBlank()) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
