package com.augusto.cifras.presentation.library

import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.domain.music.TextNormalizer

enum class LibrarySort { TITLE, ARTIST, RECENT, MOST_PLAYED }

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
    fun inFolder(songs: List<SongSummary>, members: Set<String>?, f: LibraryFilters): List<SongSummary> = when {
        f.query.isNotBlank() -> songs
        // No início, cada música aparece uma vez: só a versão principal.
        members == null -> mainVersions(songs)
        else -> songs.filter { it.id in members }
    }

    /** Só as versões principais (uma versão cuja principal sumiu também conta como principal). */
    fun mainVersions(songs: List<SongSummary>): List<SongSummary> {
        val ids = songs.mapTo(HashSet()) { it.id }
        return songs.filter { it.versionGroup == null || it.versionGroup !in ids }
    }

    /** Quantas versões tem cada grupo com mais de uma (chave = id da principal). */
    fun versionCounts(songs: List<SongSummary>): Map<String, Int> =
        songs.groupingBy { it.versionRoot }.eachCount().filterValues { it > 1 }

    /** As mais tocadas, da mais para a menos. */
    fun mostPlayed(songs: List<SongSummary>, limit: Int = 10): List<SongSummary> =
        mainVersions(songs).filter { it.playCount > 0 }
            .sortedWith(compareByDescending<SongSummary> { it.playCount }.thenByDescending { it.lastPlayedAt ?: 0 })
            .take(limit)

    /** Filtros das partituras, iguais aos das cifras: favoritas, artista e ordem. */
    fun filterScores(scores: List<Score>, f: LibraryFilters): List<Score> {
        val artistKey = f.artist?.let(TextNormalizer::normalize)
        val filtered = scores.filter { s ->
            (!f.favoritesOnly || s.isFavorite) &&
                (artistKey == null || TextNormalizer.normalize(s.artist) == artistKey)
        }
        return when (f.sort) {
            LibrarySort.TITLE -> filtered.sortedBy { TextNormalizer.normalize(it.title) }
            LibrarySort.ARTIST -> filtered.sortedWith(
                compareBy({ TextNormalizer.normalize(it.artist).ifEmpty { "\uFFFF" } }, { TextNormalizer.normalize(it.title) })
            )
            LibrarySort.RECENT -> filtered.sortedByDescending { it.updatedAt }
            LibrarySort.MOST_PLAYED -> filtered.sortedWith(
                compareByDescending<Score> { it.playCount }.thenBy { TextNormalizer.normalize(it.title) }
            )
        }
    }

    /** Artistas distintos, em ordem alfabética, para o filtro. */
    fun artistsOf(names: List<String>): List<String> =
        names.map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { TextNormalizer.normalize(it) }
            .sortedBy { TextNormalizer.normalize(it) }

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
            LibrarySort.MOST_PLAYED -> filtered.sortedWith(
                compareByDescending<SongSummary> { it.playCount }.thenBy { TextNormalizer.normalize(it.title) }
            )
        }
        if (words.isEmpty()) return sorted
        val q = TextNormalizer.normalize(f.query)
        return sorted.sortedBy { if (TextNormalizer.normalize(it.title).contains(q)) 0 else 1 }
    }
}
