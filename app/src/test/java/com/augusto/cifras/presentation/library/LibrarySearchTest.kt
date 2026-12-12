package com.augusto.cifras.presentation.library

import com.augusto.cifras.domain.model.SongSummary
import com.augusto.cifras.domain.music.SearchIndex
import com.augusto.cifras.importer.text.ChordSheetTextParser
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySearchTest {

    private fun song(id: String, title: String, artist: String, lyrics: String, fav: Boolean = false) = SongSummary(
        id, title, artist, null, fav, 0,
        SearchIndex.build(title, artist, ChordSheetTextParser.parse(lyrics).content),
    )

    private val songs = listOf(
        song("1", "O Pato", "João Gilberto", "G\nO pato vinha cantando alegremente", fav = true),
        song("2", "Garota de Ipanema", "Tom Jobim", "Olha que coisa mais linda"),
        song("3", "Chega de Saudade", "João Gilberto", "Vai minha tristeza"),
    )

    @Test
    fun searchesTitleArtistAndLyricsWithoutAccents() {
        assertEquals(listOf("1", "3"), LibrarySearch.filter(songs, LibraryFilters(query = "joao")).map { it.id }.sorted())
        assertEquals(listOf("2"), LibrarySearch.filter(songs, LibraryFilters(query = "coisa linda")).map { it.id })
        assertEquals(listOf("3"), LibrarySearch.filter(songs, LibraryFilters(query = "TRISTEZA")).map { it.id })
    }

    @Test
    fun favoritesAndArtistFilters() {
        assertEquals(listOf("1"), LibrarySearch.filter(songs, LibraryFilters(favoritesOnly = true)).map { it.id })
        assertEquals(
            listOf("3", "1"),
            LibrarySearch.filter(songs, LibraryFilters(artist = "Joao Gilberto")).map { it.id },
        )
    }

    @Test
    fun homeShowsEverythingAndFolderShowsOnlyItsSongs() {
        val a = song("1", "Garota de Ipanema", "Tom Jobim", "olha que coisa")
        val b = song("2", "Ave Maria", "Schubert", "ave")
        val all = listOf(a, b)
        // No início aparecem todas, mesmo as que estão em pastas.
        assertEquals(listOf("1", "2"), LibrarySearch.inFolder(all, null, LibraryFilters()).map { it.id })
        assertEquals(listOf("2"), LibrarySearch.inFolder(all, setOf("2"), LibraryFilters()).map { it.id })
        // A pesquisa procura em tudo.
        assertEquals(2, LibrarySearch.inFolder(all, setOf("2"), LibraryFilters(query = "a")).size)
    }

    private fun score(id: String, title: String, artist: String, fav: Boolean = false, plays: Int = 0, updated: Long = 0) =
        com.augusto.cifras.domain.model.Score(id, title, artist, "$id.pdf", 1, 0, updated, isFavorite = fav, playCount = plays)

    @Test
    fun scoresUseTheSameFilters() {
        val scores = listOf(
            score("a", "Ave Maria", "Schubert", fav = true, plays = 1, updated = 5),
            score("b", "Bolero", "Ravel", plays = 7, updated = 1),
            score("c", "Canon", "Pachelbel", fav = true, plays = 3, updated = 9),
        )
        assertEquals(listOf("a", "c"), LibrarySearch.filterScores(scores, LibraryFilters(favoritesOnly = true)).map { it.id })
        assertEquals(listOf("b"), LibrarySearch.filterScores(scores, LibraryFilters(artist = "ravel")).map { it.id })
        assertEquals(listOf("b", "c", "a"), LibrarySearch.filterScores(scores, LibraryFilters(sort = LibrarySort.MOST_PLAYED)).map { it.id })
        assertEquals(listOf("c", "a", "b"), LibrarySearch.filterScores(scores, LibraryFilters(sort = LibrarySort.RECENT)).map { it.id })
        assertEquals(listOf("Pachelbel", "Ravel", "Schubert"), LibrarySearch.artistsOf(scores.map { it.artist } + " ravel "))
    }
}
