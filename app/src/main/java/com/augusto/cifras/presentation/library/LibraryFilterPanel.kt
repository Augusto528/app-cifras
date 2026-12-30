package com.augusto.cifras.presentation.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassEmpty
import com.augusto.cifras.domain.model.StudyStatus
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Item da linha de recentes: cifra ou partitura. */
internal data class RecentItem(val id: String, val title: String, val detail: String?, val playCount: Int)

/**
 * Linha logo abaixo da busca: troca recentes/mais tocadas (dois ícones pequenos), as pílulas
 * das músicas e, na direita, o botão de filtros.
 */
@Composable
internal fun QuickRow(
    recent: List<RecentItem>,
    mostPlayed: List<RecentItem>,
    /** Músicas que não são tocadas há tempo. */
    forgotten: List<RecentItem> = emptyList(),
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    filterButton: @Composable () -> Unit,
) {
    // 0 = recentes, 1 = mais tocadas, 2 = sem tocar há tempo.
    var chosen by rememberSaveable { mutableStateOf(0) }
    val mode = when {
        chosen == 1 && mostPlayed.isNotEmpty() -> 1
        chosen == 2 && forgotten.isNotEmpty() -> 2
        else -> 0
    }
    val songs = when (mode) { 1 -> mostPlayed; 2 -> forgotten; else -> recent }
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (songs.isNotEmpty()) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row {
                    ModeIcon(mode == 0, Icons.Filled.History, "Recentes") { chosen = 0 }
                    if (mostPlayed.isNotEmpty()) {
                        ModeIcon(mode == 1, Icons.AutoMirrored.Filled.TrendingUp, "Mais tocadas") { chosen = 1 }
                    }
                    if (forgotten.isNotEmpty()) {
                        ModeIcon(mode == 2, Icons.Filled.HourglassEmpty, "Sem tocar há tempo") { chosen = 2 }
                    }
                }
            }
        }
        LazyRow(
            Modifier.weight(1f).padding(start = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(songs, key = { "r-" + it.id }) { song ->
                Surface(
                    onClick = { onOpen(song.id) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.widthIn(max = 240.dp),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            song.title,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        val extra = if (mode == 1) "${song.playCount}×" else song.detail
                        if (extra != null) Text(
                            extra,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        }
        filterButton()
    }
}

@Composable
private fun ModeIcon(selected: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.padding(7.dp).size(18.dp))
    }
}

/**
 * Botão de filtros: abre uma janelinha por cima da lista; tocar fora fecha. Um ponto no ícone
 * mostra que há filtro ligado.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterButton(
    filters: LibraryFilters,
    onChange: (LibraryFilters) -> Unit,
    artists: List<String>,
    keys: List<String> = emptyList(),
    /** Situação de estudo; só as cifras têm. */
    withStatus: Boolean = false,
    /** "12 de 30"; nulo esconde a contagem. */
    countText: String? = null,
) {
    var open by remember { mutableStateOf(false) }
    val active = filters.copy(query = "").isActive
    Box {
        IconButton(onClick = { open = true }) {
            BadgedBox(badge = { if (active) Badge() }) {
                Icon(
                    Icons.Filled.FilterList,
                    contentDescription = if (active) "Filtros (há filtros ligados)" else "Filtros",
                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.width(380.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Filtros", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    countText?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (active) TextButton(
                        onClick = { onChange(LibraryFilters(query = filters.query, sort = filters.sort)) },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) { Text("Limpar") }
                }
                Section("Mostrar") {
                    FilterChip(filters.favoritesOnly, { onChange(filters.copy(favoritesOnly = !filters.favoritesOnly)) }, { Text("Favoritas") })
                    FilterChip(filters.neverPlayed, { onChange(filters.copy(neverPlayed = !filters.neverPlayed)) }, { Text("Nunca tocadas") })
                }
                if (withStatus) Section("Situação") {
                    StudyStatus.entries.forEach { s ->
                        FilterChip(filters.status == s, { onChange(filters.copy(status = s.takeIf { filters.status != s })) }, { Text(s.label) })
                    }
                }
                Section("Ordem") {
                    listOf(
                        LibrarySort.TITLE to "Título",
                        LibrarySort.ARTIST to "Artista",
                        LibrarySort.RECENT to "Editadas recentemente",
                        LibrarySort.MOST_PLAYED to "Mais tocadas",
                    ).forEach { (sort, label) ->
                        FilterChip(filters.sort == sort, { onChange(filters.copy(sort = sort)) }, { Text(label) })
                    }
                }
                if (keys.isNotEmpty()) Section("Tom") {
                    keys.forEach { k -> FilterChip(filters.key == k, { onChange(filters.copy(key = k.takeIf { filters.key != k })) }, { Text(k) }) }
                }
                if (artists.isNotEmpty()) Section("Artista") {
                    artists.forEach { a ->
                        FilterChip(filters.artist == a, { onChange(filters.copy(artist = a.takeIf { filters.artist != a })) }, { Text(a) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}
