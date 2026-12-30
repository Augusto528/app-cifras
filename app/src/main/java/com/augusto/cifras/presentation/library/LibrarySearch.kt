package com.augusto.cifras.presentation.library

import com.augusto.cifras.domain.model.Score
import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.domain.model.StudyStatus
import com.augusto.cifras.domain.music.TextNormalizer

enum class LibrarySort { TITLE, ARTIST, RECENT, MOST_PLAYED }

data class LibraryFilters(
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val artist: String? = null,
    val sort: LibrarySort = LibrarySort.TITLE,
    /** Só músicas neste tom (como salvo na música). */
    val key: String? = null,
    /** Só músicas que usam este acorde. */
    val chord: String? = null,
    /** Só as que nunca foram tocadas. */
    val neverPlayed: Boolean = false,
    val status: StudyStatus? = null,
) {
    val isActive: Boolean get() = query.isNotBlank() || favoritesOnly || artist != null || key != null || chord != null || neverPlayed || status != null
}

/** Categoria escolhida nas abas da biblioteca quando é "Sem categoria". */
const val NO_GROUP = "sem-categoria"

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
            .sortedWith(compareByDescending<SongSummary> { it.playCount }.thenByDescending { it.lastPlayedAt ?: 0L })
            .take(limit)

    /** Músicas já tocadas, mas não nos últimos [days] dias; as mais tocadas primeiro, por serem as que fazem falta. */
    fun forgotten(songs: List<SongSummary>, now: Long, days: Int = 60, limit: Int = 10): List<SongSummary> =
        mainVersions(songs).filter { it.playCount > 0 && it.lastPlayedAt != null && now - it.lastPlayedAt >= days * DAY_MS }
            .sortedWith(compareByDescending<SongSummary> { it.playCount }.thenBy { it.lastPlayedAt })
            .take(limit)

    private const val DAY_MS = 24 * 60 * 60 * 1000L

    /** "há 3 meses" desde [time]. */
    fun ago(time: Long, now: Long): String {
        val months = ((now - time) / DAY_MS / 30).toInt()
        return when {
            months >= 24 -> "há ${months / 12} anos"
            months >= 12 -> "há 1 ano"
            else -> "há $months meses"
        }
    }

    /** Filtros das partituras, iguais aos das cifras: favoritas, artista e ordem. */
    fun filterScores(scores: List<Score>, f: LibraryFilters): List<Score> {
        val artistKey = f.artist?.let(TextNormalizer::normalize)
        val filtered = scores.filter { s ->
            (!f.favoritesOnly || s.isFavorite) &&
                (!f.neverPlayed || s.playCount == 0) &&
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
    /** Repertórios com músicas marcados de [today] até [today] + [days], o mais próximo primeiro. */
    fun upcomingEvents(setlists: List<com.augusto.cifras.domain.model.Setlist>, today: Long, days: Int = 3) =
        setlists.filter { s -> s.songCount > 0 && s.eventDate?.let { it in today..today + days } == true }
            .sortedBy { it.eventDate }

    fun recent(songs: List<SongSummary>, limit: Int = 10): List<SongSummary> =
        songs.filter { it.lastOpenedAt != null }.sortedByDescending { it.lastOpenedAt }.take(limit)

    /**
     * Pesquisa: cada palavra digitada precisa aparecer no título, no artista ou na letra.
     * Resultados com a busca no título vêm primeiro.
     */
    fun filter(songs: List<SongSummary>, f: LibraryFilters): List<SongSummary> {
        val words = TextNormalizer.normalize(f.query).split(' ').filter { it.isNotEmpty() }
        val artistKey = f.artist?.let(TextNormalizer::normalize)
        val keyFilter = f.key?.let(::normalizeKey)
        val filtered = songs.filter { song ->
            (keyFilter == null || song.originalKey?.let(::normalizeKey) == keyFilter) &&
                (f.chord == null || f.chord in song.chords) &&
                (!f.favoritesOnly || song.isFavorite) &&
                (!f.neverPlayed || song.playCount == 0) &&
                (f.status == null || song.studyStatus == f.status) &&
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

    /** Tom escrito de um jeito só ("am" e "Am" são o mesmo). */
    fun normalizeKey(key: String): String = key.trim().replaceFirstChar { it.uppercase() }

    /** Tons usados na biblioteca, em ordem de nota, para o filtro. */
    fun keysOf(songs: List<SongSummary>): List<String> =
        songs.mapNotNull { it.originalKey?.takeIf(String::isNotBlank)?.let(::normalizeKey) }.distinct()
            .sortedWith(compareBy({ it.endsWith("m") }, { it }))

    /** Acordes usados na biblioteca, os mais comuns primeiro. */
    fun chordsOf(songs: List<SongSummary>): List<String> =
        songs.flatMap { it.chords }.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }

    /** Itens da categoria [tab] ([NO_GROUP] = os sem categoria); aba nula ou sem itens mostra todos. */
    fun <T> inGroup(
        items: List<T>,
        groups: List<com.augusto.cifras.domain.model.LibraryGroup>,
        tab: String?,
        groupOf: (T) -> String?,
    ): List<T> =
        if (tab == null) items
        else grouped(items, groups, groupOf).firstOrNull { (it.first?.id ?: NO_GROUP) == tab }?.second ?: items

    /**
     * Divide itens (cifras ou partituras) pelas categorias, na ordem delas. Categoria sem nenhum
     * item não aparece; os itens sem categoria vão no fim (grupo nulo).
     */
    fun <T> grouped(
        items: List<T>,
        groups: List<com.augusto.cifras.domain.model.LibraryGroup>,
        groupOf: (T) -> String?,
    ): List<Pair<com.augusto.cifras.domain.model.LibraryGroup?, List<T>>> {
        if (groups.isEmpty()) return listOf(null to items)
        val ids = groups.mapTo(HashSet()) { it.id }
        val byGroup = items.groupBy { groupOf(it)?.takeIf { g -> g in ids } }
        val out = groups.map { it to byGroup[it.id].orEmpty() }.filter { it.second.isNotEmpty() }
        val rest = byGroup[null].orEmpty()
        return if (rest.isEmpty()) out else out + (null to rest)
    }

    fun recentScores(scores: List<Score>, limit: Int = 10): List<Score> =
        scores.filter { it.lastOpenedAt != null }.sortedByDescending { it.lastOpenedAt }.take(limit)

    fun mostPlayedScores(scores: List<Score>, limit: Int = 10): List<Score> =
        scores.filter { it.playCount > 0 }
            .sortedWith(compareByDescending<Score> { it.playCount }.thenByDescending { it.lastPlayedAt ?: 0L })
            .take(limit)
}
