package com.augusto.cifras.presentation.library

import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.domain.music.TextNormalizer

enum class LibrarySort { TITLE, ARTIST, RECENT }

data class LibraryFilters(
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val artist: String? = null,
    val sort: LibrarySort = LibrarySort.TITLE,
) {
    val isActive: Boolean get() = query.isNotBlank() || favoritesOnly || artist != null
}

object LibrarySearch {
    /**
     * Músicas que aparecem na tela. No início ([members] nulo) aparecem todas; dentro de uma
     * pasta, só as que estão nela. Com algo digitado na pesquisa, procura na biblioteca inteira.
     */
    fun inFolder(songs: List<SongSummary>, members: Set<String>?, f: LibraryFilters): List<SongSummary> =
        if (members == null || f.query.isNotBlank()) songs else songs.filter { it.id in members }

    /** Últimas músicas abertas, da mais recente para a mais antiga. */
    fun recent(songs: List<SongSummary>, limit: Int = 10): List<SongSummary> =
        songs.filter { it.lastOpenedAt != null }.sortedByDescending { it.lastOpenedAt }.take(limit)

    /**
     * Pesquisa: cada palavra digitada precisa aparecer no título, no artista ou na letra.
     * Resultados com a busca no título vêm primeiro.
     */
    fun filter(songs: List<SongSummary>, f: LibraryFilters): List<SongSummary> {
        val words = TextNormalizer.normalize(f.query).split(' ').filter { it.isNotEmpty() }
        val artistKey = f.artist?.let(TextNormalizer::normalize)
        val filtered = songs.filter { song ->
            (!f.favoritesOnly || song.isFavorite) &&
                (artistKey == null || TextNormalizer.normalize(song.artist) == artistKey) &&
                words.all { w -> song.searchText.contains(w) || TextNormalizer.normalize(song.title).contains(w) }
        }
        val sorted = when (f.sort) {
            LibrarySort.TITLE -> filtered.sortedBy { TextNormalizer.normalize(it.title) }
            LibrarySort.ARTIST -> filtered.sortedWith(
                compareBy({ TextNormalizer.normalize(it.artist).ifEmpty { "\uFFFF" } }, { TextNormalizer.normalize(it.title) })
            )
            LibrarySort.RECENT -> filtered.sortedByDescending { it.updatedAt }
        }
        if (words.isEmpty()) return sorted
        val q = TextNormalizer.normalize(f.query)
        return sorted.sortedBy { if (TextNormalizer.normalize(it.title).contains(q)) 0 else 1 }
    }
}
