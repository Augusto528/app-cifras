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
    fun folderShowsOnlyItsSongsButSearchLooksEverywhere() {
        val inRoot = song("1", "Garota de Ipanema", "Tom Jobim", "olha que coisa")
        val inFolder = song("2", "Ave Maria", "Schubert", "ave").copy(folderId = "missa")
        val all = listOf(inRoot, inFolder)
        assertEquals(listOf("1"), LibrarySearch.inFolder(all, null, LibraryFilters()).map { it.id })
        assertEquals(listOf("2"), LibrarySearch.inFolder(all, "missa", LibraryFilters()).map { it.id })
        assertEquals(2, LibrarySearch.inFolder(all, "missa", LibraryFilters(query = "a")).size)
    }
}
