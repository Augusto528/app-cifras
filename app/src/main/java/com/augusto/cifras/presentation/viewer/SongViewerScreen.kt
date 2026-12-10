package com.augusto.cifras.presentation.viewer

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.AssistChip
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import com.augusto.cifras.presentation.setlists.AddToSetlistDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.augusto.cifras.appContainer
import com.augusto.cifras.domain.music.AccidentalPreference
import com.augusto.cifras.presentation.components.ChordSheet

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
    // Ao trocar de música no repertório, volta ao topo.
    val verticalScroll = remember(song?.id) { ScrollState(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            song?.title.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold,
                        )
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
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (song != null) {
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
                        IconButton(onClick = { onEdit(song.id) }) {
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
                    onTranspose = viewModel::transposeBy,
                    onResetTranspose = viewModel::resetTranspose,
                    onFontSize = viewModel::changeFontSize,
                    onCycleAccidentals = viewModel::cycleAccidentals,
                )
            }
        },
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.notFound || song == null -> Text("Esta música não existe mais.", Modifier.align(Alignment.Center))
                else -> Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(verticalScroll)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    SongInfo(state)
                    if (song.content.isEmpty) {
                        Text(
                            "Esta música ainda não tem cifra. Toque no lápis para escrever.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                    } else {
                        ChordSheet(
                            content = state.content,
                            fontSize = state.settings.sheetFontSize,
                            modifier = Modifier.padding(top = 16.dp, bottom = 48.dp),
                        )
                    }
                }
            }
        }
    }

    if (addingToSetlist) {
        AddToSetlistDialog(
            setlists = allSetlists,
            onDismiss = { addingToSetlist = false },
            onPick = { id -> viewModel.addToSetlist(id); addingToSetlist = false },
            onCreate = { name -> viewModel.createSetlistWith(name); addingToSetlist = false },
        )
    }
}

@Composable
private fun SetlistBar(pos: SetlistPosition, onPrevious: () -> Unit, onNext: () -> Unit) {
    Column {
        HorizontalDivider()
        Row(
            Modifier
                .fillMaxWidth()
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
    onTranspose: (Int) -> Unit,
    onResetTranspose: () -> Unit,
    onFontSize: (Float) -> Unit,
    onCycleAccidentals: () -> Unit,
) {
    Column {
        HorizontalDivider()
        BottomAppBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text("Tom", style = MaterialTheme.typography.labelLarge)
                IconButton(onClick = { onTranspose(-1) }) {
                    Icon(Icons.Filled.Remove, contentDescription = "Diminuir meio tom")
                }
                TextButton(onClick = onResetTranspose, enabled = state.transposeSteps != 0) {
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
                IconButton(onClick = { onTranspose(1) }) {
                    Icon(Icons.Filled.Add, contentDescription = "Aumentar meio tom")
                }

                VerticalDivider(Modifier.padding(horizontal = 12.dp, vertical = 12.dp))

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

                VerticalDivider(Modifier.padding(horizontal = 12.dp, vertical = 12.dp))

                IconButton(onClick = { onFontSize(-2f) }) {
                    Icon(Icons.Filled.TextDecrease, contentDescription = "Diminuir fonte")
                }
                Text(
                    "${state.settings.sheetFontSize.toInt()}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.width(28.dp),
                )
                IconButton(onClick = { onFontSize(2f) }) {
                    Icon(Icons.Filled.TextIncrease, contentDescription = "Aumentar fonte")
                }
            }
        }
    }
}
