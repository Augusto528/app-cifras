package com.augusto.cifras.presentation.library

import androidx.compose.foundation.BorderStroke
import com.augusto.cifras.presentation.components.CardShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * Seleção de várias cifras e partituras, como na galeria: segurar um item liga o modo de
 * seleção; depois disso, cada toque marca ou desmarca.
 */
@Stable
class Selection {
    val songs = mutableStateListOf<String>()
    val scores = mutableStateListOf<String>()

    val active: Boolean get() = songs.isNotEmpty() || scores.isNotEmpty()
    val count: Int get() = songs.size + scores.size

    fun toggleSong(id: String) {
        if (!songs.remove(id)) songs.add(id)
    }

    fun toggleScore(id: String) {
        if (!scores.remove(id)) scores.add(id)
    }

    fun selectSongs(ids: List<String>) {
        ids.filterNot { it in songs }.let(songs::addAll)
    }

    fun selectScores(ids: List<String>) {
        ids.filterNot { it in scores }.let(scores::addAll)
    }

    fun clear() {
        songs.clear()
        scores.clear()
    }
}

/**
 * Toque e toque longo de um cartão da biblioteca. Fora do modo de seleção, o toque abre e o
 * toque longo começa a seleção; dentro dele, os dois marcam ou desmarcam.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.selectableCard(selecting: Boolean, onOpen: () -> Unit, onToggle: () -> Unit): Modifier =
    this
        .clip(CardShape)
        .combinedClickable(
            onClick = { if (selecting) onToggle() else onOpen() },
            onLongClick = onToggle,
        )

/** Cores do cartão: destacado quando selecionado ou quando está aberto na prévia ao lado. */
@Composable
fun selectedCardColors(selected: Boolean, open: Boolean = false): CardColors =
    if (selected) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    } else {
        CardDefaults.cardColors(
            containerColor = if (open) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

/** Contorno do cartão que está aberto na prévia ao lado. */
@Composable
fun openCardBorder(open: Boolean): BorderStroke? =
    if (open) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null

/** Marcador redondo à esquerda do cartão, no modo de seleção. */
@Composable
fun SelectionMark(selected: Boolean) {
    Box(Modifier.padding(end = 12.dp)) {
        Icon(
            if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = if (selected) "Selecionada" else "Não selecionada",
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Barra do topo no modo de seleção, com as ações para os itens marcados. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onAddToFolder: () -> Unit,
    onAddToSetlist: () -> Unit,
    onRemoveFromFolder: (() -> Unit)?,
    onMoveToGroup: (() -> Unit)? = null,
) {
    TopAppBar(
        title = { Text(if (count == 1) "1 selecionada" else "$count selecionadas") },
        navigationIcon = {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Sair da seleção") }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        actions = {
            IconButton(onClick = onSelectAll) { Icon(Icons.Filled.SelectAll, contentDescription = "Selecionar tudo") }
            TextButton(onClick = onAddToFolder) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                Text("Pasta", modifier = Modifier.padding(start = 6.dp))
            }
            TextButton(onClick = onAddToSetlist) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
                Text("Repertório", modifier = Modifier.padding(start = 6.dp))
            }
            onMoveToGroup?.let { move ->
                TextButton(onClick = move) {
                    Icon(Icons.Filled.Bookmark, contentDescription = null)
                    Text("Separador", modifier = Modifier.padding(start = 6.dp))
                }
            }
            onRemoveFromFolder?.let { remove ->
                TextButton(onClick = remove) {
                    Icon(Icons.Filled.FolderOff, contentDescription = null)
                    Text("Tirar da pasta", modifier = Modifier.padding(start = 6.dp))
                }
            }
        },
    )
}
